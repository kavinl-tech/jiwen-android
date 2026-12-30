package cn.jiwen.reader

import android.content.Context
import org.json.JSONArray

data class Brief(val title:String,val text:String)
internal fun offlineBrief(ctx:Context,url:String,index:Int):Brief? {
    val a=JSONArray(ctx.assets.open("briefs.json").bufferedReader().use { it.readText() })
    for(i in 0 until a.length()) {
        val row=a.getJSONArray(i)
        if(row.getString(0)!=url) continue
        val convert=if(index==2) scriptConverter(2) else { text:String->text }
        val col=if(index==3)2 else 1
        return Brief(convert(row.getString(col)),convert(row.getString(col+2)))
    }
    return null
}
