package inc.`fun`.joyride.skydive

/** Main-thread ownership of a single screenshot, then a single untagged texture. */
internal class CaptureGate {
    enum class Result { READY, WAIT, RETRY, STOP }
    private var sequence=0L
    private var since=0L
    private var texture=false
    var ticket=0L
        private set
    fun begin(now:Long):Long {
        check(ticket==0L)
        since=now
        ticket=++sequence
        return ticket
    }
    fun accepts(id:Long)=ticket==id && id!=0L && !texture
    fun posted(id:Long,now:Long){
        check(accepts(id))
        texture=true
        since=now
    }
    fun finish(id:Long){
        if(ticket==id){ticket=0L;texture=false}
    }
    fun poll(now:Long):Result=when {
        ticket==0L -> Result.READY
        now-since<2500 -> Result.WAIT
        texture -> Result.STOP // an untagged late frame must never become the next window
        else -> {finish(ticket);Result.RETRY}
    }
}
internal class Once(private val callback:(Boolean)->Unit){
    private var complete=false
    fun finish(ok:Boolean){
        if(complete)return
        complete=true
        callback(ok)
    }
}
internal fun localTranscript(type:String?)=type=="conversation.item.input_audio_transcription.completed"

/** Only a recent local detection can request voice quick start. Never persist a ticket. */
internal class WakeTicket{
    private var value:String?=null
    private var issued=0L
    fun issue(now:Long):String{
        issued=now
        return java.util.UUID.randomUUID().toString().also{value=it}
    }
    fun consume(token:String?,now:Long):Boolean{
        if(token==null || token!=value)return false
        value=null
        return now-issued in 0L..5000L
    }
}

internal fun sameReadWindow(before:Long,after:Long)=before==after
