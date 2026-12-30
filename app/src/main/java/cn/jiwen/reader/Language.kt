package cn.jiwen.reader

import androidx.compose.runtime.staticCompositionLocalOf
import java.time.format.DateTimeFormatter
import java.util.Locale

val LocalWords=staticCompositionLocalOf { Words(1) }

fun languageIndex(choice:Int,locale:Locale)=when {
    choice in 1..3 -> choice
    locale.language!="zh" -> 3
    locale.script=="Hant" || locale.country in listOf("TW","HK","MO") -> 2
    else -> 1
}

class Words(val index:Int) {
    val english=index==3
    val date=DateTimeFormatter.ofPattern(if(english)"EEEE, MMM d" else "M月d日  EEEE",if(english)Locale.US else Locale.CHINA)
    val shortDate=DateTimeFormatter.ofPattern(if(english)"MMM d" else "M月d日",if(english)Locale.US else Locale.CHINA)
    operator fun invoke(key:String,vararg values:Any):String {
        val label=if(index==1) key else vocabulary[key]?.get(index-2) ?: key
        return if(values.isEmpty())label else String.format(Locale.ROOT,label,*values)
    }
}

private val vocabulary="""
今日|今日|Today
厂商|廠商|Companies
收藏|收藏|Saved
设置|設定|Settings
关注优先|關注優先|Priority
最新|最新|Latest
只看关注|只看關注|Following
已关注|已關注|Following
关注|關注|Follow
取消关注|取消關注|Unfollow
移除收藏|移除收藏|Remove bookmark
收藏文章|收藏文章|Save article
已关注 %d / %d 家|已關注 %d / %d 家|Following %d of %d
全部方向|全部領域|All topics
全部国家|全部國家|All countries
中国|中國|China
美国|美國|United States
大模型|大型模型|AI models
多模态|多模態|Multimodal
开发工具|開發工具|Developer tools
智能体|智慧代理|Agents
芯片与算力|晶片與算力|Chips & compute
云服务|雲端服務|Cloud
研究|研究|Research
字节跳动|字節跳動|ByteDance
阿里巴巴|阿里巴巴|Alibaba
腾讯|騰訊|Tencent
智谱|智譜|Zhipu AI
月之暗面|月之暗面|Moonshot AI
官方新闻|官方新聞|News
工程博客|工程部落格|Engineering
微软研究院|微軟研究院|Microsoft Research
开发者博客|開發者部落格|Developer blog
ROCm 博客|ROCm 部落格|ROCm blog
开放平台|開放平台|Developer platform
研究博客|研究部落格|Research blog
模型入库|模型入庫|Model listing
百炼|百煉|Model Studio
技闻|技聞|Jiwen
外观|外觀|Appearance
跟随系统|跟隨系統|System
系统|系統|System
浅色|淺色|Light
深色|深色|Dark
界面语言|介面語言|App language
正文跟随界面语言，首次中英互译需联网下载约 30 MB 语言包。|內文跟隨介面語言，首次中英互譯需連網下載約 30 MB 語言包。|Articles follow the app language. First use downloads a translation model of about 30 MB.
原文|原文|Original
译文|譯文|Translation
正在准备翻译，首次需下载语言包|正在準備翻譯，首次需下載語言包|Preparing translation. First use downloads a model.
部分内容未翻译，请检查网络或语言包|部分內容未翻譯，請檢查網路或語言包|Some text is untranslated. Check the connection or model.
由 Google 翻译提供机器翻译|由 Google 翻譯提供機器翻譯|Translated by Google
代码|程式碼|Code
复制|複製|Copy
已复制|已複製|Copied
离线摘要|離線摘要|Offline summary
资讯来源|資訊來源|Sources
打开应用时若距上次刷新超过 30 分钟，会自动检查更新。无法连接时保留上次的内容。点击右侧按钮可单独重试。|開啟時若距上次更新超過 30 分鐘，會自動檢查更新。無法連線時保留上次內容，可按右側按鈕重試。|Checks for updates when opened after 30 minutes. Previous content stays available if a source is unreachable. Tap its refresh button to retry.
内置快照|內建快照|Included snapshot
快照|快照|Snapshot
更新中|更新中|Updating
更新失败|更新失敗|Update failed
重试|重試|Retry
刷新全部|全部更新|Refresh all
重置|重設|Reset
离线快照 · 2026年12月30日|離線快照 · 2026年12月30日|Offline snapshot · Dec 30, 2026
%d 个来源未更新，已保留旧内容|%d 個來源未更新，已保留舊內容|Cached content retained for %d unavailable sources
最近同步|最近同步|Last synced
已保存 %d 篇|已儲存 %d 篇|Saved articles · %d
%d 篇|%d 篇|Posts · %d
返回厂商|返回廠商|Back to companies
点文章旁的书签，留到稍后阅读|點文章旁的書籤，留待稍後閱讀|Tap a bookmark to save an article
还没有关注厂商|尚未關注廠商|No companies followed yet
没有符合条件的资讯|沒有符合條件的資訊|No matching articles
选择厂商|選擇廠商|Choose companies
浏览今日|瀏覽今日|Browse today
清除筛选|清除篩選|Clear filters
更早|更早|Earlier
返回|返回|Back
查看原文|檢視原文|Open original
请先安装可打开网页的浏览器|請先安裝瀏覽器|No browser available
正在读取正文|正在讀取內文|Loading article
来源摘要|來源摘要|Source summary
已从本地读取|已從本機讀取|Reading offline copy
暂时无法获取正文|暫時無法取得內文|Article unavailable
未能更新，已保留本地内容|未能更新，已保留本機內容|Could not refresh. Showing saved content.
此来源暂时只提供摘要，可重试或查看原文。|此來源暫時只有摘要，可重試或檢視原文。|Only a summary is available. Retry or open the original.
请检查网络，或直接查看原文。|請檢查網路，或直接檢視原文。|Check your connection or open the original.
图片加载失败|圖片載入失敗|Image unavailable
文章配图|文章配圖|Article illustration
刷新正文|更新內文|Refresh article
阅读过的正文和已加载的配图会缓存在本机。清理缓存后，部分内容需重新联网获取。|閱讀過的內文及載入過的圖片會快取在本機。清理快取後，部分內容需要重新連網取得。|Articles and loaded images are cached locally. Cleared or expired content may need to be downloaded again.
""".trimIndent().lines().associate { row ->
    val cells=row.split('|')
    cells[0] to cells.drop(1)
}
