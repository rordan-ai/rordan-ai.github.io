package inc.`fun`.joyride.skydive

import inc.`fun`.joyride.skydive.ShadeRecovery.Action.*
import org.junit.Assert.*
import org.junit.Test

class ShadeTest {
    @Test fun noDragLeavesStopAvailable() {
        val s = ShadeRecovery()
        assertEquals(NONE,s.check(0,true))
        assertEquals(HINT,s.check(800,true))
        assertEquals(NONE,s.check(2500,true))
    }
    @Test fun agentDragOnceOnly() {
        val s = ShadeRecovery()
        s.drag(100)
        assertEquals(NONE,s.check(300,true))
        assertEquals(DISMISS,s.check(1000,true))
        assertEquals(NONE,s.check(1450,true))
        assertEquals(NONE,s.check(1500,false))
        assertEquals(NONE,s.check(1600,true))
        assertEquals(HINT,s.check(2300,true))
    }
    @Test fun neverDismissOtherWindowsOrStaleSwipe() {
        val s = ShadeRecovery()
        s.drag(100)
        assertEquals(NONE,s.check(500,false))
        assertEquals(NONE,s.check(1200,false))
        assertEquals(NONE,s.check(3000,true))
        assertEquals(HINT,s.check(3800,true))
    }
}
