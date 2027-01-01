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

    @Test fun spokenEntry(){
        for(s in listOf("כנסי לוויז","היכנסי לווייז.","תיכנסי ל-Waze","כנסי לווייז"))assertEquals("אני נכנסת לוייז", VoiceIntent.feedback(s))
    }
    @Test fun chatAndList(){
        val p=listOf(VoiceIntent.Piece("אחרונה",800,"message_text"),VoiceIntent.Piece("קודמת",100,"message_text"),VoiceIntent.Piece("12:45",900))
        val q=VoiceIntent.read("תקריאי לי את ההודעה האחרונה בוואטסאפ.")!!
        assertEquals("אחרונה",VoiceIntent.onScreen(q,"com.whatsapp",p))
        assertNull(VoiceIntent.onScreen(q,"com.facebook.katana",p))
        assertEquals("קודמת",VoiceIntent.onScreen(q,"com.whatsapp.w4b",p.map{it.copy(id="conversations_row_message")}))
        assertNull(VoiceIntent.onScreen(q,"com.whatsapp",emptyList()))
    }
    @Test fun feed(){
        val p=listOf(VoiceIntent.Piece("Facebook",0,heading=true),VoiceIntent.Piece("כותרת שנייה",400,heading=true),VoiceIntent.Piece("כותרת ראשונה",120,heading=true))
        assertEquals("כותרת ראשונה",VoiceIntent.onScreen("הכותרת הראשונה מלמעלה בפייסבוק","com.facebook.katana",p))
    }
}