package inc.`fun`.joyride.skydive
import org.junit.Assert.*
import org.junit.Test

class ReadingContextTest {
    private val feed=listOf(
        VoiceIntent.Piece("לוגו פייסבוק",1,heading=true),
        VoiceIntent.Piece("דורית",40,"author",true,1),
        VoiceIntent.Piece("העדכון הראשון",75,"post_body",group=1),
        VoiceIntent.Piece("יובל",200,"author",true,2),
        VoiceIntent.Piece("העדכון השני",250,"post_body",group=2),
        VoiceIntent.Piece("דורית",300,"author",true,3),
        VoiceIntent.Piece("העדכון השלישי",350,"post_body",group=3))
    private fun pick(q:String)=VoiceIntent.onScreen(q,"com.facebook.katana",feed)
    @Test fun repeatIsFreshAndWindowBound(){
        val memory=ReadingContext()
        memory.remember("הפוסט השני",7,50)
        for(command in listOf("תקראי לי עוד פעם","קראי שוב","תקריאי לי","עוד פעם","שוב")){
            val req=memory.resolve(command,7,99,true)!!
            assertEquals("העדכון השני",pick(req))
            assertNull(VoiceIntent.onScreen(req,"com.facebook.katana",feed.take(3)))
        }
        assertNull(memory.resolve("עוד פעם",8,99,true))
        assertNull(memory.resolve("שוב",7,90051,true))
        assertEquals("הפוסט",memory.resolve("הקרא לי",8,99,true))
        memory.reset()
        assertNull(memory.resolve("שוב",7,100,true))
        assertNull(memory.resolve("שלחי את זה",7,100,true))
    }
    @Test fun moveAndCorrect(){
        val memory=ReadingContext()
        memory.remember("הפוסט הראשון",7,50)
        assertEquals("העדכון השני",pick(memory.resolve("הפוסט הבא",7,99,true)!!))
        assertEquals("העדכון השלישי",pick(memory.resolve("לא, הראשון מלמטה",7,99,true)!!))
        memory.remember("הפוסט הראשון של דורית",7,150)
        assertEquals("העדכון השלישי",pick(memory.resolve("תקראי את הפוסט הבא",7,300,true)!!))
        assertNull(pick(memory.resolve("הפוסט הקודם",7,300,true)!!))
    }
    @Test fun ordinaryTextByPositionAndAnchor(){
        val page=listOf(VoiceIntent.Piece("Bar logo",10,"app_logo"),VoiceIntent.Piece("שעות פתיחה",70,heading=true),
            VoiceIntent.Piece("ראשון עד חמישי",125),VoiceIntent.Piece("ביום שישי סגור",210))
        fun match(q:String)=VoiceIntent.onScreen(q,"example.app",page)
        assertEquals("ראשון עד חמישי",match("הטקסט מתחת לכותרת שעות פתיחה"))
        assertEquals("ביום שישי סגור",match("השורה הראשונה מלמטה"))
        assertEquals("שעות פתיחה",match("הכותרת הראשונה"))
        assertNull(match("השורה החמישית"))
        assertNull(match("השורה מתחת לכתובת"))
    }
    @Test fun titleAndLogoChildrenDoNotHideParentDescription(){
        assertFalse(ScreenReader.hasBody(listOf(VoiceIntent.Piece("Facebook logo",10),
            VoiceIntent.Piece("דורית ישראלי",15,"author",true)),true))
        assertTrue(ScreenReader.hasBody(feed,true))
        val one=listOf(VoiceIntent.Piece("פייסבוק לוגו, טקסט עדכני להקראה",50,description=true))
        assertEquals("טקסט עדכני להקראה",VoiceIntent.onScreen("הפוסט","com.facebook.katana",one))
        assertEquals("",VoiceIntent.read("קראי לי בבקשה"))
        assertEquals("העדכון השני",pick("הפוסט שכתוב בו העדכון השני"))
        val m=ReadingContext()
        m.remember("הפוסט מאת דורית",1,100)
        assertEquals("העדכון השלישי",pick(m.resolve("הבא",1,120,true)!!))
        assertEquals("העדכון השלישי",pick(m.resolve("לא השני",1,120,true)!!))
    }
    @Test fun mergedDescriptionAndExplicitSearch(){
        val mixed=listOf(VoiceIntent.Piece("Facebook logo\nמה בראש שלך?\nאירוע חגיגי בעיר\nשורה נוספת\nשיתוף",70,description=true))
        assertEquals("אירוע חגיגי בעיר\nשורה נוספת",VoiceIntent.onScreen("הפוסט","com.facebook.katana",mixed))
        assertEquals("העדכון השני",pick("הפוסט שמכיל את העדכון השני"))
        assertNull(pick("הפוסט בנושא הלימודים"))
    }
}
