package cn.jiwen.reader

import android.content.Context
import android.util.AtomicFile
import coil.ImageLoader
import coil.disk.DiskCache
import coil.request.ImageRequest
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.jsoup.Jsoup
import java.io.File
import java.net.URI
import java.security.MessageDigest

class Library(private val app:Context) {
    private val dir=File(app.filesDir,"articles")
    private val network=Semaphore(2)
    private val locks=Array(16) { Mutex() }
    val pictures get()=sharedPictures(app.applicationContext)
    private companion object {
        private var loader:ImageLoader?=null
        @Synchronized fun sharedPictures(context:Context):ImageLoader {
            return loader ?: ImageLoader.Builder(context).diskCache {
                DiskCache.Builder().directory(File(context.cacheDir,"news-images")).maxSizeBytes(96L*1024*1024).build()
            }.build().also { loader=it }
        }
    }
    private fun file(item:Story):File {
        val bytes=MessageDigest.getInstance("SHA-256").digest(item.url.toByteArray())
        return File(dir,android.util.Base64.encodeToString(bytes,android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING))
    }
    @Synchronized fun cached(item:Story):Article? = runCatching {
        val f=file(item)
        if(!f.exists()) return null
        val data=Article.read(AtomicFile(f).readFully().toString(Charsets.UTF_8))
        f.setLastModified(System.currentTimeMillis())
        data
    }.getOrNull()

    @Synchronized fun save(item:Story,body:Article) {
        if(!body.readable) return
        val path=file(item)
        if(body.preview && path.exists() && cached(item)?.preview==false) return
        dir.mkdirs()
        val target=AtomicFile(path)
        val stream=target.startWrite()
        try {
            stream.write(body.json().toByteArray())
            target.finishWrite(stream)
        } catch(e:Exception) {
            target.failWrite(stream)
            throw e
        }
    }
    @Synchronized fun trim(saved:List<Story>) {
        val keep=saved.map { file(it).name }.toSet()
        var total=0L
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.forEach {
            if(it.name !in keep) {
                total+=it.length()
                if(total>24L*1024*1024) it.delete()
            }
        }
    }

    suspend fun load(item:Story,force:Boolean=false):Article=withContext(Dispatchers.IO) {
        locks[item.url.hashCode() and 15].withLock {
            if(!force) cached(item)?.takeUnless { it.preview }?.let { return@withLock it }
            val article=network.withPermit {
                val uri=URI(item.url)
                require(uri.scheme=="https" && uri.host==URI(item.source.url).host && uri.userInfo==null)
                val response=Jsoup.connect(item.url.substringBefore('#')).userAgent("Mozilla/5.0 (Android) Jiwen/1.1")
                    .timeout(14000).maxBodySize(5_000_000).execute()
                extractPage(item,response.body())
            }
            check(article.readable)
            runCatching { save(item,article) }
            article
        }
    }
    suspend fun prepare(item:Story) {
        try {
            val article=load(item)
            article.images.take(8).forEach {
                pictures.enqueue(ImageRequest.Builder(app).data(it).size(1200,1600).build())
            }
        } catch(e:CancellationException) { throw e }
        catch(_:Exception) { /* Keep the bookmark even if the publisher is unreachable. */ }
    }
}
