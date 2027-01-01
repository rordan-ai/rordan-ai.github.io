package inc.`fun`.joyride.skydive

internal object VoiceIntent {
    private fun clean(s:String)=s.replace(Regex("[.,!?״׳'׳:־-]+")," ").replace(Regex(" +")," ").trim()
    fun read(s:String)=Regex("^(?:בבקשה )?(?:הקריא|הקראי|הקרא|הקריאי|תקראי|תקריאי|תקריא|תקרא|קרא|קראי)(?: לי)?(?: את)? +(.+)$").matchEntire(clean(s).removePrefix("גוי "))?.groupValues?.get(1)
    fun feedback(s:String):String?{
        val normalized=clean(s).replace(Regex("(?i)waze|ו+י+ז"),"וייז")
        val enter=Regex("^(?:בבקשה )?(?:כנסי?|היכנסי?|הכנסי?|תיכנסי?|תכנסי?|עברי?|תעברי?) (?:אל |לתוך |ל ?)?(.+)$").matchEntire(normalized)
        if(enter!=null)return "אני נכנסת ל"+enter.groupValues[1].take(60)
        val text=s.replace(" וקח אותי"," קח אותי").trim().trimEnd('.','?').replace(Regex("(?i)waze|ו+י+ז"),"וייז")
        val nav=Regex("(?:קח אותי|קחי אותי|נווטי?|תנווטי?|סע|סעי) +(?:אל |ל)?(.+)").find(text)
        val open=Regex("^(?:פתח|פתחי|תפתח|תפתחי|הפעל|הפעילי|open|opening|launching) +(?:את +)?(.+)",RegexOption.IGNORE_CASE).find(text)
        val app=open?.groupValues?.get(1)?.substringBefore(',')?.substringBefore(" קח")?.substringBefore(" נווט")?.trim()?.take(50)
        return listOfNotNull(app?.let{"פותח את $it"},nav?.let{"מנווט ל"+it.groupValues[1].take(120)}).joinToString(". ").ifBlank{null}
    }
    data class Piece(val text:String,val top:Int,val id:String="",val heading:Boolean=false,val group:Int=-1)
    private fun message(q:String)=q.contains("הודע")
    private fun title(q:String)=q.contains("כותר")||q.contains("פוסט")
    private fun last(q:String)=q.contains("אחרונ")||q.contains("מלמטה")||q.contains("חדשה ביותר")
    private fun first(q:String)=q.contains("ראשונ")||q.contains("מלמעלה")
    fun onScreen(request:String,app:String,items:List<Piece>):String?{
        val q=clean(request).lowercase()
        val wa=app=="com.whatsapp"||app=="com.whatsapp.w4b"
        val fb=app=="com.facebook.katana"||app=="com.facebook.lite"
        if((Regex("ו+א?טסא?פ|ו+א?טסאפ|whatsapp|וואטסאפ|ו+צאפ").containsMatchIn(q)&&!wa)||
            ((q.contains("פייסבוק")||q.contains("facebook"))&&!fb))return null
        val sorted=items.sortedBy{it.top}
        val rows=sorted.filter{it.group>=0}.groupBy{it.group}.values.map{r->r.map{it.text}.distinct().joinToString(". ")}
        if(message(q)&&(last(q)||first(q))){
            val body=sorted.filter{it.id in setOf("message_text","message_caption","caption","text_message","message_body")}
            val previews=sorted.filter{it.id in setOf("conversations_row_message","conversation_row_message","last_message","message_preview")}
            val candidates=body.ifEmpty{previews}
            if(candidates.isNotEmpty()){
                val p=if(last(q)&&body.isNotEmpty())candidates.last() else candidates.first()
                return p.text
            }
            if(wa){
                val bubbles=sorted.filter{it.id.contains("message")&&!Regex("date|time|status|count|sender|button|icon|receipt|search").containsMatchIn(it.id)}
                if(bubbles.isNotEmpty())return (if(last(q))bubbles.last() else bubbles.first()).text
                val time=Regex("[0-2]?[0-9]:[0-5][0-9]")
                val groups=sorted.filter{it.group>=0}.groupBy{it.group}.values.filter{r->r.any{time.containsMatchIn(it.text)}}
                val list=sorted.any{it.id.contains("conversations_row")}
                val row=if(last(q)&&!list)groups.lastOrNull() else groups.firstOrNull()
                return row?.map{it.text}?.filterNot{time.matches(it)}?.distinct()?.joinToString(". ")?.ifBlank{null}
            }
        }
        if(title(q)&&(first(q)||last(q))){
            val useful=sorted.filter{p->p.text.length>=3 && !Regex("(?i)^(facebook|פייסבוק|דף הבית|בית|התראות|חברים|תפריט|חיפוש|סטוריז|סיפורים|מה בראש שלך.*|מה דעתך.*|פוסטים|פיד|הצעות עבורך|ממומן|לייק|שתף|שיתוף|תגובה|תגובות|home|feed|stories|reels|notifications|search|like|comment|share|sponsored|what.s on your mind.*)$").matches(p.text)}
            val headings=useful.filter{it.heading||Regex("headline|post_title|article_title|story_title").containsMatchIn(it.id)}
            val pool=headings.ifEmpty{useful.filter{it.text.length>=10 && (it.group>=0||it.id.contains("post")||fb) && it.text.contains(' ')}}
            val p=if(last(q))pool.lastOrNull() else pool.firstOrNull()
            return p?.text?.lineSequence()?.firstOrNull()?.take(220)
        }
        return select(clean(request),sorted.map{it.text},rows)
    }
    fun select(request:String,lines:List<String>,rows:List<String> = emptyList()):String?{
        val q=request.trim().trimEnd('.','?')
        if(q in listOf("המסך","הטקסט במסך","כל המסך"))return lines.joinToString(". ").takeIf{it.isNotBlank()}
        val messages=rows.filter{it.length>=5 && !it.matches(Regex("[0-9: /.-]+"))}
        if(message(q)&&last(q))return messages.lastOrNull()
        if(message(q)&&first(q))return messages.firstOrNull()
        val term=q.substringAfter("הודעה מ",q).substringAfter("כתבה על ").trim()
        if(term.length<2)return null
        val matches=rows.filter{it.contains(term,true)}
        if(matches.size>1)return null
        val source=if(matches.size==1)matches else lines
        val ix=source.indices.singleOrNull{source[it].contains(term,true)}?:return null
        val line=source[ix]
        if(line.trim()==term)return null
        return line
    }
}
