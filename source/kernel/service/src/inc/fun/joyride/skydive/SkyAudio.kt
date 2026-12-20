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

    fun mode(p:SharedPreferences) = resolve(p.getInt("skyAudio69",-1),
        p.getBoolean("muteSky",false),
        p.getBoolean("spoken66",false) && p.getBoolean("skyRead",true))
}
