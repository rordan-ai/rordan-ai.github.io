package inc.`fun`.joyride.skydive

import inc.`fun`.joyride.skydive.VoiceIntent.Piece

/** Interpret a fresh snapshot. A numbered item is a content block, not a view or a toolbar. */
internal object ScreenReader {
    private val logo=Regex("""(?i)^(?:(?:facebook|פייסבוק|פיסבוק|meta|מטא|instagram|אינסטגרם|whatsapp|וואטסאפ|של|של חברת|של אפליקציית|app|image|תמונה|link|קישור|logo|logotype|לוגו|הלוגו|סמל|הסמל|סמליל|אייקון|icon|כפתור|לחצן|button|home|דף הבית|tab|כרטיסייה)\s*)+$""")
    private val controls=Regex("""(?i)^(?:navigation|menu|back|close|more options|search(?: facebook)?|home|feed|stories|reels|notifications|messages|friends|watch|marketplace|suggested for you|sponsored|public|see more|see less|like|comment|share|send|follow|write a comment.*|what.s on your mind.*|create (?:a )?(?:story|post)|דף הבית|בית|חזרה|סגירה|התראות|הודעות|חברים|הוספת חבר|תפריט|חיפוש(?: בפייסבוק)?|סטוריז|סיפורים|יצירת (?:פוסט|סטורי)|מה בראש שלך.*|מה דעתך.*|פוסטים|פיד|הצעות עבורך|ממומן|ציבורי|עוד אפשרויות|אפשרויות נוספות|אהבתי|לייק|שיתוף|שתף|שליחה|תגובה|הגב|תגובות|מעקב|עקוב|הצג עוד|ראה עוד|הצגת עוד|הצג פחות|כתיבת תגובה.*|כתוב תגובה.*|תמונת (?:ה)?פרופיל(?: של .*)?|profile picture.*|(?:לפני )?\d+\s*(?:שעות|דקות|ימים|שנ|דק|שע|h|m|d|min|hours? ago|likes|comments|shares|תגובות|שיתופים|לייקים)|\d{1,2}:\d{2})$""")
    private val chromeId=Regex("""(?:^|_)(?:logo|toolbar|navbar|navigation|tabbar|avatar|search|overflow|icon|reaction|like_button|share_button|comment_button|composer|timestamp|profile_picture|story_tray|menu_button)(?:_|$)""")
    private val authorId=Regex("author|sender|user_name|username|profile_name|actor_name|page_name|publisher")
    private val titleId=Regex("headline|(?:^|_)title(?:$|_)|heading|headline_text")
    private val bodyId=Regex("""(?:post|story|article|feed|status|content|message|description)_(?:text|message|body|content|description|caption)|(?:^|_)(?:body|paragraph|post|caption)$""")
    private val byLine=Regex("""^(?:פורסם על ידי|פוסט (?:של|מאת)|post by) (.+)$""",RegexOption.IGNORE_CASE)
    private val postWord=Regex("""(?:^| )ה?(?:פוסט|כתבה|מאמר|פרסום|פירסום|פסקה|כותרת|כותר|שורה|טקסט|קטע|תוכן)(?= |$)""")
    private val screenWords=Regex("""(?:^| )(?:ש?על ה?מסך|ש?במסך|שמופיע(?:ה)?(?: כאן)?(?! בו | בה )|שכתוב(?:ה)?(?! בו | בה )|שנמצא(?:ת)?|כאן|בפיד|בדף|בעמוד|שמולי|שמעליי|הזה|הזאת|הזאת כאן)(?= |$)""")
    private val facebookWord=Regex("""(?:^| )(?:(?:של |ב |מ )?[במ]?ה?(?:פייסבוק|פיסבוק|facebook))(?= |$)""")
    private val space=Regex("""\s+""")
    private val headingWord=Regex("""(?:^| )ה?כותר(?:ת)?(?= |$)""")
    private val punctuation=Regex("""[^\p{L}\p{N}]+""")
    private fun key(s:String)=VoiceIntent.clean(s).lowercase().replace(punctuation," ").trim()
    private fun noise(s:String,feed:Boolean):Boolean {
        if(s.length>180)return false
        val label=key(s)
        if(label.isEmpty())return true
        if(label.length>140)return false
        if(logo.matches(label) || label=="facebook" || label=="פייסבוק")return true
        if(controls.matches(label) || controls.matches(s.trim()))return true
        return feed && (Regex("""^(?:like|comment|share|אהבתי|תגובה|שיתוף|שתף)(?: (?:like|comment|share|אהבתי|תגובה|שיתוף|שתף))+$""").matches(label)
            || Regex("""^(?:\d+ )?(?:תגובות|לייקים|שיתופים|likes|comments|shares)(?: \d+ (?:תגובות|לייקים|שיתופים|likes|comments|shares))*$""").matches(label))
    }
    private val logoPrefix=Regex("""(?i)^[\p{Cf}\s]*(?:(?:facebook|פייסבוק|פיסבוק) +(?:לוגו|סמל|logo)|(?:logo|לוגו|סמל) +(?:של )?(?:facebook|פייסבוק|פיסבוק))[\p{Cf}\s]*[,.:·|–-]+\s*""")
    fun hasBody(children:List<Piece>,feed:Boolean):Boolean =
        children.any{p->!authorId.containsMatchIn(p.id) && !chromeId.containsMatchIn(p.id) &&
            !noise(p.text,feed) && (bodyId.containsMatchIn(p.id) ||
                (!p.heading && !titleId.containsMatchIn(p.id) && p.text.length>=8))}
    fun content(items:List<Piece>,feed:Boolean):List<Piece> {
        val seen=hashSetOf<Pair<Int,String>>()
        return items.mapNotNull { node ->
            if(chromeId.containsMatchIn(node.id))return@mapNotNull null
            val text=node.text.lineSequence().map{logoPrefix.replace(it.trim(),"")}.filterNot{noise(it,feed)}.joinToString("\n")
            if(text.isBlank() || !seen.add(node.top to text))null else node.copy(text=text)
        }
    }
    fun handles(q:String,feed:Boolean)=postWord.containsMatchIn(q) || q.contains("מתחת ל") || q.contains("מעל ל") ||
        (feed && (q.isBlank() || q in listOf("שוב","עוד פעם","מה שכתוב","מה שיש במסך","את זה","זה","פייסבוק")))

