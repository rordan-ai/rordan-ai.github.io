package inc.`fun`.joyride.skydive

/** A visual rank, applied AFTER app/sender filtering. Chat previews are newest first. */
internal data class ReadPosition(val index:Int, val fromEnd:Boolean, val explicitEdge:Boolean=false) {
    fun <T> pick(rows:List<T>, previews:Boolean=false):T? {
        val reverse=fromEnd && (!previews || explicitEdge)
        return rows.getOrNull(if(reverse)rows.lastIndex-index else index)
    }
    companion object {
        private val ordinal=Regex("""(?:^| )ה?(ראשו[נן]ה?|שניי?ה?|שלישי?ת?|רביעי?ת?|חמישי?ת?|שישי?ת?|שביעי?ת?|שמיני?ת?|תשיעי?ת?|עשירי?ת?|[0-9]+)(?= |$)""")
        private val before=Regex("""(?:^| )ה?(?:אחת |אחד |זו |זאת )?ש?לפני (?:ה?הודעה |ה?כותרת |ה?פוסט )?ה?אחרו[נן]ה?(?= |$)""")
        private val previous=Regex("""(?:^| )ה?(?:קודמת?|קודם|לפני כן|אחת אחורה)(?= |$)""")
        private val latest=Regex("""(?:^| )ה?(?:אחרו[נן]ה?|חדש[ה]? ביותר)(?= |$)""")
        private val edge=Regex("""(?:^| )(?:מ(?:למטה|למעלה|הסוף|ההתחלה)|מתחתית המסך|מסוף השיחה|מהתחתית)(?= |$)""")
        private fun String.rank()= when{
            startsWith("ראש")->1
            startsWith("שנ")->2
            startsWith("שליש")->3
            startsWith("רביע")->4
            startsWith("חמיש")->5
            startsWith("שיש")->6
            startsWith("שביע")->7
            startsWith("שמינ")->8
            startsWith("תשיע")->9
            startsWith("עשיר")->10
            else->toIntOrNull()?.takeIf{it in 1..999}?:0
        }
        private val named=Regex("""(?:^| )(?:של|מאת|מ) +([^ ]+)|(?:^| )מ(?!למטה|למעלה|הסוף|ההתחלה|תחתית|סוף|התחתית|ספר)([^ ]+)""")
        fun protectSender(q:String):String=named.replace(q){m->
            val word=m.value.trim()
            if(word.endsWith("פוסט") || word.endsWith("הפוסט"))m.value else " @"
        }
        fun parse(query:String):ReadPosition?{
            val q=protectSender(query)
            val bottom=listOf("מלמטה","מהסוף","מסוף השיחה","מהתחתית","מתחתית המסך").any{it in q}
            val top="מלמעלה" in q || "מההתחלה" in q
            if(top && bottom)return ReadPosition(-1,false)
            if(before.containsMatchIn(q) || previous.containsMatchIn(q)){
                val offset=Regex("(?:^| )([0-9]+|שתי|שתיים|שניים|שני|שלוש|ארבע|חמש)(?: הודעות| פוסטים)? ש?לפני").find(q)?.groupValues?.get(1)
                val n=when(offset){
                    null->1
                    "שתי","שתיים","שניים","שני"->2
                    "שלוש"->3
                    "ארבע"->4
                    "חמש"->5
                    else->offset.toIntOrNull()?.takeIf{it in 1..999}?:-1
                }
                return ReadPosition(n,true)
            }
            if("לפני" in q)return ReadPosition(-1,false)
            val n=ordinal.find(q)?.groupValues?.get(1)?.rank()
            if(n==0)return ReadPosition(-1,false)
            if(bottom||top)return ReadPosition((n?:1)-1,bottom,true)
            if(latest.containsMatchIn(q))return ReadPosition(0,true)
            return n?.let{ReadPosition(it-1,false)}
        }
        fun withoutPosition(q:String):String{
            var text=edge.replace(q," ").replace(Regex("מספר +(?=[0-9])")," ")
            for(pattern in listOf(before,previous,latest,ordinal))text=pattern.replace(text," ")
            return text.replace(Regex(" +")," ").trim()
        }
    }
}

/** Keep status text for silent mode. Read requests never produce editable text. */
internal object ReadOutput {
    fun caption(voiced:Boolean, reading:Boolean)=!voiced && !reading
    fun skipInk(voiced:Boolean,reading:Boolean,text:String,clear:Boolean)=
        !clear && text.isNotBlank() && !caption(voiced,reading)
    fun rejectEdit(method:String,reading:Boolean,pending:Boolean)=
        (reading && method in setOf("click","drag","type_text","press_key")) ||
            (pending && method in setOf("type_text","press_key"))
}
