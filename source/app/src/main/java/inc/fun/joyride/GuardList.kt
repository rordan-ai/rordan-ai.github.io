package inc.`fun`.joyride

import inc.`fun`.joyride.skydive.Gate
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

internal object GuardList {
    private fun prefs(c:Context)=c.getSharedPreferences("restricted_apps",Context.MODE_PRIVATE)
    fun reviewed(c:Context)=prefs(c).getBoolean("reviewed",false)
    fun blocked(c:Context)=prefs(c).getStringSet("blocked",emptySet()).orEmpty().toSet()
    fun save(c:Context,items:Set<String>)=prefs(c).edit().putStringSet("blocked",items.toSet()).putBoolean("reviewed",true).commit()
    fun apps(c:Context):List<Pair<String,String>>{
        val pm=c.packageManager
        val rows=mutableMapOf<String,String>()
        for(category in listOf(Intent.CATEGORY_LAUNCHER,Intent.CATEGORY_HOME)){
            for(info in pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(category),PackageManager.ResolveInfoFlags.of(0))){
                val pkg=info.activityInfo.packageName
                if(Gate.ordinary(pkg,c.packageName))rows[pkg]=info.loadLabel(pm).toString().take(70)
            }
        }
        for(pkg in blocked(c))rows.putIfAbsent(pkg,"לא זמינה כעת")
        return rows.map{it.key to it.value}.sortedBy{it.second.lowercase()}
    }
}
