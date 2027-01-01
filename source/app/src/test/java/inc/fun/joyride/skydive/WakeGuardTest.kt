package inc.`fun`.joyride.skydive
import org.junit.Assert.*
import org.junit.Test
class WakeGuardTest {
    @Test fun matchesOnlySelectedName(){
        for(n in WakePolicy.NAMES)for(word in WakePolicy.NAMES){
            assertEquals(n==word,WakePolicy.matches(n,"hey $word",arrayOf("hey",word),doubleArrayOf(.95,1.0)))
        }
    }
    @Test fun rejectsLowConfidence(){
        for(score in doubleArrayOf(.1,.714,.84,Double.NaN,1.01))
            assertFalse(WakePolicy.matches("joy","hey joy",arrayOf("hey","joy"),doubleArrayOf(1.0,score)))
    }
    @Test fun exactPhrase(){
        assertFalse(WakePolicy.matches("joy","hey joy go",arrayOf("hey","joy"),doubleArrayOf(1.0,1.0)))
        assertEquals("joy",WakePolicy.safe("bogus"))
        assertEquals("joy",WakePolicy.safe(null))
    }
    @Test fun greetingVariants(){
        assertTrue(WakePolicy.matches("joy","hi joy",arrayOf("hi","joy"),doubleArrayOf(.72,.95)))
        assertFalse(WakePolicy.matches("joy","hi joy",arrayOf("hey","joy"),doubleArrayOf(.95,.95)))
    }
    @Test fun noiseAtEdges(){
        assertEquals("hey joy",WakePolicy.candidate("[unk] hey joy [unk]"))
        assertEquals("hey [unk] joy",WakePolicy.candidate("hey [unk] joy"))
        assertEquals("hi max",WakePolicy.candidate("hi max"))
    }
    @Test fun bounded(){
        assertTrue(WakePolicy.usable(100,3600100,3600099))
        assertFalse(WakePolicy.usable(100,3600100,3600100))
        assertFalse(WakePolicy.usable(100,3600101,300))
    }

    @Test fun conversationsNeverRenewStandby(){
        val start=2000L
        assertEquals(3600000L,WakePolicy.remaining(start,start))
        assertEquals(2400000L,WakePolicy.remaining(start,start+1200000L))
        assertEquals(1L,WakePolicy.remaining(start,start+3599999L))
        assertEquals(0L,WakePolicy.remaining(start,start+3600000L))
        assertEquals(0L,WakePolicy.remaining(start,start-1))
        assertEquals(0L,WakePolicy.remaining(-1,100))
    }
}