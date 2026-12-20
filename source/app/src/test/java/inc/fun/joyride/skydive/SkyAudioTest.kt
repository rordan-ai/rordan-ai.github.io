package inc.`fun`.joyride.skydive
import org.junit.Assert.assertEquals
import org.junit.Test

class SkyAudioTest {
    @Test fun directSuppressesDuplicateReading() {
        assertEquals(SkyAudio.DIRECT,SkyAudio.resolve(-1,false,true))
    }
    @Test fun respectSavedMute() {
        assertEquals(SkyAudio.SILENT,SkyAudio.resolve(-1,true,false))
        assertEquals(SkyAudio.READ,SkyAudio.resolve(-1,true,true))
    }
    @Test fun explicitChoiceWins() {
        for(mode in 0..2) assertEquals(mode,SkyAudio.resolve(mode,true,false))
    }
}
