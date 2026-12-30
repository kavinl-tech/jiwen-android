package cn.jiwen.reader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight.Companion.Bold
import androidx.compose.ui.text.font.FontWeight.Companion.SemiBold
import androidx.compose.ui.text.font.FontWeight.Companion.Medium
import androidx.compose.ui.text.font.FontWeight.Companion.Normal
import androidx.compose.ui.unit.*
import androidx.core.view.WindowCompat
import java.time.*
import java.time.format.DateTimeFormatter

class MainActivity:ComponentActivity() {
    private val store by viewModels<Store>()
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val dark=when(store.theme) { 1->false; 2->true; else->isSystemInDarkTheme() }
            SideEffect {
                WindowCompat.getInsetsController(window,window.decorView).apply {
                    isAppearanceLightStatusBars=!dark
                    isAppearanceLightNavigationBars=!dark
                }
            }
            val index=languageIndex(store.language,LocalConfiguration.current.locales[0])
            CompositionLocalProvider(LocalWords provides remember(index) { Words(index) }) {
                MaterialTheme(colorScheme=if(dark) night else day) { Reader(store) }
            }
        }
    }
    override fun onResume() { super.onResume(); store.resume() }
}

private val day=lightColorScheme(primary=Color(0xff0066dc), background=Color(0xfff2f2f7),
    surface=Color.White,onSurface=Color(0xff18191c),onBackground=Color(0xff16171b),
    onSurfaceVariant=Color(0xff656671),surfaceVariant=Color(0xffe4e5eb),outlineVariant=Color(0xffdedee5))
private val night=darkColorScheme(primary=Color(0xff66afff), background=Color(0xff09090b),
    surface=Color(0xff1c1c1e),onSurface=Color(0xfff5f5f7),onBackground=Color.White,
    onSurfaceVariant=Color(0xffb0b0bb),surfaceVariant=Color(0xff313136),outlineVariant=Color(0xff38383b))
private val colors @Composable get()=MaterialTheme.colorScheme
private val pages=listOf("今日","厂商","收藏","设置")
private val rounded=RoundedCornerShape(20.dp)
private val timeFormat=DateTimeFormatter.ofPattern("MM-dd HH:mm" )
private fun local(t:Long)=Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault())
@Composable internal fun date(t:Long):String {
    val d=local(t)
    return if(d.year==LocalDate.now().year) d.format(LocalWords.current.shortDate) else d.toLocalDate().toString()
}

@Composable private fun Reader(vm:Store) {
    val t=LocalWords.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var vendor by rememberSaveable { mutableStateOf("") }
    val states=List(4) { rememberLazyListState() }
    val detail=vendor.isNotEmpty()
    vm.current?.let { ArticleScreen(vm,it); return }
    BackHandler(tab!=0 || detail) { if(detail) vendor="" else tab=0 }
    Scaffold(contentWindowInsets=WindowInsets.safeDrawing.only(WindowInsetsSides.Top+WindowInsetsSides.Horizontal),
        bottomBar={
            Surface(color=colors.surface,shadowElevation=3.dp) {
                Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom+WindowInsetsSides.Horizontal)).padding(vertical=5.dp)) {
                    pages.forEachIndexed { i,name ->
                        val tint=if(tab==i) colors.primary else colors.onSurfaceVariant
                        Column(Modifier.weight(1f).selectable(tab==i,role=Role.Tab,onClick={tab=i;vendor=""})
                            .padding(vertical=5.dp), horizontalAlignment=Alignment.CenterHorizontally) {
                            if(i==3) Icon(Icons.Default.Settings,null,tint=tint)
                            else Icon(painterResource(when(i){0->R.drawable.news;1->R.drawable.vendors;else->R.drawable.mark}),null,tint=tint)
                            Text(t(name),color=tint,fontSize=12.sp,fontWeight=Medium)
                        }
                    }
                }
            }
        }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding),contentAlignment=Alignment.TopCenter) {
            if(!vm.ready) CircularProgressIndicator(Modifier.align(Alignment.Center))
            else if(detail) key(vendor) { News(vm,rememberLazyListState(),vendor,false,{vendor=""},{}) }
            else when(tab) {
                0->News(vm,states[0],"",false,{}, {tab=1})
                1->Vendors(vm,states[1]) { vendor=it }
                2->News(vm,states[2],"",true,{}, {tab=0})
                else->Settings(vm,states[3])
            }
        }
    }
}

