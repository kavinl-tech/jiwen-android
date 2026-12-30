package cn.jiwen.reader

import org.json.JSONArray
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.net.URI
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

const val WEEK = 7 * 86400000L
const val MODEL = "大模型"
const val MEDIA = "多模态"
const val TOOLS = "开发工具"
const val AGENT = "智能体"
const val CHIP = "芯片与算力"
const val CLOUD = "云服务"
const val LAB = "研究"
val topics = listOf(MODEL, MEDIA, AGENT, TOOLS, CHIP, CLOUD, LAB)

data class Source(val id:Int, val company:String, val label:String, val topic:String, val url:String) {
    val country get() = if(company in us) "美国" else "中国"
    private companion object { val us = setOf("OpenAI","Anthropic","Microsoft","NVIDIA","Intel","AMD") }
}
private fun github(id:Int, company:String, project:String, topic:String) =
    Source(id,company,project.substringAfter('/'),topic,"https://github.com/$project/releases.atom")
private fun models(id:Int, company:String, author:String) =
    Source(id,company,"模型入库",MODEL,"https://huggingface.co/api/models?author=$author&sort=createdAt&direction=-1&limit=15")

val sources = listOf(
    Source(1,"OpenAI","官方新闻",MODEL,"https://openai.com/news/rss.xml"),
    Source(2,"Anthropic","工程博客",LAB,"https://www.anthropic.com/engineering"),
    github(24,"Anthropic","anthropics/claude-code",TOOLS),
    Source(3,"Microsoft","微软研究院",LAB,"https://www.microsoft.com/en-us/research/feed/"),
    Source(4,"NVIDIA","开发者博客",CHIP,"https://developer.nvidia.com/blog/feed/"),
    github(17,"Intel","intel/llm-scaler",CHIP),
    Source(18,"AMD","ROCm 博客",CHIP,"https://rocm.blogs.amd.com/blog/atom.xml"),
    Source(7,"字节跳动","Seed",MEDIA,"https://seed.bytedance.com/zh/blog_list/models"),
    github(26,"字节跳动","bytedance/deer-flow",AGENT),
    Source(28,"阿里巴巴","百炼",CLOUD,"https://help.aliyun.com/zh/model-studio/newly-released-models"),
    models(34,"阿里巴巴","Qwen"),
    github(15,"阿里巴巴","QwenLM/qwen-code",TOOLS),
    models(33,"腾讯","tencent"),
    github(20,"腾讯","Tencent/WeKnora",AGENT),
    github(19,"腾讯","Tencent/ncnn",CHIP),
    Source(10,"智谱","开放平台",MODEL,"https://docs.bigmodel.cn/cn/update/new-releases"),
    Source(21,"MiniMax","研究博客",MODEL,"https://www.minimax.io/blog"),
    Source(12,"月之暗面","Kimi",MODEL,"https://www.kimi.com/news/"),
    github(16,"月之暗面","MoonshotAI/kimi-cli",TOOLS)
)
val byId = sources.associateBy { it.id }
val companies = sources.groupBy { it.company }
fun companyTopics(name:String) = (companies.getValue(name).map { it.topic } + when(name) {
    "OpenAI" -> listOf(AGENT,TOOLS,MEDIA,LAB)
    "Anthropic" -> listOf(AGENT,MODEL)
    "Microsoft" -> listOf(CLOUD,TOOLS,MODEL)
    "NVIDIA","AMD","Intel" -> listOf(TOOLS,LAB)
    "字节跳动","腾讯","阿里巴巴" -> listOf(MEDIA,MODEL,AGENT,CLOUD)
    else -> listOf(MEDIA,AGENT,TOOLS)
}).distinct()

private val patterns = listOf(
    MEDIA to "视频|图像|音频|语音|多模态|视觉|世界模型|image|video|audio|vision|speech|multimodal",
    AGENT to "agent|智能体",
    CHIP to "推理加速|芯片|gpu|cpu|cuda|rocm|inference",
    TOOLS to "api|sdk|编程|代码|codex|coding|cli\\b|developer",
    CLOUD to "云服务|cloud|azure", LAB to "研究|论文|research|benchmark",
    MODEL to "模型|model|\\bgpt|glm-|qwen|llm|claude|kimi"
).map { it.first to Regex(it.second,RegexOption.IGNORE_CASE) }

data class Story(val id:Int, val title:String, val url:String, val time:Long) {
    val source get() = byId.getValue(id)
    val tags = (patterns.filter { it.second.containsMatchIn(title) }.map { it.first } + source.topic).distinct()
}
fun encode(rows:List<Story>) = JSONArray().apply {
    rows.forEach { put(JSONArray().put(it.id).put(it.title).put(it.url).put(it.time)) }
}.toString()
fun decode(data:String):List<Story> {
    val a = JSONArray(data)
    return (0 until a.length()).mapNotNull { i ->
        val r = a.getJSONArray(i)
        if(r.getInt(0) !in byId) null else Story(r.getInt(0),r.getString(1),r.getString(2),r.getLong(3))
    }
}
fun merge(rows:List<Story>,id:Int,fresh:List<Story>) =
    if(fresh.isEmpty()) rows else rows.filterNot { it.id == id } +
        (fresh + rows.filter { it.id == id }).distinctBy { it.url }.sortedByDescending { it.time }.take(20)
fun toggle(rows:List<Story>,item:Story) =
    if(rows.any { it.url == item.url }) rows.filterNot { it.url == item.url } else listOf(item)+rows
