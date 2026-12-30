package cn.jiwen.reader

import org.json.JSONArray
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.net.URI

data class Block(val kind:String,val value:String)
data class Article(val blocks:List<Block>,val preview:Boolean=false) {
    val images get()=blocks.filter { it.kind=="img" }.map { it.value }
    val readable get()=blocks.any { it.kind!="img" && it.value.isNotBlank() }
    fun json()=JSONArray().put(preview).put(JSONArray().apply {
        blocks.forEach { put(JSONArray().put(it.kind).put(it.value)) }
    }).toString()
    companion object {
        fun read(text:String):Article {
            val data=JSONArray(text)
            val rows=data.getJSONArray(1)
            return Article((0 until rows.length()).map {
                val b=rows.getJSONArray(it)
                Block(b.getString(0),b.getString(1))
            },data.getBoolean(0))
        }
    }
}

fun extractPage(item:Story,html:String):Article {
    val doc=Jsoup.parse(html,item.url)
    val selector=when(item.id) {
        1,2,7,18 -> "article"
        3 -> ".single-post__content"
        4 -> ".entry-content"
        12 -> ".markdown"
        21 -> "article .prose"
        33,34 -> ".model-card-content"
        else -> ".markdown-body"
    }
    val root=if(item.id in listOf(10,28)) {
        doc.getElementById(URI(item.url).fragment.orEmpty())
    } else doc.selectFirst(selector) ?: doc.selectFirst("main article, [itemprop=articleBody]")
    if(root==null) return Article(emptyList())
    val article=extractBlocks(item,root)
    if(article.images.isEmpty() && article.readable && item.id in listOf(1,2,3,4,7,12,18,21)) {
        val cover=doc.selectFirst("meta[property=og:image]")?.absUrl("content")
        if(cover!=null && imageAllowed(cover)) return Article(listOf(Block("img",cover))+article.blocks)
    }
    return article
}

private fun imageAllowed(url:String):Boolean {
    val uri=runCatching { URI(url) }.getOrNull() ?: return false
    val host=uri.host ?: return false
    return uri.scheme=="https" && uri.userInfo==null && uri.port in listOf(-1,443) &&
        !host.endsWith(".local") && host.contains('.') && host.last().isLetter() &&
        !uri.path.orEmpty().endsWith(".svg",true) && url.length<4096
}

fun extractBlocks(item:Story,root:Element,preview:Boolean=false):Article {
    root.select("script,style,nav,footer,aside,button,form,noscript,svg,[hidden],.sr-only,.visually-hidden,.headerlink,.anchor-link,.wp-block-buttons,.related-posts,.post-navigation,.entry-meta-social,.highlight-copy").remove()
    val result=mutableListOf<Block>()
    val images=mutableSetOf<String>()
    var chars=0
    fun add(kind:String,value:String) {
        val text=value.trim()
        if(text.isEmpty() || text==item.title || text==result.lastOrNull()?.value || text=="#" || chars>160000) return
        chars+=text.length
        result+=Block(kind,text.take(24000))
    }
    for(el in root.select("h1,h2,h3,h4,h5,h6,p,li,pre,figcaption,img,video,tr,blockquote,[data-as=p],.kit-weaver-markdown-paragraph")) {
        val tag=el.normalName()
        if(tag=="img" || tag=="video") {
            val url=if(tag=="video")el.absUrl("poster") else el.absUrl("data-src").ifBlank { el.absUrl("src") }
            if(images.size<32 && imageAllowed(url) && (el.attr("width").toIntOrNull() ?: 100)>36 &&
                !url.contains("/badge/") && images.add(url)) add("img",url)
            continue
        }
        if(el.parents().any { it!=root && it.normalName() in listOf("li","pre","tr","blockquote","figcaption") && root in it.parents() }) continue
        when(tag) {
            "pre" -> add("code",el.wholeText())
            "tr" -> add("row",el.children().joinToString("   ·   ") { it.text() })
            "li" -> add("p","• "+el.text())
            "figcaption" -> add("caption",el.text())
            "h1","h2","h3","h4","h5","h6" -> add("h",el.text())
            else -> add("p",el.text())
        }
        if(result.size>=800) break
    }
    if(result.none { it.kind!="img" }) add("p",root.text())
    return Article(result,preview)
}
