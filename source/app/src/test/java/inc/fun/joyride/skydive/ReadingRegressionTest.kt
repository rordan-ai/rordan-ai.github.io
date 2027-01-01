package inc.`fun`.joyride.skydive

import inc.`fun`.joyride.skydive.VoiceIntent.Piece
import org.junit.Assert.*
import org.junit.Test

/** Synthetic accessibility snapshots, including nodes without Android resource IDs. */
class ReadingRegressionTest {
    private val facebook = "com.facebook.katana"
    private val first = "היום נפתח שביל חדש ליד הנחל."
    private val second = "הופעה בפארק תתקיים ביום שישי."
    private val third = "שעות הפתיחה של הספרייה משתנות."
    private fun spoken(command: String, items: List<Piece>, app: String = facebook) =
        VoiceIntent.onScreen(requireNotNull(VoiceIntent.read(command)) { command }, app, items)

    @Test fun logoHeadingOrUnlabelledIconMustNeverWin() {
        val body = Piece(first, 350)
        for (label in listOf("Facebook logo", "פייסבוק לוגו", "לוגו פייסבוק", "\u200fFacebook Logo\u200e")) {
            for (heading in listOf(false, true)) {
                val logo = Piece(label, 12, heading = heading)
                val items = listOf(logo, body)
                assertEquals(label, first, spoken("הקרא לי את הפוסט בפייסבוק", items))
                assertEquals(label, first, spoken("תקריאי לי שוב את הפוסט הראשון", items))
                assertNull(label, spoken("קראי לי את הפוסט", listOf(logo)))
            }
        }
    }

    @Test fun toolbarAndComposerAreNotPosts() {
        val ui = listOf(
            Piece("Facebook logo", 10, "logo"),
            Piece("חיפוש בפייסבוק", 22, "search_button"),
            Piece("מה בראש שלך?", 90),
            Piece("הצעות עבורך", 140),
            Piece("Like", 500), Piece("שתף", 510)
        )
        assertNull(spoken("הקרא לי את הפוסט הראשון", ui, "com.facebook.lite"))
        assertEquals(first, spoken("הקרא לי את הפוסט הראשון", ui + Piece(first, 300)))
    }

    @Test fun legitimateFacebookTextIsContent() {
        val article = "פייסבוק הודיעה על פתיחת מרכז חדש בישראל"
        assertEquals(article, spoken("הקריאי לי את הפוסט", listOf(
            Piece("פייסבוק לוגו", 10, heading = true), Piece(article, 300, "post_message"))))
    }

    @Test fun postBodyAndHeadlineAreDifferentRequests() {
        val body = "$first\nהשביל פתוח בכל יום עד הערב."
        val title = "טיול לסוף השבוע"
        val items = listOf(
            Piece("דורית", 100, "author", true, 1),
            Piece(title, 130, "post_title", true, 1),
            Piece(body, 180, "post_message", group = 1)
        )
        assertEquals(title, spoken("הקריאי לי את הכותרת של הפוסט הראשון", items))
        val result = spoken("הקרא לי את הפוסט הראשון", items).orEmpty()
        assertTrue(result, first in result && "השביל פתוח בכל יום עד הערב" in result)
    }

    @Test fun rankVisiblePostsAfterGroupingAndFiltering() {
        // Tree order need not match vertical order. A parent and child expose the same text.
        val items = listOf(
            Piece(third, 820, "post_message", group = 30),
            Piece("Facebook logo", 0, heading = true),
            Piece("דורית", 100, "author", true, 10),
            Piece(first, 120, "post_message", group = 10),
            Piece(first, 120, group = 10),
            Piece("יובל", 400, "author", true, 20),
            Piece(second, 450, "post_message", group = 20),
            Piece("דורית", 780, "author", true, 30)
        )
        assertEquals(second, spoken("תקריאי לי את הפוסט השני מלמעלה", items))
        assertEquals(second, spoken("הקרא לי את הפוסט שלפני האחרון", items))
        assertEquals(third, spoken("הקרא לי את הפוסט הראשון מלמטה", items))
        assertEquals(third, spoken("הקרא לי את הפוסט השני של דורית", items))
        assertEquals(second, spoken("קראי לי את הפוסט על הופעה", items))
        assertNull(spoken("תקראי לי את הפוסט הרביעי", items))
        assertNull(spoken("הקרא לי את הפוסט של ענת", items))
    }

    @Test fun unnamedHeadingAboveBodyCanBeTheAuthor() {
        val items = listOf(Piece("דורית ישראלי", 60, heading = true, group = 4),
            Piece(first, 180, group = 4))
        assertEquals(first, spoken("הקרא לי את הפוסט של דורית ישראלי", items))
        assertEquals(first, spoken("הקרא לי את הפוסט הראשון", items))
    }

    @Test fun sameProviderNameDoesNotAuthorizeAnotherWindow() {
        val items = listOf(Piece(first, 180, "post_message"))
        assertNull(spoken("הקרא לי את הפוסט בפייסבוק", items, "com.whatsapp"))
        assertNull(spoken("הקרא לי את ההודעה האחרונה בוואטסאפ", items))
        assertNull(spoken("הקרא לי את הפוסט", emptyList()))
    }

    @Test fun positionWorksForAnOrdinaryPageToo() {
        val items = listOf(Piece("בוקר טוב", 20, heading = true), Piece("החדשות מהצפון", 500, heading = true))
        assertEquals("החדשות מהצפון", spoken("הקרא לי את הכותרת השנייה מלמעלה", items, "org.example.reader"))
    }

    @Test fun freshVisibleContentReplacesPreviouslyReadPost() {
        fun page(body: String) = listOf(Piece("Facebook logo", 10), Piece(body, 260, "post_message"))
        val q = "הקרא לי את הפוסט"
        assertEquals(first, spoken(q, page(first)))
        assertEquals(second, spoken(q, page(second)))
        assertNull(spoken(q, listOf(Piece("Facebook logo", 10))))
    }
}
