package inc.`fun`.joyride.skydive

internal object VoiceIntent {
    fun read(s:String)=Regex("^(?:בבקשה )?(?:הקרא|הקריאי|תקראי|תקריאי|תקריא|תקרא|קרא|קראי)(?: לי)?(?: את)? +(.+)$").matchEntire(s.trim().trimEnd('.','?'))?.groupValues?.get(1)
    fun feedback(s:String):String?{
        val text=s.replace(" וקח אותי"," קח אותי").trim().trimEnd('.','?').replace("Waze","וייז",true)
        val nav=Regex("(?:קח אותי|קחי אותי|נווטי?|תנווטי?|סע|סעי) +(?:אל |ל)?(.+)").find(text)
        val open=Regex("^(?:פתח|פתחי|תפתח|תפתחי|הפעל|הפעילי|open|opening|launching) +(?:את +)?(.+)",RegexOption.IGNORE_CASE).find(text)
        val app=open?.groupValues?.get(1)?.substringBefore(',')?.substringBefore(" קח")?.substringBefore(" נווט")?.trim()?.take(50)
        return listOfNotNull(app?.let{"פותח את $it"},nav?.let{"מנווט ל"+it.groupValues[1].take(120)}).joinToString(". ").ifBlank{null}
    }
    fun select(request:String,lines:List<String>,rows:List<String> = emptyList()):String?{
        val q=request.trim().trimEnd('.','?')
        if(q in listOf("המסך","הטקסט במסך","כל המסך"))return lines.joinToString(". ").takeIf{it.isNotBlank()}
        val messages=rows.filter{it.length>=5 && !it.matches(Regex("[0-9: /.-]+"))}
        if(q.contains("הודעה")&&q.contains("ראשונ"))return messages.firstOrNull()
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
