package inc.`fun`.joyride.skydive

import android.media.*
import android.os.*
import java.nio.*
import java.util.concurrent.Executors
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

internal class AzureSpeech(private val region:String,private val key:String,private val report:(String)->Unit){
    private val main=Handler(Looper.getMainLooper())
    private val recognition=Executors.newSingleThreadExecutor()
    private class Status(val code:Int):Exception()
    private fun error(operation:String,t:Throwable?)=when((t as? Status)?.code){
        401,403->"Azure · $operation · בדקו מפתח ואזור"
        429->"Azure · $operation · מגבלת בקשות או מכסה"
        else->"Azure · $operation לא זמין · בדקו חיבור ואזור"
    }
    private val io=Executors.newSingleThreadExecutor()
    @Volatile private var closed=false
    @Volatile private var serial=0
    @Volatile private var playing:AudioTrack?=null
    private val connections=java.util.concurrent.ConcurrentHashMap.newKeySet<HttpsURLConnection>()
    @Volatile var busy=false
        private set
    private fun post(speech:Boolean,bytes:ByteArray):ByteArray{
        require(region.matches(Regex("[a-z0-9]{3,32}")))
        val url=if(speech)"https://$region.tts.speech.microsoft.com/cognitiveservices/v1"
            else "https://$region.stt.speech.microsoft.com/speech/recognition/conversation/cognitiveservices/v1?language=he-IL&format=simple"
        val c=URL(url).openConnection() as HttpsURLConnection
        connections.add(c)
        try{
            check(!closed)
            c.instanceFollowRedirects=false
            c.connectTimeout=6000;c.readTimeout=14000;c.doOutput=true;c.requestMethod="POST"
            c.setRequestProperty("Ocp-Apim-Subscription-Key",key)
            c.setRequestProperty("Content-Type",if(speech)"application/ssml+xml" else "audio/wav; codecs=audio/pcm; samplerate=16000")
            if(speech)c.setRequestProperty("X-Microsoft-OutputFormat","raw-16khz-16bit-mono-pcm")
            c.outputStream.use{it.write(bytes)}
            val status=c.responseCode
            if(status!=200)throw Status(status)
            return c.inputStream.use{it.readBytes()}
        }finally{c.disconnect();connections.remove(c)}
    }
    fun say(text:String,done:()->Unit={},onError:(()->Unit)?=null){
        if(closed)return
        cancel()
        val id=serial
        busy=true
        io.execute{
            val result=runCatching{
                if(closed||id!=serial)return@execute
                val safe=android.text.TextUtils.htmlEncode(text.take(1600))
                val xml="<speak version='1.0' xml:lang='he-IL'><voice name='he-IL-HilaNeural'>$safe</voice></speak>"
                val pcm=post(true,xml.toByteArray())
                if(closed||id!=serial)return@execute
                val t=AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(16000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size).build()
                try{
                    playing=t
                    check(t.write(pcm,0,pcm.size)==pcm.size)
                    if(closed||id!=serial)return@execute
                    t.play()
                    val end=SystemClock.elapsedRealtime()+pcm.size/32+3000
                    while(!closed&&id==serial&&t.playbackHeadPosition<pcm.size/2&&SystemClock.elapsedRealtime()<end)Thread.sleep(40)
                    if(!closed && id==serial)check(t.playbackHeadPosition>0)
                }finally{playing=null;t.release()}
            }
            main.post{if(!closed&&serial==id){
                busy=false
                if(result.isFailure){
                    report(error("השמעת קול",result.exceptionOrNull()))
                    if(onError!=null)onError() else done()
                }else done()
            }}
        }
    }
    private val pcm=ByteBuffer.allocate(16*32000).order(ByteOrder.LITTLE_ENDIAN)
    private var quiet=0
    @Volatile private var pending=false
    internal val recognizing:Boolean get()=pending
    @Volatile private var inputVersion=0
    @Synchronized fun mute(){inputVersion++;reset()}
    @Synchronized fun reset(){pcm.clear();quiet=0}
    @Synchronized fun samples(data:ByteArray,rate:Int,channels:Int,callback:(String)->Unit){
        if(closed||playing!=null||pending||channels<1||rate<16000){reset();return}
        val raw=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val count=raw.remaining()/channels*16000/rate
        if(count==0||count>8000)return
        var peak=0
        for(i in 0 until count)peak=maxOf(peak,kotlin.math.abs(raw.get((i.toLong()*rate/16000).toInt()*channels).toInt()))
        if(peak<550&&pcm.position()==0)return
        quiet=if(peak<550)quiet+count else 0
        for(i in 0 until count)if(pcm.remaining()>=2)pcm.putShort(raw.get((i.toLong()*rate/16000).toInt()*channels))
        if(quiet<8000&&pcm.hasRemaining())return
        val n=pcm.position()
        if(n-quiet*2<8000){reset();return}
        val wav=ByteBuffer.allocate(n+44).order(ByteOrder.LITTLE_ENDIAN)
        wav.put("RIFF".toByteArray()).putInt(n+36).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
            .putInt(16000).putInt(32000).putShort(2).putShort(16).put("data".toByteArray()).putInt(n).put(pcm.array(),0,n)
        reset();pending=true
        val version=inputVersion
        recognition.execute{
            val r=runCatching{if(closed||version!=inputVersion)"" else JSONObject(post(false,wav.array()).decodeToString()).optString("DisplayText","")}
            main.post{
                pending=false
                if(!closed && version==inputVersion){
                    if(r.isFailure)report(error("תמלול",r.exceptionOrNull()))
                    r.getOrNull()?.takeIf{it.isNotBlank()}?.let(callback)
                }
            }
        }
    }
    fun cancel(){serial++;busy=false;runCatching{playing?.pause()}}
    @Synchronized fun close(){closed=true;cancel();pcm.array().fill(0);io.shutdownNow();recognition.shutdownNow();val open=connections.toList();if(open.isNotEmpty())Thread({open.forEach{runCatching{it.disconnect()}}},"Joy-speech-stop").start()}
}
