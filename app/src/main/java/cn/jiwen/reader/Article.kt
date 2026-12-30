package cn.jiwen.reader

import org.json.JSONArray
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.net.URI

data class Block(val kind:String,val value:String)
data class Article(val blocks:List<Block>,val preview:Boolean=false,val format:Int=2) {
    val images get()=blocks.filter { it.kind=="img" }.map { it.value }
    val readable get()=blocks.any { it.kind!="img" && it.value.isNotBlank() }
    fun json()=JSONArray().put(preview).put(JSONArray().apply {
        blocks.forEach { put(JSONArray().put(it.kind).put(it.value)) }
    }).put(format).toString()
    companion object {
        fun read(text:String):Article {
            val data=JSONArray(text)
            val rows=data.getJSONArray(1)
            return Article((0 until rows.length()).map {
                val b=rows.getJSONArray(it)
                Block(b.getString(0),b.getString(1))
            },data.getBoolean(0),data.optInt(2,1))
        }
    }
}

fun extractPage(item:Story,html:String):Article {
    val doc=Jsoup.parse(html,item.url)
    val selector=when(item.id) {
        1,2,7,18 -> "article"
        3 -> ".single-post__content"
        4 -> ".entry-content, .post-content, .article-content, .wp-block-post-content"
        12 -> ".markdown"
        21 -> "article .prose"
        33,34 -> ".model-card-content, .model-card .prose, .model-card .markdown-body"
        else -> ".markdown-body"
    }
    val root=if(item.id in listOf(10,28)) {
        val section=doc.getElementById(URI(item.url).fragment.orEmpty())
        section?.closest(".rkb-update, .update-container") ?: section ?: doc.select(".rkb-update, .update-container").singleOrNull { el ->
            val names=el.select("h4,[data-component-part=update-description]").eachText()
            names.any { it==item.title || it==item.title.substringBefore(" · ").substringBefore(" 等 ") }
        }
    } else doc.selectFirst(selector) ?: doc.selectFirst("main article, [itemprop=articleBody]")
    if(root==null) return Article(emptyList())
    val article=extractBlocks(item,root.selectFirst(".rkb-update-body,[data-component-part=update-content]") ?: root)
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


const val INLINE='\uE000'
private val spaces=Regex("[\\s\\u00a0]+")
private val blocks=setOf("ul","ol","li","div","section","figure","table","blockquote","pre","p","h1","h2","h3","h4","h5","h6","figcaption","img","video","article","details","summary","dl","dd","dt")

fun extractBlocks(item:Story,root:Element,preview:Boolean=false):Article {
    root.select("script,style,nav,footer,aside,button,form,noscript,svg,[hidden],.sr-only,.visually-hidden,.headerlink,.anchor-link,.wp-block-buttons,.related-posts,.post-navigation,.entry-meta-social,.highlight-copy,.copy-button,.line-numbers-rows, .toc").remove()
    val result=mutableListOf<Block>()
    val images=mutableSetOf<String>()
    var chars=0
    fun add(kind:String,value:String) {
        val text=if(kind.startsWith("code")) value.trim('\n','\r') else value.replace(spaces," ").trim()
        if(text.isBlank() || text==item.title || text=="#" || chars>=180000 || result.size>=1000) return
        if(kind=="p" && result.lastOrNull()==Block(kind,text)) return
        chars+=text.length
        result+=Block(kind,text.take(32000))
    }
    fun walk(el:Element,level:Int=0,depth:Int=0,marker:String?=null,quote:Boolean=false) {
        if(level>70 || chars>=180000 || result.size>=1000) return
        val tag=el.normalName()
        when(tag) {
            "img","video" -> {
                val url=if(tag=="video")el.absUrl("poster") else el.absUrl("data-src").ifBlank { el.absUrl("src") }
                if(images.size<32 && imageAllowed(url) && (el.attr("width").toIntOrNull() ?: 100)>36 &&
                    !url.contains("/badge/") && images.add(url)) add("img",url)
                return
            }
            "pre" -> {
                val lang=Regex("(?:language-|lang-|highlight-source-)([a-zA-Z0-9+#-]{1,22})")
                    .find(el.className()+" "+el.select("code").attr("class")+" "+el.parent()?.className())?.groupValues?.get(1)
                val lines=el.select("code > .line")
                val code=if(lines.size>1) lines.joinToString("\n"){it.wholeText().trimEnd('\n')} else el.wholeText()
                add("code:"+(lang ?: ""),code.replace("\r\n","\n"))
                return
            }
            "table" -> {
                val rows=JSONArray()
                for(row in el.select("tr").take(150)) {
                    val cells=row.children().filter { it.normalName() in setOf("th","td") }.take(12).map { it.text().take(800) }
                    if(cells.isNotEmpty()) rows.put(JSONArray(cells))
                }
                if(rows.length()>0) {
                    val json=rows.toString()
                    if(json.length<=30000) add("table",json)
                    else for(i in 0 until rows.length()) add("row",rows.getJSONArray(i).let { r-> (0 until r.length()).joinToString("  ·  "){r.getString(it)} })
                }
                return
            }
            "ul","ol" -> {
                var n=el.attr("start").toIntOrNull() ?: 1
                for(li in el.children().filter { it.normalName()=="li" }) {
                    n=li.attr("value").toIntOrNull() ?: n
                    walk(li,level+1,depth+1,if(tag=="ol") "$n." else "•",quote)
                    n++
                }
                return
            }
        }
        val style=when(tag) {
            "h1","h2","summary","dt" -> "h"
            "h3","h4","h5","h6" -> "sub"
            "figcaption" -> "caption"
            else -> if(quote || tag=="blockquote") "quote" else "p"
        }
        var bullet=marker
        val buf=StringBuilder()
        fun flush() {
            if(buf.isNotBlank()) {
                add(if(bullet!=null) "li:"+(depth-1).coerceIn(0,4)+":"+bullet else style,buf.toString())
                bullet=null
            }
            buf.setLength(0)
        }
        fun read(node:org.jsoup.nodes.Node,n:Int) {
            if(n>70) return
            if(node is org.jsoup.nodes.TextNode) buf.append(node.wholeText)
            if(node !is Element) return
            when(node.normalName()) {
                "br" -> flush()
                "code","kbd","samp" -> buf.append(INLINE).append(node.text()).append(INLINE)
                "p" -> if(tag=="li") { flush(); node.childNodes().forEach { read(it,n+1) }; flush() }
                    else { flush(); walk(node,n+1,depth,null,quote || tag=="blockquote") }
                in blocks -> { flush(); walk(node,n+1,depth,null,quote || tag=="blockquote") }
                else -> node.childNodes().forEach { read(it,n+1) }
            }
        }
        el.childNodes().forEach { read(it,level+1) }
        flush()
    }
    walk(root)
    return Article(result,preview)
}
