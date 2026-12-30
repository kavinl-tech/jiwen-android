package cn.jiwen.reader

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class ReadingUpgradeTest {
    private val sample=Story(4,"T","https://developer.nvidia.com/blog/foo/",0)
    @Test fun structured() {
        val html="""<div class="entry-content"><ol start="3"><li>First <code>x = 2</code>
        <ul><li>Nested</li></ul><pre><code class="language-python">if a:
    b()</code></pre></li><li>Next</li></ol>
        <table><tr><th>A</th><th>B</th></tr><tr><td>1</td><td>2</td></tr></table></div>"""
        val a=extractPage(sample,html)
        assertEquals(listOf("li:0:3.","li:1:•","code:python","li:0:4.","table"),a.blocks.map { it.kind })
        assertEquals("if a:\n    b()",a.blocks[2].value)
        assertEquals("Nested",a.blocks[1].value)
        assertFalse(a.blocks[0].value.contains("Nested"))
        assertEquals(a,Article.read(a.json()))
    }
    @Test fun recovery() {
        val card=Story(33,"tencent/model","https://huggingface.co/tencent/model",1)
        val article=retrieve(card) { url ->
            if(url.contains("modelscope.cn")) "---\nlicense: mit\n---\n## Overview\n\nHere are some release notes." else error("offline")
        }
        assertEquals("Overview",article.blocks.first().value)
        val ali=Story(28,"qwen · 模型","https://help.aliyun.com/model#old",1)
        assertEquals("New text",extractPage(ali,"""<div class="rkb-update" id="new"><h4>qwen</h4><p>New text</p></div>""").blocks.last().value)
        assertFalse(extractPage(ali,"""<div class="rkb-update"><h4>qwen-pro</h4><p>Wrong</p></div>""").readable)
    }
    @Test fun articleSnapshots() {
        val files=File("../.tools/recheck")
        assumeTrue(File(files,"urls.txt").exists())
        val urls=File(files,"urls.txt").readLines()
        val stories=decode(File("src/main/assets/initial.json").readText()).filter { it.id in setOf(4,28,33,34,19,20,15) }
        val missing=stories.filter {
            val f=File(files,"${urls.indexOf(it.url.substringBefore('#'))+1}.html")
            val a=retrieve(it) { url ->
                if(url==it.source.url && it.source.url.contains("github.com"))
                    File("../.tools/samples/${it.id}.txt").readText()
                else if(url==it.url.substringBefore('#')) f.readText() else error("missing")
            }
            println("${it.title.take(35)} ${a.blocks.size} blocks")
            !a.readable
        }
        assertEquals(28,stories.size)
        assertTrue(missing.toString(),missing.isEmpty())
    }
    @Test fun protectedText() = runBlocking {
        val original=Block("p","Here is the command "+INLINE+"foo --flag"+INLINE+" and https://example.com")
        val changed=translateBlock(original) { it.uppercase() }
        assertTrue(changed.value.contains("foo --flag"))
        assertTrue(changed.value.contains("https://example.com"))
        assertTrue(changed.value.contains("COMMAND"))
        val code=Block("code:python","print('abc')")
        assertEquals(code,translateBlock(code) { error("translated code") })
        assertEquals("zh",sourceLanguage("这是一个模型"))
        assertEquals("en",sourceLanguage("An introduction to new models"))
    }
}
