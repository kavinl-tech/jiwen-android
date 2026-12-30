package cn.jiwen.reader

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import android.app.Application
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],qualifiers="zh-rCN-w400dp-h880dp-xxhdpi")
class ReaderTest {
    private val ui=createAndroidComposeRule<MainActivity>()
    @get:Rule val rule=org.junit.rules.RuleChain.outerRule(object:org.junit.rules.ExternalResource(){
        override fun before() {
            ApplicationProvider.getApplicationContext<Application>().getSharedPreferences("reader",0).edit()
                .clear().putLong("attempt",System.currentTimeMillis()).commit()
        }
    }).around(ui)
    private fun tap(text:String) = ui.onAllNodesWithText(text).onLast().performClick()
    @Test fun offlineReading() {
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
