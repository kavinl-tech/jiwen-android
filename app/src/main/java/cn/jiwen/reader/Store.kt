package cn.jiwen.reader

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.net.URL
import javax.net.ssl.HttpsURLConnection

private data class Update(val rows:List<Story>, val etag:String?, val modified:String?)

private fun download(source:Source, etag:String?, modified:String?,library:Library):Update? {
    val connection = URL(source.url).openConnection() as HttpsURLConnection
    return try {
        connection.connectTimeout=7000
        connection.readTimeout=10000
        connection.setRequestProperty("User-Agent","Jiwen/1.2 (Android; RSS Reader)")
        etag?.let { connection.setRequestProperty("If-None-Match",it) }
        modified?.let { connection.setRequestProperty("If-Modified-Since",it) }
        if(connection.responseCode==304) return null
        check(connection.responseCode==200)
        val raw = connection.inputStream.bufferedReader().use { reader ->
            val buffer=CharArray(8192)
            buildString {
                while(true) {
                    val count=reader.read(buffer)
                    if(count<0) break
                    check(length+count <= 5_000_000)
                    append(buffer,0,count)
                }
            }
        }
        val rows=parse(source,raw,library::save)
        check(rows.isNotEmpty())
        Update(rows,connection.getHeaderField("ETag"),connection.getHeaderField("Last-Modified"))
    } finally { connection.disconnect() }
}

class Store(app:Application):AndroidViewModel(app) {
    private val prefs=app.getSharedPreferences("reader",0)
    val library=Library(app)
    val translations=TranslationEngine(app)
    override fun onCleared() { translations.close() }
    var current by mutableStateOf<Story?>(null)
    var language by mutableIntStateOf(prefs.getInt("language",0)); private set
    fun language(value:Int) {
        language=value
        prefs.edit().putInt("language",value).apply()
    }
    var rows by mutableStateOf(emptyList<Story>()); private set
    var saved by mutableStateOf(emptyList<Story>()); private set
    var stars by mutableStateOf(prefs.getStringSet("stars",emptySet()).orEmpty().toSet()); private set
    var mode by mutableIntStateOf(prefs.getInt("mode",0)); private set
    var theme by mutableIntStateOf(prefs.getInt("theme",0)); private set
    var country by mutableStateOf(prefs.getString("country","").orEmpty()); private set
    var topic by mutableStateOf(prefs.getString("topic","").orEmpty()); private set
    var ready by mutableStateOf(false); private set
    var now by mutableLongStateOf(System.currentTimeMillis()); private set
    val last = mutableStateMapOf<Int,Long>()
    val failed = mutableStateMapOf<Int,Boolean>()
    val busy = mutableStateMapOf<Int,Boolean>()
    private val slots=Semaphore(4)

    init {
        viewModelScope.launch {
            val (feed,bookmarks)=withContext(Dispatchers.IO) {
                val initial=decode(app.assets.open("initial.json").bufferedReader().use { it.readText() })
                fun read(key:String) = runCatching { decode(prefs.getString(key,"[]")!!) }.getOrDefault(emptyList())
                val data=sources.flatMap { s -> read("feed${s.id}").ifEmpty { initial.filter { it.id==s.id } } }
                data to read("saved")
            }
            rows=feed
            saved=bookmarks
            for(s in sources) {
                last[s.id]=prefs.getLong("last${s.id}",0)
                failed[s.id]=prefs.getBoolean("failed${s.id}",false)
            }
            ready=true
            resume()
            viewModelScope.launch(Dispatchers.IO) { library.trim(bookmarks) }
        }
    }
    fun resume() {
        now=System.currentTimeMillis()
        if(!ready || busy.isNotEmpty()) return
        val age=now-prefs.getLong("attempt",0)
        if(age>1800000L || age<0 || (age>15000L && failed.values.all { it })) refresh()
    }
    fun follow(name:String) {
        stars=if(name in stars) stars-name else stars+name
        prefs.edit().putStringSet("stars",stars).apply()
    }
    fun bookmark(item:Story) {
        saved=toggle(saved,item)
        prefs.edit().putString("saved",encode(saved)).apply()
        if(saved.firstOrNull()?.url==item.url) viewModelScope.launch { library.prepare(item) }
    }
    fun display(value:Int) {
        theme=value
        prefs.edit().putInt("theme",value).apply()
    }
    fun filter(region:String=country, direction:String=topic, sort:Int=mode) {
        country=region
        topic=direction
        mode=sort
        prefs.edit().putString("country",region).putString("topic",direction).putInt("mode",sort).apply()
    }
    fun refresh(one:Source?=null) {
        if(!ready) return
        now=System.currentTimeMillis()
        if(one==null) prefs.edit().putLong("attempt",now).apply()
        val targets=one?.let { listOf(it) } ?: sources.sortedByDescending { it.company in stars }
        for(s in targets) {
            val id=s.id
            if(id in busy) continue
            busy[id]=true
            viewModelScope.launch {
                try {
                    val update=withContext(Dispatchers.IO) {
                        slots.withPermit {
                            download(s,prefs.getString("etag3_$id",null),prefs.getString("modified3_$id",null),library)
                        }
                    }
                    val editor=prefs.edit()
                    if(update!=null) {
                        rows=merge(rows,id,update.rows)
                        editor.putString("feed$id",encode(rows.filter { it.id==id }))
                            .putString("etag3_$id",update.etag).putString("modified3_$id",update.modified)
                    }
                    val time=System.currentTimeMillis()
                    last[id]=time
                    failed[id]=false
                    editor.putLong("last$id",time).putBoolean("failed$id",false).apply()
                } catch(e:CancellationException) {
                    throw e
                } catch(e:Exception) {
                    failed[id]=true
                    prefs.edit().putBoolean("failed$id",true).apply()
                } finally {
                    busy.remove(id)
                }
            }
        }
    }
}
