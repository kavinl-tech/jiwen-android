package cn.jiwen.reader

import android.app.Application
import android.os.Build
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import java.io.File
import java.security.MessageDigest

private val protectedText=Regex("\uE000[^\uE000]*\uE000|https?://\\S+|\\b[\\w.-]+@[\\w.-]+\\b|\\b\\w+[._/-][a-zA-Z0-9_.\\-/]+\\b|--[\\w-]+")
private val englishWord=Regex("[a-zA-Z]{2,}")
fun sourceLanguage(text:String):String {
    val plain=protectedText.replace(text,"")
    val zh=plain.count { it in '\u3400'..'\u9fff' }
    val words=englishWord.findAll(plain).count()
    return when {
        zh>0 && words<=zh*2+3 -> "zh"
        words>=2 || (words==1 && plain.trim().lowercase() in setOf("introduction","overview","features","conclusion","summary","usage","installation","results","examples","limitations","references","highlights","requirements","abstract","background","evaluation","deployment","training","inference")) -> "en"
        zh>0 -> "zh"
        else -> ""
    }
}

suspend fun translateBlock(b:Block,transform:suspend(String)->String):Block {
    if(b.kind.startsWith("code") || b.kind=="img") return b
    if(b.kind=="table") {
        val rows=JSONArray(b.value)
        for(i in 0 until rows.length()) {
            val cells=rows.getJSONArray(i)
            for(j in 0 until cells.length()) cells.put(j,translateBlock(Block("p",cells.getString(j)),transform).value)
        }
        return b.copy(value=rows.toString())
    }
    val out=StringBuilder()
    suspend fun part(text:String) {
        if(text.isBlank()) { out.append(text); return }
        out.append(text.takeWhile { it.isWhitespace() })
        var rest=text.trim()
        while(rest.length>800) {
            val end=rest.lastIndexOfAny(charArrayOf('。','！','？',' ','.','，'),799).takeIf { it>=200 } ?: 799
            out.append(transform(rest.take(end+1))).append(' ')
            rest=rest.drop(end+1)
        }
        if(rest.isNotBlank())out.append(transform(rest))
        out.append(text.takeLastWhile { it.isWhitespace() })
    }
    var pos=0
    for(m in protectedText.findAll(b.value)) {
        part(b.value.substring(pos,m.range.first))
        out.append(m.value)
        pos=m.range.last+1
    }
    part(b.value.substring(pos))
    return b.copy(value=out.toString())
}

internal fun scriptConverter(target:Int):(String)->String {
    if(Build.VERSION.SDK_INT>=29 && target!=3) {
        val id=if(target==2)"Simplified-Traditional" else "Traditional-Simplified"
        val converter=runCatching { android.icu.text.Transliterator.getInstance(id) }.getOrNull()
        if(converter!=null) return { s -> converter.transliterate(s) }
    }
    return { it }
}

class TranslationEngine(app:Application) {
    private val directory=File(app.cacheDir,"translated")
    private val clients=mutableMapOf<String,Translator>()
    private val available=mutableSetOf<String>()
    private val mutex=Mutex()
    private var closed=false
    private suspend fun client(from:String):Translator=mutex.withLock {
        val c=synchronized(clients) {
            check(!closed)
            clients.getOrPut(from) {
                Translation.getClient(TranslatorOptions.Builder()
                    .setSourceLanguage(from)
                    .setTargetLanguage(if(from=="en") TranslateLanguage.CHINESE else TranslateLanguage.ENGLISH)
                    .build())
            }
        }
        if(from !in available) {
            check(withTimeoutOrNull(90000L) { c.downloadModelIfNeeded().await(); true }==true)
            available+=from
        }
        c
    }
    fun close()=synchronized(clients) {
        closed=true
        clients.values.forEach { it.close() }
        clients.clear()
    }

    suspend fun read(target:Int,original:List<Block>,publish:(Int,Block)->Unit)=withContext(Dispatchers.Default) {
        val digest=MessageDigest.getInstance("SHA-256")
        for(b in original) {
            digest.update(b.kind.toByteArray())
            digest.update(0)
            digest.update(b.value.toByteArray())
            digest.update(0)
        }
        val cache=File(directory,"$target-"+android.util.Base64.encodeToString(digest.digest(),11))
        val hit=withContext(Dispatchers.IO) { runCatching { Article.read(cache.readText()) }.getOrNull() }
        if(hit!=null && hit.blocks.size==original.size) {
            withContext(Dispatchers.Main) { hit.blocks.forEachIndexed { i,b->if(b!=original[i]) publish(i,b) } }
            return@withContext
        }
        val convert=scriptConverter(target)
        val output=mutableListOf<Block>()
        val lang=if(target==3)"en" else "zh"
        var unavailable=false
        for((index,b) in original.withIndex()) {
            ensureActive()
            val translated=translateBlock(b) { text ->
                val src=sourceLanguage(text)
                val result=when {
                    src=="" || src==lang || unavailable -> text
                    else -> try {
                        client(src).translate(if(src=="zh")convertToSimple(text) else text).await().ifBlank { text }
                    } catch(e:CancellationException) {
                        throw e
                    } catch(_:Exception) {
                        unavailable=true
                        text
                    }
                }
                if(lang=="zh" && result.any { it in '\u3400'..'\u9fff' })convert(result) else result
            }
            output+=translated
            if(b!=translated) withContext(Dispatchers.Main) { publish(index,translated) }
        }
        check(!unavailable)
        withContext(Dispatchers.IO) {
            runCatching {
                directory.mkdirs()
                cache.writeText(Article(output).json())
                directory.listFiles()?.sortedByDescending {it.lastModified()}?.drop(120)?.forEach {it.delete()}
            }
        }
    }
    private val simple by lazy { scriptConverter(1) }
    private fun convertToSimple(text:String)=synchronized(simple) { simple(text) }
}
