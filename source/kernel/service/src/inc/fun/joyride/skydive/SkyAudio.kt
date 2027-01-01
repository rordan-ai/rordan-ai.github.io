package inc.`fun`.joyride.skydive

import android.content.SharedPreferences

internal object SkyAudio {
    const val DIRECT=0
    const val READ=1
    const val SILENT=2

    fun resolve(saved:Int, muted:Boolean, read:Boolean):Int = when {
        saved in DIRECT..SILENT -> saved
        !muted -> DIRECT
        read -> READ
        else -> SILENT
    }

    fun select(saved:Int,old:Int,android:Boolean):Int = when {
        saved in 0..4 -> saved
        old==SILENT -> 2
        old==READ && android -> 1
        else -> 0
    }
    fun preference(p:SharedPreferences)=select(p.getInt("voice610",-1),
        resolve(p.getInt("skyAudio69",-1),p.getBoolean("muteSky",false),
        p.getBoolean("spoken66",false) && p.getBoolean("skyRead",true)),p.getBoolean("ttsNetwork",false))
    fun route(n:Int)=when(n){0,1,4->READ;3->DIRECT;else->SILENT}
    fun mode(p:SharedPreferences)=route(preference(p))
}
