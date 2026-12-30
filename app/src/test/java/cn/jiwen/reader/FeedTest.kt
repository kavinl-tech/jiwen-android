package cn.jiwen.reader

import org.junit.Assert.*
import org.junit.Test
import org.junit.Assume.assumeTrue
import java.io.File

class FeedTest {
    @Test fun snapshots() {
        val dir = File("../.tools/samples")
        assumeTrue(dir.isDirectory)
        assertEquals(19, sources.size)
        val all = sources.flatMap { s ->
            val list = parse(s, File(dir, "${s.id}.txt").readText())
            println("${s.id} ${s.label} ${list.size} ${list.firstOrNull()}")
            assertTrue(s.label, list.size in 1..20)
            assertTrue(list.all { it.title.isNotBlank() && it.url.startsWith("https://") && it.time > 0 })
            assertEquals(list.size, list.distinctBy { it.url }.size)
            list.take(4)
        }
        assertEquals(12, all.map { it.source.company }.distinct().size)
        assertEquals(all, decode(encode(all)))
        if (System.getProperty("snapshot") == "true") {
            File("src/main/assets/initial.json").apply { parentFile!!.mkdirs(); writeText(encode(all)) }
        }
    }

    @Test fun filteringAndContinuity() {
        val now = 1800000000000L
        val a = Story(1,"AI","https://openai.com/a",now)
        val b = Story(7,"Seed","https://seed.bytedance.com/b",now-50)
        val old = b.copy(url="https://seed.bytedance.com/c", time=now-WEEK-1)
        val feed = listOf(old,a,b,b)
        val liked = setOf(b.source.company)
        assertEquals(listOf(b,a,old), selectFeed(feed,liked,0,"","",now))
        assertEquals(listOf(a,b,old), selectFeed(feed,liked,1,"","",now))
        assertEquals(listOf(b,old), selectFeed(feed,liked,2,"中国","多模态",now))
        assertTrue(selectFeed(feed,emptySet(),2,"","",now).isEmpty())
        assertTrue(selectFeed(feed,liked,2,"美国","",now).isEmpty())
        assertEquals(listOf(a),merge(listOf(a),1,emptyList()))
        assertEquals(listOf(b,a),toggle(listOf(a),b))
        assertEquals(listOf(a),toggle(listOf(b,a),b))
    }

    @Test fun rssAndBoundaries() {
        val update = """<div class="rkb-update"><h3>2026-12-01</h3><h4>Qwen</h4></div>"""
        assertEquals(2,parse(byId.getValue(28),update+update.replace("Qwen","Qwen2")).size)
        val rss = """<rss><channel><item><title>One</title><link>https://openai.com/a</link>
            <pubDate>Wed, 23 Dec 2026 00:00:00 GMT</pubDate></item></channel></rss>"""
        val s = sources.first()
        assertEquals("One",parse(s,rss).single().title)
        assertTrue(parse(s,rss.replace("https://","http://")).isEmpty())
        assertTrue(parse(s,rss.replace("openai.com","unrelated.com")).isEmpty())
        assertTrue(parse(s,"<html>unavailable</html>").isEmpty())
        assertEquals(12,decode(File("src/main/assets/initial.json").readText()).map { it.source.company }.distinct().size)
    }
}
