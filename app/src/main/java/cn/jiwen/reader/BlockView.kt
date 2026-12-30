package cn.jiwen.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import org.json.JSONArray

@Composable private fun Prose(value:String,small:Boolean=false) {
    val colors=MaterialTheme.colorScheme
    val text=remember(value,colors) {
        buildAnnotatedString {
            value.split(INLINE).forEachIndexed { i,s ->
                if(i%2==0)append(s)
                else withStyle(SpanStyle(fontFamily=FontFamily.Monospace,background=colors.surfaceVariant,
                    fontSize=0.9.em,color=colors.primary)){append(s)}
            }
        }
    }
    SelectionContainer {
        Text(text,fontSize=if(small)14.sp else 17.sp,lineHeight=if(small)22.sp else 28.sp,letterSpacing=0.sp)
    }
}

@Composable internal fun TextBlock(b:Block) {
    val colors=MaterialTheme.colorScheme
    val t=LocalWords.current
    val context=LocalContext.current
    val kind=b.kind.substringBefore(':')
    val shape=RoundedCornerShape(13.dp)
    when(kind) {
        "h","sub" -> Text(b.value.replace(INLINE.toString(),""),Modifier.padding(top=10.dp),
            fontWeight=FontWeight.Bold,fontSize=if(kind=="h")22.sp else 19.sp,lineHeight=29.sp)
        "li" -> {
            val parts=b.kind.split(':')
            Row(Modifier.padding(start=(parts[1].toInt()*16).dp)) {
                Text(parts[2],Modifier.widthIn(min=24.dp).padding(end=6.dp),fontWeight=FontWeight.SemiBold,
                    fontSize=17.sp,lineHeight=28.sp,color=colors.primary)
                Box(Modifier.weight(1f)) { Prose(b.value) }
            }
        }
        "code" -> Column(Modifier.fillMaxWidth().clip(shape).background(Color(0xff171e2b))) {
            Row(Modifier.fillMaxWidth().background(Color(0xff263043)).padding(start=14.dp,end=4.dp),
                verticalAlignment=Alignment.CenterVertically) {
                Text(b.kind.substringAfter(':',"").ifEmpty { t("代码") },Modifier.weight(1f),
                    fontSize=13.sp,color=Color(0xffd3ddef),fontWeight=FontWeight.Medium)
                TextButton(onClick={
                    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("code",b.value))
                    if(android.os.Build.VERSION.SDK_INT<33) Toast.makeText(context,t("已复制"),Toast.LENGTH_SHORT).show()
                }) { Text(t("复制"),color=Color(0xff9acbff)) }
            }
            SelectionContainer {
                Text(b.value,Modifier.horizontalScroll(rememberScrollState()).padding(14.dp),softWrap=false,color=Color(0xffe3ecff),
                    fontFamily=FontFamily.Monospace,fontSize=14.sp,lineHeight=21.sp,letterSpacing=0.sp)
            }
        }
        "table" -> {
            val rows=remember(b.value){ JSONArray(b.value) }
            val columns=(0 until rows.length()).maxOf { rows.getJSONArray(it).length() }
            BoxWithConstraints(Modifier.fillMaxWidth().clip(shape).border(1.dp,colors.outlineVariant,shape)) {
                val size=(maxWidth/columns).coerceAtLeast(128.dp)
                Column(Modifier.horizontalScroll(rememberScrollState())) {
                    for(i in 0 until rows.length()) {
                        val row=rows.getJSONArray(i)
                        Row(Modifier.background(when {i==0->colors.surfaceVariant;i%2==0->colors.background;else->colors.surface})) {
                            repeat(columns) { j->
                                Text(row.optString(j,""),Modifier.width(size).padding(10.dp),fontSize=14.sp,lineHeight=20.sp,
                                    fontWeight=if(i==0)FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                }
            }
        }
        "row","quote" -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(colors.background,shape)) {
            Box(Modifier.width(3.dp).fillMaxHeight().background(colors.primary))
            Box(Modifier.padding(13.dp)) { Prose(b.value,kind=="row") }
        }
        "caption" -> CompositionLocalProvider(LocalContentColor provides colors.onSurfaceVariant) { Prose(b.value,true) }
        else -> Prose(b.value)
    }
}
