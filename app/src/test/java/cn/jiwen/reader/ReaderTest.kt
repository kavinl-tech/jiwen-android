package cn.jiwen.reader

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import android.app.Application
import org.junit.*
import org.junit.Assert.assertEquals
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],qualifiers="zh-rCN-w400dp-h880dp-xxhdpi")
class ReaderTest {
    private val ui=createAndroidComposeRule<MainActivity>()
    @get:Rule val rule=org.junit.rules.RuleChain.outerRule(object:org.junit.rules.ExternalResource(){
        override fun before() {
            val app=ApplicationProvider.getApplicationContext<Application>()
            app.getSharedPreferences("reader",0).edit().clear()
                .putInt("language",1).putLong("attempt",System.currentTimeMillis()).commit()
        }
    }).around(ui)
    private fun tap(text:String) = ui.onAllNodesWithText(text).onLast().performClick()
    @Test fun readingFlow() {
        assertEquals("開發",scriptConverter(2)("开发"))
        assertEquals("开发",scriptConverter(1)("開發"))
        offlineReading()
        languageAndCachedArticle()
    }
    private fun languageAndCachedArticle() {
        ui.waitUntil(15000) { ui.onAllNodesWithText("关注优先").fetchSemanticsNodes().isNotEmpty() }
        tap("设置")
        tap("繁體")
        ui.onNodeWithText("介面語言").assertIsDisplayed()
        tap("廠商")
        ui.onNodeWithText("字節跳動").performClick()
        val context=ApplicationProvider.getApplicationContext<Application>()
        val second=decode(context.assets.open("initial.json").bufferedReader().use {it.readText()}).filter {it.id==7}[1]
        Library(context).save(second,Article(listOf(Block("p","软件开发"),Block("code:python","print(42)"),Block("li:0:1.","测试项目"))))
        tap(second.title)
        ui.waitUntil(10000) { ui.onAllNodesWithText("軟件開發").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("print(42)").assertExists()
        tap("原文")
        ui.onNodeWithText("软件开发").assertExists()
        ui.onNodeWithContentDescription("返回").performClick()
        tap("設定")
        tap("English")
        ui.onNodeWithText("Sources").assertIsDisplayed()
        ui.activityRule.scenario.recreate()
        ui.waitUntil(15000) { ui.onAllNodesWithText("App language").fetchSemanticsNodes().isNotEmpty() }
        tap("Companies")
        ui.onNodeWithText("ByteDance").performClick()
        val app=ApplicationProvider.getApplicationContext<Application>()
        val story=decode(app.assets.open("initial.json").bufferedReader().use {it.readText()}).first {it.id==7}
        val body=Article(listOf(Block("p","Local body test")))
        assertEquals(body,Library(app).cached(story))
        Library(app).save(story,Article(listOf(Block("p","Preview")),true))
        assertEquals(body,Library(app).cached(story))
        tap(story.title)
        ui.waitUntil(10000) { ui.onAllNodesWithText("Local body test").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Reading offline copy").assertIsDisplayed()
        tap("Original")
        ui.onNodeWithText(story.title).assertIsDisplayed()
        tap("Translation")
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithText(story.title).assertIsDisplayed()
    }
    private fun offlineReading() {
        val app=ApplicationProvider.getApplicationContext<Application>()
        val item=decode(app.assets.open("initial.json").bufferedReader().use {it.readText()}).first {it.id==7}
        Library(app).save(item,Article(listOf(Block("p","Local body test"))))
        ui.waitUntil(15000) { ui.onAllNodesWithText("关注优先").fetchSemanticsNodes().isNotEmpty() }
        tap("只看关注")
        tap("选择厂商")
        ui.onNodeWithContentDescription("关注字节跳动").performClick()
        tap("今日")
        ui.onNodeWithText("SeedWorld 世界模型发布").assertIsDisplayed()
        ui.onAllNodesWithContentDescription("收藏文章").onFirst().performClick()
        tap("收藏")
        ui.onNodeWithText("已保存 1 篇").assertIsDisplayed()
        tap("设置")
        tap("深色")
        ui.activityRule.scenario.recreate()
        ui.waitUntil(15000) { ui.onAllNodesWithText("深色").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("深色").assertIsSelected()
        tap("收藏")
        ui.onNodeWithText("已保存 1 篇").assertIsDisplayed()
        tap("今日")
        ui.onNodeWithText("只看关注").assertIsSelected()
        ui.onNodeWithText("SeedWorld 世界模型发布").assertIsDisplayed()
    }

}