    private data class Block(val parts:List<Piece>){
        val top=parts.first().top
        private val named=parts.filter{authorId.containsMatchIn(it.id)}
        private val body=parts.filter{it !in named && bodyId.containsMatchIn(it.id) && !titleId.containsMatchIn(it.id)}
        private val titles=parts.filter{it !in named && titleId.containsMatchIn(it.id)}
        private val headings=parts.filter{it.heading && it !in named && it !in body && it !in titles}
        private val prose=parts.filter{!it.heading && it !in named && it !in titles && it !in body &&
            (it.text.length>=8 && it.text.any(Char::isWhitespace) || it.text.length>=20)}
        fun by(author:String):Boolean {
            val labels=named.ifEmpty{headings}
            return labels.any{key(it.text)==key(author)} || parts.any{
                byLine.matchEntire(it.text.lineSequence().first())?.groupValues?.get(1)?.let(::key)==key(author)
            }
        }
        fun render(title:Boolean,author:String?,feed:Boolean):String? {
            val candidates=body.ifEmpty{prose}
            val labels=headings.filterNot{author!=null && key(it.text)==key(author)}
            // On Facebook the author's name is often a heading just above the actual post.
            val fallback=if(feed && candidates.isNotEmpty() && named.isEmpty())emptyList() else labels
            val output=if(title)titles.ifEmpty{fallback}.ifEmpty{candidates}
                else candidates.ifEmpty{titles}.ifEmpty{labels}
            if(output.isEmpty())return null
            if(title)return output.first().text.lineSequence().first().take(220)
            return output.map{it.text}.distinct().joinToString("\n")
        }
    }