fun selectFeed(rows:List<Story>,stars:Set<String>,mode:Int,country:String,topic:String,now:Long) =
    rows.filter { (country.isEmpty() || it.source.country==country) && (topic.isEmpty() || topic in it.tags) &&
        (mode!=2 || it.source.company in stars) }.distinctBy { it.url }.sortedWith(
        compareByDescending<Story> { it.time >= now-WEEK }
            .thenByDescending { mode==0 && it.source.company in stars }.thenByDescending { it.time })

private val shortDate = DateTimeFormatter.ofPattern("MMM d, uuuu",Locale.US)
private fun timestamp(value:String):Long {
    val date = value.trim()
    if(date.isEmpty()) return 0
    return runCatching {
        when {
            date.length==13 && date.all(Char::isDigit) -> date.toLong()
            date.length==10 && date[4]=='-' -> LocalDate.parse(date).atStartOfDay(ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli()
            date.first().isDigit() -> OffsetDateTime.parse(date).toInstant().toEpochMilli()
            date[3]==',' -> ZonedDateTime.parse(date,DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
            else -> LocalDate.parse(date,shortDate).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
    }.getOrDefault(0)
}

fun parse(s:Source, raw:String, cache:((Story,Article)->Unit)?=null):List<Story> {
    val base = URI(s.url)
    val out = mutableListOf<Story>()
    fun add(title:String,link:String,date:String,body:((Story)->Article)?=null) {
        val t = timestamp(date)
        if(title.isBlank() || link.isBlank() || t<=0) return
        val uri = runCatching { base.resolve(link.trim()) }.getOrNull() ?: return
        if(uri.scheme!="https" || uri.host!=base.host || uri.userInfo!=null) return
        val item=Story(s.id,title.trim().take(300),uri.toASCIIString(),t)
        out += item
        if(cache!=null && body!=null && out.size<=20) runCatching {
            val a=body(item)
            if(a.readable) cache(item,a)
        }
    }
    when(s.id) {
        33,34 -> {
            val items = JSONArray(raw)
            for(i in 0 until items.length()) {
                val obj = items.getJSONObject(i)
                val name = obj.getString("id")
                add(name,"/$name",obj.optString("createdAt"))
            }
        }
        7 -> {
            val items = JSONArray(raw.substringAfter("\"article_list\":","[]"))
            for(i in 0 until items.length()) {
                val obj = items.getJSONObject(i)
                val cn = obj.getJSONObject("ArticleSubContentZh")
                add(cn.optString("Title"),"/zh/blog/"+cn.getString("TitleKey"),obj.getJSONObject("ArticleMeta").getLong("PublishDate").toString()) {
                    Article(listOf(Block("p",cn.optString("Abstract"))),true)
                }
            }
        }
        2,10,12,21,28 -> {
            val page = Jsoup.parse(raw,s.url)
            when(s.id) {
                2 -> page.select("article").forEach { row ->
                    val a=row.selectFirst("h3 a[href], h2 a[href]") ?: return@forEach
                    add(a.text(),a.attr("href"),row.select("time").text())
                }
                10 -> page.select(".update-container").forEach { row ->
                    val title=row.select("[data-component-part=update-description]").text()
                    val date=row.select("[data-component-part=update-label]").text()
                    add(title,"#"+row.id().ifBlank { "$date-$title".replace(" ","-") },date) {
                        extractBlocks(it,row.selectFirst("[data-component-part=update-content]") ?: row)
                    }
                }
                12 -> page.select(".menu-card").forEach { row ->
                    add(row.select(".card-title").text(),row.select("a[href^=/news/]").attr("href"),row.select(".resources-explore-meta-row span").first()?.text().orEmpty()) {
                        Article(listOf(Block("p",row.select(".card-desc").text())),true)
                    }
                }
                21 -> page.select("a:has(article)").forEach { a ->
                    add(a.select("h2").text(),a.attr("href"),a.select("time").text())
                }
                28 -> page.select(".rkb-update").filter { it.id().isBlank() || it.id().startsWith("region-0-") }.forEach { row ->
                    val names=row.select("h4").eachText().distinct()
                    val name=names.firstOrNull() ?: return@forEach
                    val summary=if(names.size>1) "$name 等 ${names.size} 款模型" else name
                    val date=row.select("h3").text()
                    val tags=row.select(".rkb-update-tag").eachText().distinct().joinToString("、")
                    val key=row.id().ifBlank { "$date-${name.hashCode()}" }
                    add(if(tags.isBlank())summary else "$summary · $tags","#$key",date) {
                        extractBlocks(it,row.selectFirst(".rkb-update-body") ?: row)
                    }
                }
            }
        }
        else -> {
            val doc = Jsoup.parse(raw,s.url,Parser.xmlParser())
            for(row in doc.select("item,entry").take(50)) {
                val link = row.selectFirst("link[rel=alternate]") ?: row.selectFirst("link")
                val href = link?.attr("href").orEmpty().ifBlank { link?.text().orEmpty().ifBlank { row.select("id").text() } }
                val title = Parser.unescapeEntities(row.select("title").text(),false)
                val date = row.select("pubDate,published").first()?.text() ?: row.select("updated").text()
                if(title.isNotBlank()) add(if(base.host=="github.com") s.label+" · "+title else title,href,date) {
                    val content=row.children().firstOrNull { el->el.tagName() in listOf("content:encoded","content") }
                        ?: row.selectFirst("description,summary")
                    extractBlocks(it,Jsoup.parseBodyFragment(content?.wholeText().orEmpty(),it.url).body(),
                        s.id in listOf(1,4,18))
                }
            }
        }
    }
    return out.distinctBy { it.url }.sortedByDescending { it.time }.take(20)
}
