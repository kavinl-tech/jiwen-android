package cn.jiwen.reader

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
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
import java.util.Locale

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
            MaterialTheme(colorScheme=if(dark) night else day) { Reader(store) }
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
private val dateFormat=DateTimeFormatter.ofPattern("M月d日  EEEE",Locale.CHINA)
private val shortFormat=DateTimeFormatter.ofPattern("M月d日",Locale.CHINA)
private val timeFormat=DateTimeFormatter.ofPattern("MM-dd HH:mm",Locale.CHINA)
private fun local(t:Long)=Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault())
private fun date(t:Long):String {
    val d=local(t)
    return if(d.year==LocalDate.now().year) d.format(shortFormat) else d.toLocalDate().toString()
}

@Composable private fun Reader(vm:Store) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var vendor by rememberSaveable { mutableStateOf("") }
    val states=List(4) { rememberLazyListState() }
    val detail=vendor.isNotEmpty()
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
                            Text(name,color=tint,fontSize=12.sp,fontWeight=Medium)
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
    "OpenAI" to ("O" to 0xff086f67), "Anthropic" to ("A" to 0xffaf4b30),
    "Microsoft" to ("M" to 0xff0067b8), "NVIDIA" to ("N" to 0xff487607),
    "Intel" to ("i" to 0xff1478b5), "AMD" to ("A" to 0xffb02b3a),
    "字节跳动" to ("字" to 0xff16768b), "阿里巴巴" to ("阿" to 0xffb84900),
    "腾讯" to ("腾" to 0xff2057c1), "智谱" to ("智" to 0xff5742cd),
    "MiniMax" to ("M" to 0xffb82968), "月之暗面" to ("K" to 0xff232a42))
@Composable private fun Badge(name:String,large:Boolean=false) {
    val (letter,ink)=badges.getValue(name)
    Box(Modifier.size(if(large)42.dp else 23.dp).background(Color(ink),RoundedCornerShape(if(large)13.dp else 7.dp)),
        contentAlignment=Alignment.Center) {
        Text(letter,color=Color.White,fontSize=if(large)20.sp else 13.sp,lineHeight=if(large)24.sp else 16.sp,fontWeight=Bold)
    }
}

