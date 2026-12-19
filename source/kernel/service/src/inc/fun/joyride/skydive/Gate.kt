package inc.`fun`.joyride.skydive

internal object Gate {
    private val protected = setOf("android","com.android.systemui","com.android.settings",
        "com.android.permissioncontroller","com.google.android.permissioncontroller",
        "com.android.packageinstaller","com.google.android.packageinstaller")
    fun ordinary(pkg:String,own:String)=pkg.isNotBlank() && pkg!=own && pkg !in protected
    fun allows(pkg:String,own:String,listed:Set<String>,blocked:Set<String>) =
        ordinary(pkg,own) && pkg in listed && pkg !in blocked
}
