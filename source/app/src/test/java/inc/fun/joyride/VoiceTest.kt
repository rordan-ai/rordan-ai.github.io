package inc.`fun`.joyride
import org.junit.Assert.*
import org.junit.Test
class VoiceTest {
 @Test fun telegram(){assertEquals("פתח את החלון",SpokenReply.forWindow("פתח את החלון","org.telegram.messenger"))}
 @Test fun literal(){assertEquals("חפש אותי",SpokenReply.forWindow("להקראה: חפש אותי","other"))}
 @Test fun feedback(){assertEquals("פותח דפדפן",SpokenReply.forWindow("פתח דפדפן","other"))}
 @Test fun names(){assertEquals(listOf("פותח וייז"),SpeechText.parts("פותח Waze"))}
 @Test fun math(){assertEquals(listOf("התוצאה היא שלושים"),SpeechText.parts("התוצאה היא 30"))}
 @Test fun limit(){assertTrue(SpeechText.parts("שלום ".repeat(250)).all{it.length<=91})}
 @Test fun noText(){assertTrue(SpeechText.parts("!!").isEmpty())}
 @Test fun split(){assertEquals(listOf("שלום","אני בדרך"),SpeechText.parts("שלום. אני בדרך"))}
}