@Composable private fun StoryRow(item:Story,isSaved:Boolean,star:Boolean,snapshot:Boolean,save:()->Unit) {
    val ctx=LocalContext.current
    val source=item.source
    Surface(Modifier.fillMaxWidth().padding(bottom=10.dp),shape=rounded) {
        Column(Modifier.clickable {
            try { ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(item.url)).addCategory(Intent.CATEGORY_BROWSABLE)) }
            catch(e:Exception) { Toast.makeText(ctx,"请先安装可打开网页的浏览器",Toast.LENGTH_SHORT).show() }
        }.padding(start=16.dp,end=9.dp,top=7.dp,bottom=15.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Badge(source.company)
                Spacer(Modifier.width(7.dp))
                Text(source.company,fontSize=14.sp,fontWeight=SemiBold)
                if(star) Icon(painterResource(R.drawable.followed),"已关注",Modifier.padding(start=4.dp).size(13.dp),tint=Color(0xffef9f13))
                Spacer(Modifier.weight(1f))
                Text(date(item.time),fontSize=12.sp,color=colors.onSurfaceVariant)
                IconButton(onClick=save) {
                    Icon(painterResource(if(isSaved) R.drawable.marked else R.drawable.mark),
                        if(isSaved)"移除收藏" else "收藏文章",Modifier.size(20.dp),tint=if(isSaved)colors.primary else colors.onSurfaceVariant)
                }
            }
            Text(item.title,Modifier.padding(end=9.dp),fontSize=19.sp,lineHeight=26.sp,fontWeight=SemiBold,letterSpacing=(-0.3).sp)
            Row(Modifier.padding(top=9.dp,end=8.dp),verticalAlignment=Alignment.CenterVertically) {
                Text(item.tags.first(),color=colors.primary,fontSize=12.sp,fontWeight=Medium)
                Text("  ·  "+source.label+if(snapshot)"  ·  快照" else "",fontSize=12.sp,color=colors.onSurfaceVariant)
            }
        }
    }
}
@Composable private fun Follow(vm:Store,name:String) {
    val selected=name in vm.stars
    IconButton(onClick={vm.follow(name)}) {
        Icon(painterResource(if(selected)R.drawable.followed else R.drawable.follow),
            if(selected)"取消关注$name" else "关注$name",tint=if(selected)Color(0xffef9f13) else colors.onSurfaceVariant)
    }
}
@Composable private fun Vendors(vm:Store,state:LazyListState,open:(String)->Unit) {
    var topic by rememberSaveable { mutableStateOf("") }
    LazyColumn(width,state=state,contentPadding=listInset) {
        item {
            Heading("厂商","已关注 ${vm.stars.size} / ${companies.size} 家")
            Picker("全部方向",topic,topics) { topic=it }
        }
        for(country in listOf("中国","美国")) {
            val names=companies.filter { (name,channels) -> channels.first().country==country &&
                (topic.isBlank() || topic in companyTopics(name)) }.keys
            if(names.isNotEmpty()) {
                item { Section(country+"  ·  "+names.size) }
                items(names.toList(),key={it}) { name ->
                    Surface(Modifier.fillMaxWidth().padding(bottom=6.dp),shape=RoundedCornerShape(17.dp)) {
                        Row(Modifier.clickable { open(name) }.padding(start=14.dp,end=5.dp,top=12.dp,bottom=12.dp),
                            verticalAlignment=Alignment.CenterVertically) {
                            Badge(name,true)
                            Column(Modifier.weight(1f).padding(horizontal=12.dp)) {
                                Text(if(name=="月之暗面")"月之暗面 · Kimi" else name,fontSize=17.sp,fontWeight=SemiBold)
                                Text(companyTopics(name).joinToString(" · "),fontSize=12.sp,color=colors.onSurfaceVariant,lineHeight=18.sp)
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
    LazyColumn(width,state=state,contentPadding=listInset) {
        item {
            Heading("设置","技闻  1.0.0")
            Section("外观")
            Segments(listOf("跟随系统","浅色","深色"),vm.theme,vm::display)
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("资讯来源",Modifier.weight(1f),fontSize=22.sp,fontWeight=Bold)
                Refresh(vm)
            }
            Text("打开应用时若距上次刷新超过 30 分钟，会自动检查更新。无法连接时保留上次的内容。点击右侧按钮可单独重试。",
                Modifier.padding(top=6.dp,bottom=14.dp),fontSize=13.sp,lineHeight=19.sp,color=colors.onSurfaceVariant)
        }
        items(sources,key={it.id}) { s ->
            val updating=s.id in vm.busy
            val error=vm.failed[s.id]==true
            val last=vm.last[s.id] ?: 0L
            Surface(Modifier.padding(bottom=4.dp).fillMaxWidth(),shape=RoundedCornerShape(15.dp)) {
                Row(Modifier.padding(start=15.dp,end=5.dp,top=7.dp,bottom=7.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.company+" · "+s.label,fontWeight=Medium,fontSize=15.sp)
                        val time=if(last==0L)"内置快照" else local(last).format(timeFormat)
                        Text(when {updating->"更新中";error->"更新失败 · $time";else->time},
                            fontSize=12.sp,color=if(error && !updating) colors.error else colors.onSurfaceVariant)
                    }
                    IconButton(onClick={vm.refresh(s)},enabled=!updating) {
                        if(updating) CircularProgressIndicator(Modifier.size(17.dp),strokeWidth=2.dp)
                        else Icon(Icons.Default.Refresh,"重试"+s.label,tint=colors.primary)
                    }
                }
            }
        }
        item {
            Text("关注和收藏仅保存在此设备。标题来自厂商及其公开项目，点击后使用浏览器阅读原文。",Modifier.padding(12.dp),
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
    var open by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.clip(CircleShape).background(colors.surface).clickable { open=true }
            .padding(start=12.dp,end=6.dp,top=10.dp,bottom=10.dp),verticalAlignment=Alignment.CenterVertically) {
            Text(selected.ifEmpty { label },color=if(selected.isBlank())colors.onSurface else colors.primary,fontSize=14.sp)
            Icon(Icons.Default.KeyboardArrowDown,null,Modifier.size(19.dp),tint=colors.onSurfaceVariant)
        }
        DropdownMenu(expanded=open,onDismissRequest={ open=false },containerColor=colors.surface) {
            (listOf("")+values).forEach { v ->
                DropdownMenuItem(text={Text(v.ifEmpty { label },color=if(selected==v) colors.primary else colors.onSurface)},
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
                Heading("今日",local(vm.now).format(dateFormat)) { Refresh(vm) }
                Segments(listOf("关注优先","最新","只看关注"),vm.mode) { vm.filter(sort=it) }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top=10.dp),
                    horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
                    Picker("全部国家",vm.country,listOf("中国","美国")) { vm.filter(region=it) }
                    Picker("全部方向",vm.topic,topics) { vm.filter(direction=it) }
                    if(vm.country!="" || vm.topic!="") TextButton(onClick={vm.filter("","")}) { Text("重置") }
                }
                val errors=vm.failed.values.count { it }
                val live=vm.last.values.count { it>0 }
                val status=when {
                    live==0 -> "离线快照 · 2026年12月30日"
                    errors>0 -> "$errors 个来源未更新，已保留旧内容"
                    else -> "最近同步  "+local(vm.last.values.max()).format(timeFormat)
                }
                Text(status+if(vm.busy.isNotEmpty()) " · 更新中" else "",Modifier.padding(start=4.dp,top=10.dp,bottom=12.dp),
                    color=colors.onSurfaceVariant,fontSize=12.sp)
            } else if(bookmarks) Heading("收藏","已保存 ${list.size} 篇")
            else {
                IconButton(onClick=back) { Icon(Icons.AutoMirrored.Filled.ArrowBack,"返回厂商",tint=colors.primary) }
                Heading(vendor,companies.getValue(vendor).first().country+" · ${list.size} 篇") { Follow(vm,vendor) }
            }
        }
        if(list.isEmpty()) item {
            val follow=home && vm.mode==2 && vm.stars.isEmpty()
            Column(Modifier.fillMaxWidth().padding(vertical=48.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                Text(when {bookmarks->"点文章旁的书签，留到稍后阅读";follow->"还没有关注厂商";else->"没有符合条件的资讯"},color=colors.onSurfaceVariant)
                TextButton(onClick={if(follow || bookmarks) go() else if(home) vm.filter("","",0) else vm.refresh()}) {
                    Text(when { follow->"选择厂商"; bookmarks->"浏览今日"; home->"清除筛选";else->"重试" })
                }
            }
        }
        val groups=if(home) list.groupBy { it.time<vm.now-WEEK } else mapOf(false to list)
        groups.forEach { (old,items) ->
            if(old) item("earlier") {Section("更早")}
            items(items,key={it.url}) { story ->
                StoryRow(story,story.url in saved,story.source.company in vm.stars,vm.last[story.id]==0L) { vm.bookmark(story) }
            }
        }
    }
}
@Composable private fun Refresh(vm:Store) {
    IconButton(onClick={vm.refresh()},enabled=vm.busy.isEmpty(),modifier=Modifier.background(colors.surface,CircleShape)) {
        if(vm.busy.isNotEmpty()) CircularProgressIndicator(Modifier.size(21.dp),strokeWidth=2.dp)
        else Icon(Icons.Default.Refresh,"刷新全部",tint=colors.primary)
    }
}
