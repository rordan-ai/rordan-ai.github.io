package inc.`fun`.joyride.skydive
import org.junit.Assert.*
import org.junit.Test
class VoiceIntentTest {
    @Test fun navigation(){
        assertEquals("פותח את וייז. מנווט לרחוב הרצל בתל אביב", VoiceIntent.feedback("פתח וייז וקח אותי לרחוב הרצל בתל אביב"))
    }
    @Test fun targeted(){
        val rows=listOf("אבי. בוקר טוב","דורית. ניפגש בערב")
        assertEquals(rows[0],VoiceIntent.select("ההודעה הראשונה במסך",emptyList(),rows))
        assertEquals(rows[1],VoiceIntent.select(VoiceIntent.read("הקרא לי את ההודעה מדורית")!!,emptyList(),rows))
        assertNull(VoiceIntent.select("ההודעה מדורית",emptyList(),rows+rows))
        assertNull(VoiceIntent.read("פתח וייז"))
    }
}