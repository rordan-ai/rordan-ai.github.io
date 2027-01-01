package inc.`fun`.joyride.skydive

internal object VoiceIntent {
    private fun clean(s:String)=s.replace(Regex("[.,!?״׳'׳:־-]+")," ").replace(Regex(" +")," ").trim()
    fun read(s:String)=Regex("^(?:(?:בבקשה|את יכולה|אפשר|תוכלי) )?(?:להקריא|לקרוא|הקריא|הקראי|הקרא|הקריאי|תקראי|תקריאי|תקריא|תקרא|קרא|קראי)(?: לי)?(?: את)? +(.+)$").matchEntire(clean(s).removePrefix("ג וי ").removePrefix("גוי ").removePrefix("אני רוצה ש"))?.groupValues?.get(1)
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
    private fun last(q:String)=q.contains("אחרונ")||q.contains("מלמטה")||q.contains("חדשה ביותר")
    private fun first(q:String)=q.contains("ראשונ")||q.contains("מלמעלה")
    fun onScreen(request:String,app:String,items:List<Piece>):String?{
        val q=clean(request).lowercase().replace(Regex("ו+א?טסא?פ|ו+צאפ|ו+א?טס אפ|whatsapp"),"וואטסאפ")
        val wa=app=="com.whatsapp"||app=="com.whatsapp.w4b"
        val fb=app=="com.facebook.katana"||app=="com.facebook.lite"
        if((Regex("ו+א?טסא?פ|ו+א?טסאפ|whatsapp|וואטסאפ|ו+צאפ").containsMatchIn(q)&&!wa)||
            ((q.contains("פייסבוק")||q.contains("facebook"))&&!fb))return null
        val sorted=items.sortedBy{it.top}
        val rows=sorted.filter{it.group>=0}.groupBy{it.group}.values.map{r->r.map{it.text}.distinct().joinToString(". ")}
        if(message(q)){
            val plain=q.replace(Regex("(?:של +|[במ] *)?ה?וואטסאפ|(?:על ה|[במ]ה?)מסך|מלמעלה|מלמטה|ה?מוצגת|שמופיעה")," ").trim()
            val sender=Regex("(?:^| )(?:מאת |מ |של |מ)(.+)$").find(plain)?.groupValues?.get(1)
                ?.replace(Regex(" (?:ה)?(?:אחרונה|ראשונה)$"),"")?.trim()
            if(!sender.isNullOrBlank()){
                val senders=sorted.filter{it.id in setOf("conversations_row_contact_name","contact_name","sender_name","group_sender_name","conversation_contact_name") && it.text.trim().equals(sender,true)}
                val hits=sorted.filter{p->p.group>=0}.groupBy{it.group}.values.filter{group->
                    group.any{it in senders || (it.text.trim().equals(sender,true) && !it.id.contains("message"))}
                }
                val hit=when{
                    hits.size==1->hits.first()
                    hits.isEmpty()->null
                    last(q)&&hits.any{row->row.any{it.id.startsWith("conversations_row")}}->hits.first()
                    last(q)->hits.last()
                    first(q)->hits.first()
                    else->null
                }?:return null
                return hit.singleOrNull{it.id in setOf("message_text","conversations_row_message","message_preview","message_caption","last_message")}?.text
                    ?:hit.singleOrNull{!it.text.equals(sender,true)&& !it.text.matches(Regex("[0-9: /.-]+"))}?.text
            }
        }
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
            val p=when{
                last(q)->pool.lastOrNull()
                q.contains("שני")->pool.getOrNull(1)
                q.contains("שלישי")->pool.getOrNull(2)
                else->pool.firstOrNull()
            }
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
