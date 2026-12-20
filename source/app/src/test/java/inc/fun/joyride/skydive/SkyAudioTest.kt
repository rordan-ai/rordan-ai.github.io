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

    @Test fun newDefaultReadsText() {
        assertEquals(SkyAudio.READ,SkyAudio.route(SkyAudio.select(-1,SkyAudio.DIRECT,false)))
    }
    @Test fun migrateMutedAndAndroid() {
        assertEquals(2,SkyAudio.select(-1,SkyAudio.SILENT,true))
        assertEquals(1,SkyAudio.select(-1,SkyAudio.READ,true))
    }
    @Test fun independentNewChoices() {
        for (i in 0..3) assertEquals(i,SkyAudio.select(i,2,false))
        assertEquals(listOf(1,1,2,0), (0..3).map { SkyAudio.route(it) })
    }
    @Test fun unexpectedRouteIsSilent() {
        assertEquals(SkyAudio.SILENT,SkyAudio.route(-1))
    }
}
