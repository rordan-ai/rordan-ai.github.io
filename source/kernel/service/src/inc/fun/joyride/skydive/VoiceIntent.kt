package inc.`fun`.joyride.skydive

internal object VoiceIntent {
    private fun clean(s:String)=s.replace(Regex("[.,!?״׳'׳:־-]+")," ").replace(Regex(" +")," ").trim()
    fun read(s:String)=Regex("^(?:(?:בבקשה|את יכולה|אפשר|תוכלי|תוכל|אתה יכול) )?(?:להקריא|לקרוא|הקריא|הקראי|הקרא|הקריאי|תקראי|תקריאי|תקריא|תקרא|קרא|קראי)(?: לי)?(?: בבקשה)?(?: את)?(?: +(.+))?$").matchEntire(clean(s).removePrefix("ג וי ").removePrefix("גוי ").removePrefix("אני רוצה ש"))?.groupValues?.get(1)?.removeSuffix(" בבקשה")
    fun actionLabel(s:String):String? {
        val t=clean(s).lowercase().removePrefix("אני ")
        if(t.isBlank())return null
        val verb=t.substringBefore(' ')
        val rest=t.substringAfter(' ',"").removePrefix("את ")
        val apps=mapOf("waze" to "וייז","whatsapp" to "וואטסאפ","facebook" to "פייסבוק","chrome" to "כרום","youtube" to "יוטיוב","google maps" to "גוגל מפות","telegram" to "טלגרם","gmail" to "ג׳ימייל","instagram" to "אינסטגרם","וייז" to "וייז","ווייז" to "וייז","וואטסאפ" to "וואטסאפ","פייסבוק" to "פייסבוק")
        return when(verb){
            "open","opening","launching","פותח","פותחת","פתיחת","נכנסת"->apps[rest.removePrefix("ל")]?.let{"אני נכנסת ל"+it}?:"אני פותחת את האפליקציה"
            "searching","finding","מחפשת","מחפש","חיפוש"->"אני מחפשת"
            "navigating","מנווט","מנווטת","ניווט"->"אני מתחילה ניווט"
            "typing","writing","מקליד","מקלידה","כותבת"->"אני מקלידה"
            "scrolling","גולל","גוללת"->"אני גוללת"
            "reading","קוראת","מקריאה"->"אני בודקת את הטקסט במסך"
            else->null
        }
    }
    fun feedback(s:String):String?{
        val normalized=clean(s).removePrefix("ג וי ").removePrefix("בבקשה ").replace(Regex("(?i)waze|ו+י+ז"),"וייז")
        val enter=Regex("^(?:בבקשה )?(?:כנסי?|היכנסי?|הכנסי?|תיכנסי?|תכנסי?|עברי?|תעברי?) (?:אל |לתוך |ל ?)?(.+)$").matchEntire(normalized)
        if(enter!=null)return "אני נכנסת ל"+enter.groupValues[1].take(60)
        when(normalized.substringBefore(' ')){
            "חפש","חפשי","תחפש","תחפשי","מצא","מצאי","תמצאי"->return "אני מחפשת"
            "לחץ","לחצי","תלחצי","הקישי"->return "אני לוחצת"
            "כתוב","כתבי","תכתבי","הקלידי"->return "אני מקלידה"
            "שלח","שלחי","תשלחי"->return "אני מכינה את ההודעה"
            "גלול","גללי","תגללי"->return "אני גוללת"
            "חזור","חזרי","תחזרי"->return "אני חוזרת"
            "התקשר","התקשרי","תתקשרי"->return "אני פותחת את החייגן"
        }
        val text=normalized.replace(" וקח אותי"," קח אותי").trim().trimEnd('.','?').replace(Regex("(?i)waze|ו+י+ז"),"וייז")
        val nav=Regex("(?:קח אותי|קחי אותי|נווטי?|תנווטי?|סע|סעי) +(?:אל |ל)?(.+)").find(text)
        val open=Regex("^(?:פתח|פתחי|תפתח|תפתחי|הפעל|הפעילי|תפעילי|תפעיל|open|opening|launching) +(?:לי +)?(?:את +)?(.+)",RegexOption.IGNORE_CASE).find(text)
        val app=open?.groupValues?.get(1)?.substringBefore(',')?.substringBefore(" קח")?.substringBefore(" נווט")?.trim()?.take(50)
        val female=text.substringBefore(" ").endsWith("י")
        return listOfNotNull(app?.let{if(female)"אני פותחת את $it" else "פותח את $it"},nav?.let{"מנווט ל"+it.groupValues[1].take(120)}).joinToString(". ").ifBlank{null}
    }
    data class Piece(val text:String,val top:Int,val id:String="",val heading:Boolean=false,val group:Int=-1)
    private fun message(q:String)=q.contains("הודע")
    private fun title(q:String)=q.contains("כותר")||q.contains("פוסט")
    private val bodies=setOf("message_text","message_caption","caption","text_message","message_body","message_content","message_text_view")
    private val previews=setOf("conversations_row_message","conversation_row_message","last_message","message_preview")
    private val names=setOf("conversations_row_contact_name","contact_name","sender_name","group_sender_name","conversation_contact_name","message_sender_name")
    private val timestamp=Regex("""[0-2]?[0-9]:[0-5][0-9]""")
    private val ignored=Regex("date|time|status|count|sender|button|icon|receipt|search|quoted|reply|reaction|delivery|forward|avatar|contact_name|badge|divider")
    private fun separate(nodes:List<Piece>):List<String>{
        // Same text at different positions can be two real messages.
        val unique=nodes.distinctBy{Triple(it.group,it.top,it.text)}
        val result=mutableListOf<String>()
        val consumed=mutableSetOf<Int>()
        for(node in unique){
            if(node.group>=0 && !consumed.add(node.group))continue
            val group=if(node.group<0)listOf(node) else unique.filter{it.group==node.group}
            val caption=group.filter{it.id=="message_caption" || it.id=="caption"}
            val normal=group-caption.toSet()
            if(normal.size==1 && caption.size==1)result+=group.map{it.text}.distinct().joinToString(". ")
            else result+=group.map{it.text}
        }
        return result
    }
    private fun messages(q:String,wa:Boolean,sorted:List<Piece>,rank:ReadPosition?):String?{
        val raw=q.replace(Regex("(?:של +|[במ] *)?ה?וואטסאפ|(?:על ה|[במ]ה?)מסך|מלמעלה|מלמטה|מהסוף|מההתחלה|מתחתית המסך|מסוף השיחה|מהתחתית|ה?מוצגת|שמופיעה")," ").trim().replace(Regex("מספר +(?=[0-9])")," ")
        val named=Regex("(?:^| )(?:מאת |מ |של |מ)([^ ]+)").find(raw)
        val plain=if(named==null)ReadPosition.withoutPosition(raw) else {
            val prefix=raw.substring(0,named.range.last+1)
            val suffix=ReadPosition.withoutPosition(raw.substring(named.range.last+1).trim())
            (prefix+" "+suffix).trim()
        }
        val sender=Regex("(?:^| )(?:מאת |מ |של |מ)(.+)$").find(plain)?.groupValues?.get(1)?.trim()
        val rows=sorted.filter{it.group>=0}.groupBy{it.group}.values
        val list=sorted.any{it.id in previews || it.id.startsWith("conversations_row")}
        if(!sender.isNullOrBlank()){
            val hits=rows.filter{r->
                val tagged=r.filter{it.id in names}
                val candidates=if(tagged.isEmpty())r.filter{it.id.isEmpty()} else tagged
                candidates.any{it.text.trim().equals(sender,true)}
            }
            val row=if(rank!=null)rank.pick(hits,list) else hits.singleOrNull()
            if(row==null || row.count{it.id in names}>1)return null
            val content=separate(row.filter{it.id in bodies || it.id in previews})
            if(content.isNotEmpty())return content.singleOrNull()
            return row.singleOrNull{it.id.isEmpty() && !it.text.equals(sender,true) && !it.text.matches(Regex("[0-9: /.-]+"))}?.text
        }
        if(rank==null)return null
        val content=sorted.filter{it.id in bodies}
        val candidates=content.ifEmpty{sorted.filter{it.id in previews}}
        if(candidates.isNotEmpty())return rank.pick(separate(candidates),content.isEmpty())
        if(!wa)return null
        val bubbles=sorted.filter{it.id.contains("message") && !ignored.containsMatchIn(it.id) && !timestamp.matches(it.text)}
        if(bubbles.isNotEmpty())return rank.pick(separate(bubbles),list)
        val timed=rows.filter{row->row.any{timestamp.containsMatchIn(it.text)}}
        val row=rank.pick(timed,list)?:return null
        return row.filterNot{timestamp.matches(it.text) || ignored.containsMatchIn(it.id)}.map{it.text}.distinct().joinToString(". ").ifBlank{null}
    }
    fun onScreen(request:String,app:String,items:List<Piece>):String?{
        val q=clean(request).lowercase().replace(Regex("ו+א?טסא?פ|ו+צאפ|ו+א?טס אפ|whatsapp"),"וואטסאפ")
        val wa=app=="com.whatsapp"||app=="com.whatsapp.w4b"
        val fb=app=="com.facebook.katana"||app=="com.facebook.lite"
        if((Regex("ו+א?טסא?פ|ו+א?טסאפ|whatsapp|וואטסאפ|ו+צאפ").containsMatchIn(q)&&!wa)||
            ((q.contains("פייסבוק")||q.contains("facebook"))&&!fb))return null
        val sorted=items.sortedBy{it.top}
        val rows=sorted.filter{it.group>=0}.groupBy{it.group}.values.map{r->r.map{it.text}.distinct().joinToString(". ")}
        val rank=ReadPosition.parse(q)
        if(message(q) || (wa && rank!=null && Regex("^(?:זו |זאת |אחת |ה)?ש?לפני ").containsMatchIn(q)))return messages(q,wa,sorted,rank)
        if(title(q)){
            val plain=q.replace("על המסך","").replace(Regex("(?:של +|[במ] *)?ה?(?:פייסבוק|facebook)")," ").trim()
            val authorName=Regex(" (?:של|מאת) +(.+)$").find(plain.replace(Regex(" של ה?פוסט")," פוסט"))?.groupValues?.get(1)?.trim()
                ?.takeUnless{it.startsWith("פוסט") || it.startsWith("הפוסט")}
            val topic=plain.substringAfter(" על ","").trim()
            val eligible=if(authorName==null)sorted else {
                val groups=sorted.filter{it.group>=0 && it.text.equals(authorName,true) && (it.heading || Regex("author|user_name|profile").containsMatchIn(it.id))}.map{it.group}.toSet()
                sorted.filter{it.group in groups && !it.text.equals(authorName,true)}
            }
            val useful=eligible.filter{p->!Regex("author|sender|user_name|profile").containsMatchIn(p.id) && (topic.isEmpty()||p.text.contains(topic,true)) && p.text.length>=3 && !Regex("(?i)^(facebook|פייסבוק|דף הבית|בית|התראות|חברים|תפריט|חיפוש|סטוריז|סיפורים|מה בראש שלך.*|מה דעתך.*|פוסטים|פיד|הצעות עבורך|ממומן|לייק|שתף|שיתוף|תגובה|תגובות|home|feed|stories|reels|notifications|search|like|comment|share|sponsored|what.s on your mind.*)$").matches(p.text)}
            val headings=useful.filter{Regex("headline|post_title|article_title|story_title").containsMatchIn(it.id)}
                .ifEmpty{useful.filter{it.heading && !Regex("author|sender|user_name|profile").containsMatchIn(it.id)}}
            val pool=headings.ifEmpty{useful.filter{it.text.length>=10 && (it.group>=0||it.id.contains("post")||fb) && it.text.contains(' ')}}
            val p=if(rank==null)pool.firstOrNull() else rank.pick(pool)
            return p?.text?.lineSequence()?.firstOrNull()?.take(220)
        }
        return select(clean(request),sorted.map{it.text},rows)
    }
    fun select(request:String,lines:List<String>,rows:List<String> = emptyList()):String?{
        val q=request.trim().trimEnd('.','?')
        if(q in listOf("המסך","הטקסט במסך","כל המסך"))return lines.joinToString(". ").takeIf{it.isNotBlank()}
        val messages=rows.filter{it.length>=5 && !it.matches(Regex("[0-9: /.-]+"))}
        if(message(q)){
            val rank=ReadPosition.parse(q)
            if(rank!=null){
                val sender=ReadPosition.withoutPosition(q).substringAfter("הודעה מ","").trim()
                return rank.pick(if(sender.isEmpty())messages else messages.filter{it.startsWith(sender+".",true)})
            }
        }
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