    private fun blocks(nodes:List<Piece>):List<Block> {
        val groups=linkedMapOf<Int,MutableList<Piece>>()
        var standalone=-1
        for(node in nodes){
            val previous=groups[standalone]
            val author=authorId.containsMatchIn(node.id)
            val title=titleId.containsMatchIn(node.id) || node.heading
            // If no list row is exposed, join an immediately preceding author/title to its text.
            val attach=previous!=null && previous.all{authorId.containsMatchIn(it.id) ||
                (!title && (it.heading || titleId.containsMatchIn(it.id)))} && !author
            val id=when {
                node.group>=0 -> {standalone--;node.group}
                attach -> standalone
                else -> --standalone
            }
            groups.getOrPut(id){mutableListOf()}.add(node)
        }
        return groups.values.flatMap{row->
            // Some providers use the same wrapper for a whole feed. Split on distinct entries.
            val blocks=mutableListOf<MutableList<Piece>>()
            var haveBody=false
            var haveTitle=false
            for(p in row){
                val author=authorId.containsMatchIn(p.id)
                val body=bodyId.containsMatchIn(p.id) && !p.id.contains("paragraph")
                val title=titleId.containsMatchIn(p.id)
                if(blocks.isEmpty() || author || (haveBody && (title || body || p.heading)) || (haveTitle && title)){
                    blocks.add(mutableListOf())
                    haveBody=false
                    haveTitle=false
                }
                blocks.last().add(p)
                haveBody=haveBody || body
                haveTitle=haveTitle || title
            }
            blocks.map{Block(it)}
        }.sortedBy{it.top}
    }

    fun resolve(query:String,items:List<Piece>,feed:Boolean):String? {
        val plain=facebookWord.replace(screenWords.replace(query," ")," ").replace(space," ").trim()
            .replace(Regex(""" של ה?(פוסט|כתבה|מאמר)(?= |$)""")," $1")
        val relative=Regex("""(?:^| )(?:ש)?(מתחת ל|מעל ל|מעל )(.+)$""").find(plain)
        val anchor=relative?.groupValues?.get(2)?.trim()
        val q=if(relative!=null)plain.take(relative.range.first).trim() else plain
        val qualifier=Regex(""" (?:על|בנושא|שמכיל(?:ה)?(?: את)?|שמופיע(?:ה)? בו|שכתוב בו|שכתוב בה|שמתחיל(?:ה)? ב|עם המילים|עם המילה) +(.+)$""").find(q)
        val target=if(qualifier==null)q else q.take(qualifier.range.first)
        val topic=qualifier?.groupValues?.get(1)?.trim()?.ifBlank{null}
        val rank=ReadPosition.parse(target)
        val author=Regex("""(?:^| )(?:של|מאת) (.+)$""").find(target)?.groupValues?.get(1)?.let{
            it.substringBefore(" מלמעלה").substringBefore(" מלמטה").substringBefore(" מהסוף").substringBefore(" מספר ").trim()
        }
        val title=headingWord.containsMatchIn(target)
        val line=target.contains("שורה")
        val paragraph=target.contains("פסקה")
        val source=if(anchor==null)items else {
            val term=key(anchor.removePrefix("כותרת ").removePrefix("הכותרת "))
            if(term.isBlank())return null
            val at=(items.singleOrNull{key(it.text)==term} ?: items.singleOrNull{key(it.text).contains(term)})?.top?:return null
            if(relative.groupValues[1].startsWith("מעל")) items.filter{it.top<at} else items.filter{it.top>at}
        }
        val choices=if(line || paragraph || (relative!=null && target.contains("טקסט"))){
            source.filterNot{authorId.containsMatchIn(it.id)}.flatMap{it.text.lines()}
                .filter{topic==null || key(it).contains(key(topic))}
        }else{
            val groups=blocks(source)
            val headlineExists=title && source.any{titleId.containsMatchIn(it.id) || (it.heading && !authorId.containsMatchIn(it.id))}
            groups.filter{b->(!headlineExists || b.parts.any{it.heading || titleId.containsMatchIn(it.id)}) &&(author==null || b.by(author)) &&
                (topic==null || b.parts.any{key(it.text).contains(key(topic))})}
                .mapNotNull{it.render(title,author,feed)}
        }
        if(rank!=null)return rank.pick(choices)
        if(relative!=null && relative.groupValues[1].startsWith("מעל"))return choices.lastOrNull()
        return choices.firstOrNull()
    }
}
