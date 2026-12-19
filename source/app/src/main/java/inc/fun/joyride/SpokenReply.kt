package inc.`fun`.joyride

internal object SpokenReply {
    private val actions=mapOf(
        "פתח" to "פותח","תפתח" to "פותח","פתיחת" to "פותח","פותחת" to "פותח",
        "הפעל" to "מפעיל","הפעלת" to "מפעיל","הפעלה של" to "מפעיל",
        "חפש" to "מחפש","חיפוש" to "מחפש","בדוק" to "בודק","בדיקת" to "בודק",
        "לחץ" to "לוחץ","לחיצה" to "לוחץ","עבור" to "עובר","מעבר" to "עובר",
        "נווט" to "מנווט","ניווט" to "מנווט","חשב" to "מחשב","גלול" to "גולל",
        "הקרא" to "מקריא","הקלד" to "מקליד","חזור" to "חוזר","סגור" to "סוגר",
        "opening" to "פותח","launching" to "מפעיל","searching for" to "מחפש",
        "looking for" to "מחפש","checking" to "בודק","switching to" to "עובר אל",
        "open" to "פותח","clicking" to "לוחץ על","tapping" to "לוחץ על"
    )
    fun forWindow(text:String,app:String?):String{
        val message=text.trim()
        if(message.startsWith("להקראה:"))return message.removePrefix("להקראה:").trim()
        if(app in setOf("org.telegram.messenger","org.telegram.messenger.web","org.thunderdog.challegram"))
            return message
        return render(message)
    }
    fun render(text:String):String{
        val s=text.trim().replace(Regex("\\s+")," ")
        if(s.length>120 || s.contains("?") || s.dropLast(1).any{it in ".!:;״\""} || s.contains(" נכשל") || s.contains(" failed",true))return s
        for((verb,reply) in actions)if(s.startsWith("$verb ",ignoreCase=true))
            return reply+" "+s.substring(verb.length+1)
        return s
    }
}
