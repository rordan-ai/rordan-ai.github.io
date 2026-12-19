package inc.`fun`.joyride
import org.junit.Assert.*
import org.junit.Test

class ReplyTest{
 @Test fun question(){assertEquals("פתח דפדפן?",SpokenReply.render("פתח דפדפן?"))}
 @Test fun failed(){assertEquals("פתיחת האפליקציה נכשלה",SpokenReply.render("פתיחת האפליקציה נכשלה"))}
 @Test fun present(){assertEquals("פותח וייז",SpokenReply.render("פתח וייז"))}
 @Test fun names(){assertEquals("פותח את המחשבון",SpokenReply.render("פתח את המחשבון"))}
 @Test fun progress(){assertEquals("פותח Maps",SpokenReply.render("Opening Maps"))}
 @Test fun result(){assertEquals("התוצאה היא 30",SpokenReply.render("התוצאה היא 30"))}
 @Test fun denial(){assertEquals("לא הצלחתי לפתוח",SpokenReply.render("לא הצלחתי לפתוח"))}
 @Test fun preserve(){assertEquals("פותח את הדפדפן",SpokenReply.render("פותח את הדפדפן"))}
}
