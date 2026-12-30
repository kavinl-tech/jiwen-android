package cn.jiwen.reader

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import kotlinx.coroutines.*

@Composable internal fun ArticleScreen(vm:Store,story:Story) {
    val t=LocalWords.current
    val colors=MaterialTheme.colorScheme
    val context=LocalContext.current
    var article by remember(story) { mutableStateOf<Article?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var cached by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val saved=vm.saved.any { it.url==story.url }
    val back={vm.current=null}
    BackHandler(onBack=back)
    LaunchedEffect(story,retry) {
        loading=true
        failed=false
        try {
            if(retry==0) {
                article=withContext(Dispatchers.IO) { vm.library.cached(story) }
                cached=article!=null
            }
            if(retry>0 || article?.preview!=false) {
                article=vm.library.load(story,retry>0)
                cached=false
            }
        } catch(e:CancellationException) { throw e }
        catch(_:Exception) { failed=true }
        finally { loading=false }
    }
    Surface(Modifier.fillMaxSize(),color=colors.surface) {
        Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(Modifier.fillMaxWidth().padding(horizontal=5.dp),verticalAlignment=Alignment.CenterVertically) {
                IconButton(onClick=back) { Icon(Icons.AutoMirrored.Filled.ArrowBack,t("返回"),tint=colors.primary) }
                Badge(story.source.company)
                Text(t(story.source.company),Modifier.weight(1f).padding(start=8.dp),fontSize=16.sp,fontWeight=FontWeight.SemiBold)
                IconButton(onClick={ retry++ },enabled=!loading) {
                    if(loading) CircularProgressIndicator(Modifier.size(17.dp),strokeWidth=2.dp)
                    else Icon(Icons.Default.Refresh,t("刷新正文"),tint=colors.primary)
                }
                IconButton(onClick={vm.bookmark(story)}) {
                    Icon(painterResource(if(saved) R.drawable.marked else R.drawable.mark),
                        if(saved)t("移除收藏") else t("收藏文章"),tint=colors.primary)
                }
            }
            HorizontalDivider(color=colors.outlineVariant,thickness=0.5.dp)
            LazyColumn(Modifier.weight(1f).widthIn(max=720.dp).fillMaxWidth().align(Alignment.CenterHorizontally),
                contentPadding=PaddingValues(start=21.dp,end=21.dp,top=22.dp,bottom=45.dp),
                verticalArrangement=Arrangement.spacedBy(15.dp)) {
                item {
                    Text(t(story.tags.first()),fontSize=14.sp,color=colors.primary,fontWeight=FontWeight.SemiBold)
                    SelectionContainer { Text(story.title,Modifier.padding(vertical=10.dp),fontWeight=FontWeight.Bold,fontSize=27.sp,lineHeight=36.sp) }
                    Text(t(story.source.label)+"  ·  "+date(story.time),fontSize=14.sp,color=colors.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        Text(when {
                            article?.preview==true -> t("来源摘要")
                            loading -> t("正在读取正文")
                            cached -> t("已从本地读取")
                            else -> ""
                        },Modifier.weight(1f),color=colors.onSurfaceVariant,fontSize=13.sp)
                        TextButton(onClick={
                            try { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(story.url)).addCategory(Intent.CATEGORY_BROWSABLE)) }
                            catch(_:Exception) { Toast.makeText(context,t("请先安装可打开网页的浏览器"),Toast.LENGTH_SHORT).show() }
                        }) { Text(t("查看原文")+" ↗") }
                    }
                    HorizontalDivider(color=colors.outlineVariant,thickness=0.5.dp)
                }
                items(article?.blocks.orEmpty(),contentType={it.kind}) { b ->
                    when(b.kind) {
                        "img" -> Picture(vm,b.value)
                        "h" -> Text(b.value,Modifier.padding(top=10.dp),fontWeight=FontWeight.Bold,fontSize=22.sp,lineHeight=30.sp)
                        "caption" -> Text(b.value,color=colors.onSurfaceVariant,fontSize=14.sp,lineHeight=21.sp)
                        "code","row" -> SelectionContainer {
                            Text(b.value,Modifier.fillMaxWidth().background(colors.background,RoundedCornerShape(12.dp))
                                .horizontalScroll(rememberScrollState()).padding(12.dp),fontSize=14.sp,lineHeight=21.sp,fontFamily=FontFamily.Monospace)
                        }
                        else -> SelectionContainer { Text(b.value,fontSize=18.sp,lineHeight=30.sp,letterSpacing=0.sp) }
                    }
                }
                if(failed) item {
                    Column(Modifier.fillMaxWidth().background(colors.background,RoundedCornerShape(16.dp)).padding(16.dp)) {
                        if(article==null) Text(t("暂时无法获取正文"),fontWeight=FontWeight.SemiBold)
                        Text(when {article==null->t("请检查网络，或直接查看原文。")
                            article?.preview==true -> t("此来源暂时只提供摘要，可重试或查看原文。")
                            else->t("未能更新，已保留本地内容")},color=colors.onSurfaceVariant)
                        TextButton(onClick={retry++}) { Text(t("重试")) }
                    }
                }
            }
        }
    }
}

@Composable private fun Picture(vm:Store,url:String) {
    val t=LocalWords.current
    var error by remember(url) { mutableStateOf(false) }
    var attempt by remember(url) { mutableIntStateOf(0) }
    val frame=Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.background)
    if(error) TextButton(onClick={attempt++;error=false},modifier=frame) {
        Text(t("图片加载失败")+" · "+t("重试"))
    } else key(attempt) {
        AsyncImage(model=url,imageLoader=vm.library.pictures,contentDescription=t("文章配图"),
            modifier=frame.heightIn(min=80.dp,max=580.dp),contentScale=ContentScale.Fit,onError={error=true})
    }
}
