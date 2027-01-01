package inc.`fun`.joyride.skydive

/** Session-local request only. Never retain a post, a sender's message, or an accessibility node. */
internal class ReadingContext {
    private var last=""
    private var window=-1L
    private var time=-1L

    fun remember(query:String,epoch:Long,now:Long) {
        last=query.take(250)
        window=epoch
        time=now
    }
    fun reset(){last="";window=-1L;time=-1L}
    private val repeat=setOf("עוד פעם","שוב","שוב בבקשה","פעם נוספת","מחדש","זה שוב","אותו שוב","אותה שוב")
    private val adjacent=Regex("""(?:את )?(?:ה?(פוסט|כותרת|כתבה|פסקה|שורה|הודעה) )?ה?(בא|באה|קודם|קודמת)""")
    private val correction=Regex("""(?:לא )?(?:את )?(?:זו |זה )?(ה?(?:ראשון|ראשונה|שני|שנייה|שניה|שלישי|שלישית|רביעי|רביעית|אחרון|אחרונה)(?: מלמעלה| מלמטה| מהסוף)?)""")
    private val subject=Regex("""(?:^| )ה?(פוסט|כותרת|כתבה|פסקה|שורה|הודעה)(?= |$)""")
    fun resolve(text:String,epoch:Long,now:Long,facebook:Boolean):String? {
        val explicit=VoiceIntent.read(text)
        val q=explicit?:VoiceIntent.clean(text).removeSuffix(" בבקשה")
        val prior=last.takeIf{it.isNotBlank() && epoch==window && now-time in 0..90000}
        val kind=prior?.let{subject.find(it)?.groupValues?.get(1)}
        if(q in repeat || (explicit!=null && q.isBlank())){
            return prior ?: if(explicit==null)null else if(facebook)"הפוסט" else ""
        }
        if(kind!=null && kind!="הודעה") {
            val clause=Regex(""" (?:של|מאת|על|בנושא|שמכיל(?:ה)?|מתחת ל|מעל )""").find(prior)
            val original=if(clause==null)prior else prior.substring(0,clause.range.first)
            val filter=if(clause==null)"" else prior.substring(clause.range.first)
            val relative=correction.matchEntire(q)
            if(relative!=null)return "ה$kind "+relative.groupValues[1]+filter
            val step=adjacent.matchEntire(q)
            if(step!=null && (step.groupValues[1].isBlank() || step.groupValues[1]==kind)){
                val rank=ReadPosition.parse(original)?:ReadPosition(0,false)
                val forward=step.groupValues[2].startsWith("בא")
                val delta=if(forward==rank.fromEnd)-1 else 1
                val index=rank.index+delta
                if(index<0)return "ה$kind מספר 0"
                val suffix=if(rank.fromEnd)" מהסוף" else " מלמעלה"
                return ReadPosition.withoutPosition(original)+" מספר "+(index+1)+suffix+filter
            }
        }
        if(explicit!=null && q=="הפוסט הבא")return "הפוסט השני"
        if(explicit!=null && q=="הכתבה הבאה")return "הכתבה השנייה"
        return explicit
    }
}
