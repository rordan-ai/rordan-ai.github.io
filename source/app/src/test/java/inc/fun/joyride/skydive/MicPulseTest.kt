package inc.`fun`.joyride.skydive

import org.junit.Assert.*
import org.junit.Test

class MicPulseTest {
    @Test fun intentionalMuteAndResume() {
        val p = MicPulse()
        p.tick(1)
        p.setPaused(true,200)
        assertFalse(p.stalled(90000))
        p.setPaused(false,90001)
        assertFalse(p.stalled(102000))
        assertTrue(p.stalled(102001))
    }
    @Test fun missingAudio() {
        val p = MicPulse()
        p.tick(900)
        assertFalse(p.stalled(12899))
        assertTrue(p.stalled(12900))
    }
    @Test fun continuousCallbacks() {
        val p = MicPulse()
        for (t in 0L..600000L step 10) {
            p.tick(t)
            assertFalse(p.stalled(t+2000))
        }
    }
    @Test fun distinctCalls() {
        val a = MicPulse()
        val b = MicPulse()
        a.tick(1000)
        b.tick(14000)
        assertTrue(a.stalled(14000))
        assertFalse(b.stalled(14000))
    }
}