private val badges=mapOf(
    "OpenAI" to R.drawable.brand_openai,"Anthropic" to R.drawable.brand_anthropic,
    "Microsoft" to R.drawable.brand_microsoft,"NVIDIA" to R.drawable.brand_nvidia,
    "Intel" to R.drawable.brand_intel,"AMD" to R.drawable.brand_amd,
    "字节跳动" to R.drawable.brand_bytedance,"阿里巴巴" to R.drawable.brand_alibaba,
    "腾讯" to R.drawable.brand_tencent,"智谱" to R.drawable.brand_zhipu,
    "MiniMax" to R.drawable.brand_minimax,"月之暗面" to R.drawable.brand_moonshot)
@Composable internal fun Badge(name:String,large:Boolean=false) {
    val shape=RoundedCornerShape(if(large)14.dp else 9.dp)
    Image(painterResource(badges.getValue(name)),null,Modifier.size(if(large)50.dp else 31.dp)
        .background(Color.White,shape).border(0.6.dp,Color(0x17000000),shape)
        .padding(if(name in listOf("AMD","Intel")) 2.dp else if(large)7.dp else 4.dp))
}

@Composable private fun StoryRow(item:Story,isSaved:Boolean,star:Boolean,snapshot:Boolean,open:()->Unit,save:()->Unit) {
    val t=LocalWords.current
    val source=item.source
    Surface(Modifier.fillMaxWidth().padding(bottom=10.dp),shape=rounded) {
        Column(Modifier.clickable(onClick=open).padding(start=16.dp,end=9.dp,top=7.dp,bottom=15.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Badge(source.company)
                Spacer(Modifier.width(7.dp))
                Text(t(source.company),Modifier.widthIn(max=145.dp),fontSize=14.sp,fontWeight=SemiBold)
                if(star) Icon(painterResource(R.drawable.followed),t("已关注"),Modifier.padding(start=4.dp).size(13.dp),tint=Color(0xffef9f13))
                Spacer(Modifier.weight(1f))
                Text(date(item.time),fontSize=12.sp,color=colors.onSurfaceVariant)
                IconButton(onClick=save) {
                    Icon(painterResource(if(isSaved) R.drawable.marked else R.drawable.mark),
                        if(isSaved)t("移除收藏") else t("收藏文章"),Modifier.size(20.dp),tint=if(isSaved)colors.primary else colors.onSurfaceVariant)
                }
            }
            Text(item.title,Modifier.padding(end=9.dp),fontSize=19.sp,lineHeight=26.sp,fontWeight=SemiBold,letterSpacing=(-0.3).sp)
            Row(Modifier.padding(top=9.dp,end=8.dp),verticalAlignment=Alignment.CenterVertically) {
                Text(t(item.tags.first()),color=colors.primary,fontSize=12.sp,fontWeight=Medium)
                Text("  ·  "+t(source.label)+if(snapshot)"  ·  "+t("快照") else "",fontSize=12.sp,color=colors.onSurfaceVariant)
            }
        }
    }
}
@Composable private fun Follow(vm:Store,name:String) {
    val t=LocalWords.current
    val selected=name in vm.stars
    IconButton(onClick={vm.follow(name)}) {
        Icon(painterResource(if(selected)R.drawable.followed else R.drawable.follow),
            (if(selected)t("取消关注") else t("关注"))+(if(t.english)" " else "")+t(name),tint=if(selected)Color(0xffef9f13) else colors.onSurfaceVariant)
    }
}
@Composable private fun Vendors(vm:Store,state:LazyListState,open:(String)->Unit) {
    val t=LocalWords.current
    var topic by rememberSaveable { mutableStateOf("") }
    LazyColumn(width,state=state,contentPadding=listInset) {
        item {
            Heading(t("厂商"),t("已关注 %d / %d 家",vm.stars.size,companies.size))
            Picker(t("全部方向"),topic,topics) { topic=it }
        }
        for(country in listOf("中国","美国")) {
            val names=companies.filter { (name,channels) -> channels.first().country==country &&
                (topic.isBlank() || topic in companyTopics(name)) }.keys
            if(names.isNotEmpty()) {
                item { Section(t(country)+"  ·  "+names.size) }
                items(names.toList(),key={it}) { name ->
                    Surface(Modifier.fillMaxWidth().padding(bottom=6.dp),shape=RoundedCornerShape(17.dp)) {
                        Row(Modifier.clickable { open(name) }.padding(start=14.dp,end=5.dp,top=12.dp,bottom=12.dp),
                            verticalAlignment=Alignment.CenterVertically) {
                            Badge(name,true)
                            Column(Modifier.weight(1f).padding(horizontal=12.dp)) {
                                Text(t(name)+if(name=="月之暗面")" · Kimi" else "",fontSize=17.sp,fontWeight=SemiBold)
                                Text(companyTopics(name).joinToString(" · ") { t(it) },fontSize=12.sp,color=colors.onSurfaceVariant,lineHeight=18.sp)
                            }
                            Follow(vm,name)
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun Settings(vm:Store,state:LazyListState) {
    val t=LocalWords.current
    LazyColumn(width,state=state,contentPadding=listInset) {
        item {
            Heading(t("设置"),t("技闻")+"  1.2.0")
            Section(t("外观"))
            Segments(listOf(t("跟随系统"),t("浅色"),t("深色")),vm.theme,vm::display)
            Section(t("界面语言"))
            Segments(listOf(t("系统"),"简体","繁體","English"),vm.language,vm::language)
            Text(t("正文跟随界面语言，首次中英互译需联网下载约 30 MB 语言包。"),Modifier.padding(top=7.dp,start=4.dp),fontSize=13.sp,color=colors.onSurfaceVariant)
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text(t("资讯来源"),Modifier.weight(1f),fontSize=22.sp,fontWeight=Bold)
                Refresh(vm)
            }
            Text(t("打开应用时若距上次刷新超过 30 分钟，会自动检查更新。无法连接时保留上次的内容。点击右侧按钮可单独重试。"),
                Modifier.padding(top=6.dp,bottom=14.dp),fontSize=13.sp,lineHeight=19.sp,color=colors.onSurfaceVariant)
        }
        items(sources,key={it.id}) { s ->
            val updating=s.id in vm.busy
            val error=vm.failed[s.id]==true
            val last=vm.last[s.id] ?: 0L
            Surface(Modifier.padding(bottom=4.dp).fillMaxWidth(),shape=RoundedCornerShape(15.dp)) {
                Row(Modifier.padding(start=15.dp,end=5.dp,top=7.dp,bottom=7.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t(s.company)+" · "+t(s.label),fontWeight=Medium,fontSize=15.sp)
                        val time=if(last==0L)t("内置快照") else local(last).format(timeFormat)
                        Text(when {updating->t("更新中");error->t("更新失败")+" · "+time;else->time},
                            fontSize=12.sp,color=if(error && !updating) colors.error else colors.onSurfaceVariant)
                    }
                    IconButton(onClick={vm.refresh(s)},enabled=!updating) {
                        if(updating) CircularProgressIndicator(Modifier.size(17.dp),strokeWidth=2.dp)
                        else Icon(Icons.Default.Refresh,t("重试")+" "+t(s.label),tint=colors.primary)
                    }
                }
            }
        }
        item {
            Text(t("阅读过的正文和已加载的配图会缓存在本机。清理缓存后，部分内容需重新联网获取。"),Modifier.padding(12.dp),
                fontSize=13.sp,color=colors.onSurfaceVariant)
        }
    }
}

@Composable private fun Heading(title:String,caption:String,action:@Composable ()->Unit={}) {
    Row(Modifier.fillMaxWidth().padding(top=12.dp,bottom=14.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(caption,fontSize=13.sp,color=colors.onSurfaceVariant,fontWeight=Medium)
            Text(title,fontSize=34.sp,lineHeight=43.sp,fontWeight=Bold,letterSpacing=(-1).sp)
        }
        action()
    }
}
@Composable private fun Segments(labels:List<String>, index:Int, choose:(Int)->Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(colors.surfaceVariant).padding(3.dp)) {
        labels.forEachIndexed { i,label ->
            Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if(i==index)colors.surface else Color.Transparent)
                .selectable(i==index,role=Role.RadioButton,onClick={choose(i)}).heightIn(min=40.dp),contentAlignment=Alignment.Center) {
                Text(label,fontSize=14.sp,fontWeight=if(i==index) SemiBold else Normal)
            }
        }
    }
}
@Composable private fun Picker(label:String, selected:String, values:List<String>, onPick:(String)->Unit) {
    val t=LocalWords.current
    var open by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.clip(CircleShape).background(colors.surface).clickable { open=true }
            .padding(start=12.dp,end=6.dp,top=10.dp,bottom=10.dp),verticalAlignment=Alignment.CenterVertically) {
            Text(t(selected.ifEmpty { label }),color=if(selected.isBlank())colors.onSurface else colors.primary,fontSize=14.sp)
            Icon(Icons.Default.KeyboardArrowDown,null,Modifier.size(19.dp),tint=colors.onSurfaceVariant)
        }
        DropdownMenu(expanded=open,onDismissRequest={ open=false },containerColor=colors.surface) {
            (listOf("")+values).forEach { v ->
                DropdownMenuItem(text={Text(t(v.ifEmpty { label }),color=if(selected==v) colors.primary else colors.onSurface)},
                    onClick={onPick(v);open=false})
            }
        }
    }
}
@Composable private fun Section(label:String) {
    Text(label,Modifier.padding(top=17.dp,start=6.dp,bottom=8.dp),fontWeight=SemiBold,color=colors.onSurfaceVariant,fontSize=14.sp)
}
private val listInset=PaddingValues(start=17.dp,end=17.dp,bottom=22.dp)
private val width=Modifier.widthIn(max=680.dp).fillMaxSize()
@Composable private fun News(vm:Store,state:LazyListState,vendor:String,bookmarks:Boolean,back:()->Unit,go:()->Unit) {
    val t=LocalWords.current
    val home=!bookmarks && vendor.isEmpty()
    val list=remember(vm.rows,vm.saved,vm.stars,vm.mode,vm.country,vm.topic,vm.now,vendor,bookmarks) {
        when {
            bookmarks -> vm.saved
            !home -> vm.rows.filter { it.source.company==vendor }.sortedByDescending { it.time }
            else -> selectFeed(vm.rows,vm.stars,vm.mode,vm.country,vm.topic,vm.now)
        }
    }
    val saved=remember(vm.saved){ vm.saved.map { it.url }.toSet() }
    if(home) LaunchedEffect(vm.country,vm.topic,vm.mode) {
        if(state.firstVisibleItemIndex==0) state.scrollToItem(0)
    }
    LazyColumn(width,state=state,contentPadding=listInset) {
        item("header") {
            if(home) {
                Heading(t("今日"),local(vm.now).format(t.date)) { Refresh(vm) }
                Segments(listOf(t("关注优先"),t("最新"),t("只看关注")),vm.mode) { vm.filter(sort=it) }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top=10.dp),
                    horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
                    Picker(t("全部国家"),vm.country,listOf("中国","美国")) { vm.filter(region=it) }
                    Picker(t("全部方向"),vm.topic,topics) { vm.filter(direction=it) }
                    if(vm.country!="" || vm.topic!="") TextButton(onClick={vm.filter("","")}) { Text(t("重置")) }
                }
                val errors=vm.failed.values.count { it }
                val live=vm.last.values.count { it>0 }
                val status=when {
                    live==0 -> t("离线快照 · 2026年12月30日")
                    errors>0 -> t("%d 个来源未更新，已保留旧内容",errors)
                    else -> t("最近同步")+"  "+local(vm.last.values.max()).format(timeFormat)
                }
                Text(status+if(vm.busy.isNotEmpty()) " · "+t("更新中") else "",Modifier.padding(start=4.dp,top=10.dp,bottom=12.dp),
                    color=colors.onSurfaceVariant,fontSize=12.sp)
            } else if(bookmarks) Heading(t("收藏"),t("已保存 %d 篇",list.size))
            else {
                IconButton(onClick=back) { Icon(Icons.AutoMirrored.Filled.ArrowBack,t("返回厂商"),tint=colors.primary) }
                Heading(t(vendor),t(companies.getValue(vendor).first().country)+" · "+t("%d 篇",list.size)) { Follow(vm,vendor) }
            }
        }
        if(list.isEmpty()) item {
            val follow=home && vm.mode==2 && vm.stars.isEmpty()
            Column(Modifier.fillMaxWidth().padding(vertical=48.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                Text(when {bookmarks->t("点文章旁的书签，留到稍后阅读");follow->t("还没有关注厂商");else->t("没有符合条件的资讯")},color=colors.onSurfaceVariant)
                TextButton(onClick={if(follow || bookmarks) go() else if(home) vm.filter("","",0) else vm.refresh()}) {
                    Text(when { follow->t("选择厂商"); bookmarks->t("浏览今日"); home->t("清除筛选");else->t("重试") })
                }
            }
        }
        val groups=if(home) list.groupBy { it.time<vm.now-WEEK } else mapOf(false to list)
        groups.forEach { (old,items) ->
            if(old) item("earlier") {Section(t("更早"))}
            items(items,key={it.url}) { story ->
                StoryRow(story,story.url in saved,story.source.company in vm.stars,vm.last[story.id]==0L,{ vm.current=story }) { vm.bookmark(story) }
            }
        }
    }
}
@Composable private fun Refresh(vm:Store) {
    val t=LocalWords.current
    IconButton(onClick={vm.refresh()},enabled=vm.busy.isEmpty(),modifier=Modifier.background(colors.surface,CircleShape)) {
        if(vm.busy.isNotEmpty()) CircularProgressIndicator(Modifier.size(21.dp),strokeWidth=2.dp)
        else Icon(Icons.Default.Refresh,t("刷新全部"),tint=colors.primary)
    }
}
