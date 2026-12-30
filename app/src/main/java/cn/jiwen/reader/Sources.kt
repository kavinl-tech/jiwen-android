package cn.jiwen.reader

import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.parser.Parser
import org.commonmark.renderer.html.HtmlRenderer
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URI

private val extensions=listOf(TablesExtension.create())
private val markdown by lazy { Parser.builder().extensions(extensions).build() }
private val renderer by lazy { HtmlRenderer.builder().extensions(extensions).build() }

private fun fromMarkdown(item:Story,text:String,base:String):Article {
    val input=text.removePrefix("\uFEFF").replace("\r\n","\n")
    require(!input.trimStart().startsWith("<!doctype",true) && !input.trimStart().startsWith("<html",true))
    val body=if(input.startsWith("---\n"))input.substringAfter("\n---\n",input) else input
    return extractBlocks(item,Jsoup.parseBodyFragment(renderer.render(markdown.parse(body)),base).body())
}

internal fun retrieve(item:Story,get:(String)->String):Article {
    val uri=URI(item.url)
    val source=item.source
    require(uri.scheme=="https" && uri.host==URI(source.url).host && uri.userInfo==null && uri.port in listOf(-1,443))
    var brief:Article?=null
    fun attempt(block:()->Article):Article? {
        val result=try { block() } catch(_:Exception) { return null }
        if(!result.readable) return null
        if(!result.preview) return result
        brief=result
        return null
    }
    val page=item.url.substringBefore('#')
    attempt { extractPage(item,get(page)) }?.let { return it }
    if(item.id in setOf(33,34)) {
        val name=uri.path.substringAfterLast('/')
        require(name.matches(Regex("[a-zA-Z0-9_.-]+")) && name!=".." && name!=".")
        val org=if(item.id==34)"Qwen" else "Tencent-Hunyuan"
        for(base in listOf("https://modelscope.cn/models/$org/$name/resolve/master/","$page/raw/main/")) {
            attempt { fromMarkdown(item,get(base+"README.md"),base) }?.let { return it }
        }
    }
    if(item.id==4 || uri.host=="github.com") {
        attempt {
            var match:Article?=null
            parse(source,get(source.url)) { story,a ->
                if(story.url.trimEnd('/')==item.url.trimEnd('/')) match=a
            }
            match ?: Article(emptyList())
        }?.let { return it }
        if(uri.host=="github.com" && "/releases/tag/" in uri.rawPath) {
            val api="https://api.github.com/repos"+uri.rawPath.replace("/releases/tag/","/releases/tags/")
            attempt { fromMarkdown(item,JSONObject(get(api)).getString("body"),page) }?.let { return it }
        }
    }
    return brief ?: error("No readable article")
}
