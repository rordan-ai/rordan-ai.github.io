package inc.`fun`.joyride.skydive

import org.junit.Assert.*
import org.junit.Test

class GuardTest {
    private val own="inc.fun.joyride.guarded.debug"
    private val normal=setOf("com.waze","com.sec.android.app.popupcalculator","test.bank","test.bank.beta")
    @Test fun defaultOpen(){for(pkg in normal)assertTrue(Gate.allows(pkg,own,normal,emptySet()))}
    @Test fun exactMatch(){
        for(mask in 0..15){
            val denied=normal.filterIndexed{i,_->mask and (1 shl i)!=0}.toSet()
            for(pkg in normal)assertEquals(pkg !in denied,Gate.allows(pkg,own,normal,denied))
        }
    }
    @Test fun protectedRegardlessOfList(){
        for(pkg in listOf("","android","com.android.systemui","com.android.settings","com.android.packageinstaller",
            "com.google.android.permissioncontroller",own))assertFalse(Gate.allows(pkg,own,normal+pkg,emptySet()))
    }
    @Test fun unknownWindow(){assertFalse(Gate.allows("unlisted",own,normal,emptySet()))}
}
