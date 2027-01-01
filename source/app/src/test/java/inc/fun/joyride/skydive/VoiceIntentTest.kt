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

    @Test fun namedMessageBeforePosition(){
        val p=listOf(VoiceIntent.Piece("דורית",10,"sender_name",false,1),VoiceIntent.Piece("שלי",20,"message_text",false,1),
            VoiceIntent.Piece("יובל",100,"sender_name",false,2),VoiceIntent.Piece("אחר",110,"message_text",false,2))
        val q=VoiceIntent.read("אפשר להקריא לי את ההודעה האחרונה מדורית בוואטסאפ?")!!
        assertEquals("שלי",VoiceIntent.onScreen(q,"com.whatsapp",p))
        assertNull(VoiceIntent.onScreen(q,"com.whatsapp",p.map{it.copy(group=1)}))
        assertNull(VoiceIntent.onScreen("ההודעה האחרונה מגל","com.whatsapp",p))
    }
    @Test fun titleBeforeAuthor(){
        val p=listOf(VoiceIntent.Piece("שם המחבר",10,"author",true),VoiceIntent.Piece("חדשות היום",20,"post_title"))
        assertEquals("חדשות היום",VoiceIntent.onScreen("כותרת של פוסט בפייסבוק","com.facebook.katana",p))
    }
    @Test fun timeoutAndLateFrame(){
        val gate=CaptureGate()
        val old=gate.begin(10)
        assertEquals(CaptureGate.Result.WAIT,gate.poll(2509))
        assertEquals(CaptureGate.Result.RETRY,gate.poll(2510))
        val current=gate.begin(2600)
        assertFalse(gate.accepts(old))
        gate.finish(old)
        assertTrue(gate.accepts(current))
        gate.posted(current,2640)
        assertFalse(gate.accepts(current))
        assertEquals(CaptureGate.Result.STOP,gate.poll(5200))
        gate.finish(current)
        assertEquals(CaptureGate.Result.READY,gate.poll(5210))
    }
    @Test fun singleReplyAfterCancellation(){
        val results=mutableListOf<Boolean>()
        val once=Once{results.add(it)}
        once.finish(false);once.finish(true)
        assertEquals(listOf(false),results)
    }
    @Test fun transcriptNeverSentAsControl(){
        val inputs=listOf("session.created","conversation.item.input_audio_transcription.completed","computer.commands","computer.safety.started")
        assertEquals(listOf("session.created","computer.commands","computer.safety.started"),inputs.filterNot(::localTranscript))
    }

    @Test fun appNamesAreNotSenders(){
        val rows=listOf(VoiceIntent.Piece("בוקר טוב",100,"message_text"))
        for(q in listOf("ההודעה האחרונה של הוואטסאפ","ההודעה האחרונה בווטסאפ","הודעה אחרונה מהוואטסאפ","ההודעה הראשונה מלמעלה במסך")){
            assertEquals(q,"בוקר טוב",VoiceIntent.onScreen(q,"com.whatsapp",rows))
        }
    }
    @Test fun targetedPost(){
        val p=listOf(VoiceIntent.Piece("מחבר אחר לגמרי",10,"author",true,1),VoiceIntent.Piece("מזג האוויר",20,"post_title",true,1),
            VoiceIntent.Piece("דורית",30,"author",true,2),VoiceIntent.Piece("מדד הבורסה",40,"post_title",true,2))
        assertEquals("מזג האוויר",VoiceIntent.onScreen("הכותרת הראשונה על המסך","com.facebook.katana",p))
        assertNull(VoiceIntent.onScreen("הפוסט של יובל","com.facebook.katana",p))
        assertEquals("מדד הבורסה",VoiceIntent.onScreen("הכותרת של הפוסט של דורית בפייסבוק","com.facebook.katana",p))
        assertEquals("מדד הבורסה",VoiceIntent.onScreen("הכותרת על הבורסה","com.facebook.katana",p))
    }

    @Test fun voiceQuickStartRequiresFreshLocalDetection(){
        val ticket=WakeTicket()
        assertFalse(ticket.consume(null,1))
        val id=ticket.issue(10)
        assertFalse(ticket.consume("other",11))
        assertTrue(ticket.consume(id,100))
        assertFalse(ticket.consume(id,101))
        assertFalse(ticket.consume(ticket.issue(200),5201))
    }

    @Test fun feedbackWithAndWithoutSpeechTranscript(){
        assertEquals("אני פותחת את וואטסאפ",VoiceIntent.feedback("בבקשה תפתחי לי את וואטסאפ."))
        assertEquals("אני נכנסת לוייז",VoiceIntent.actionLabel("Opening Waze"))
        assertEquals("אני מחפשת",VoiceIntent.actionLabel("Searching for private content"))
        assertEquals("אני מקלידה",VoiceIntent.feedback("תכתבי הודעה לדורית"))
        assertNull(VoiceIntent.actionLabel("תוכן הודעה פרטית"))
        assertNull(VoiceIntent.feedback("תקריאי לי את ההודעה האחרונה"))
    }

    @Test fun changedWindowDiscoveredWhenRefreshingTarget(){
        assertFalse(sameReadWindow(13L,14L))
        assertTrue(sameReadWindow(15L,15L))
    }
}