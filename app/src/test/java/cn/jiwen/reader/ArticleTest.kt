package cn.jiwen.reader

import org.junit.Assert.*
import org.junit.Test
import org.junit.Assume.assumeTrue
import java.io.File

class ArticleTest {
    @Test fun localeFallback() {
        assertEquals(2,languageIndex(0,java.util.Locale.TAIWAN))
        assertEquals(1,languageIndex(0,java.util.Locale.CHINA))
        assertEquals(3,languageIndex(0,java.util.Locale.US))
        assertEquals(3,languageIndex(3,java.util.Locale.CHINA))
    }
    @Test fun parseSections() {
        val story=Story(10,"Update","https://docs.bigmodel.cn/cn/update/new-releases#one",1)
        val html="""<div id="one"><p>Body</p><img src="/test.png"><script>script</script>
            <img src="http://bad.test/bad.jpg"><h2>Second</h2></div><div id="two"><p>Other</p></div>"""
        val result=extractPage(story,html)
        assertEquals(listOf("Body","https://docs.bigmodel.cn/test.png","Second"),result.blocks.map { it.value })
        assertEquals(result,Article.read(result.json()))
        assertTrue(extractPage(story.copy(url=story.url+"x"),html).blocks.isEmpty())
    }

    @Test fun vendorPages() {
        val dir=File("../.tools/pages")
        assumeTrue(dir.isDirectory)
        val items=decode(File("src/main/assets/initial.json").readText())
        val tested=mutableSetOf<Int>()
        for(i in listOf(1,2,3,4,7,12,18,21,33,34,10,28)) {
            val item=items.first { it.id==i }
            val file=if(i==10 || i==28) File("../.tools/samples/$i.txt") else File(dir,"$i.html")
            val a=extractPage(item,file.readText())
            val chars=a.blocks.filter { it.kind!="img" }.sumOf { it.value.length }
            println("$i $chars chars, ${a.images.size} images, ${a.blocks.firstOrNull()?.value?.take(50)}")
            if(chars > (if(i==10 || i==28) 15 else 200)) tested.add(i)
        }
        assertEquals(setOf(1,2,3,4,7,12,18,21,33,34,10,28),tested)
    }

    @Test fun embeddedFeeds() {
        assumeTrue(File("../.tools/samples").isDirectory)
        for(s in sources.filter { it.url.contains("github.com") || it.id in listOf(1,3,4,7,10,12,18,28) }) {
            val found=mutableListOf<Article>()
            parse(s,File("../.tools/samples/${s.id}.txt").readText()) { _,body -> found.add(body) }
            assertTrue(s.label,found.any { it.blocks.any { b->b.kind!="img" } })
        }
    }
}
