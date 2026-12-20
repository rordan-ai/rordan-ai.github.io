package inc.`fun`.joyride

import ai.onnxruntime.*
import android.content.Context
import android.media.*
import android.os.*
import org.json.JSONObject
import java.util.concurrent.Executors
import kotlin.math.abs

internal class LocalVoice(context:Context) {
    private val app=context.applicationContext
    private val main=Handler(Looper.getMainLooper())
    private companion object { val worker=Executors.newSingleThreadExecutor() }
    private val dictionary by lazy{JSONObject(app.assets.open("voice/vocab.json").bufferedReader().use{it.readText()})}
    private var session:OrtSession?=null
    @Volatile private var job=0
    @Volatile private var audio:AudioTrack?=null
    private var closed=false
    private fun generate(text:String):ShortArray{
        val env=OrtEnvironment.getEnvironment()
        val net=session?:OrtSession.SessionOptions().use{opt->
            opt.setIntraOpNumThreads(2)
            opt.setInterOpNumThreads(1)
            app.assets.open("voice/hebrew.onnx").use{input->
                val bytes=java.nio.ByteBuffer.allocateDirect(app.assets.openFd("voice/hebrew.onnx").use{it.length.toInt()})
                val buf=ByteArray(65536)
                while(true){val n=input.read(buf);if(n<0)break;bytes.put(buf,0,n)}
                bytes.flip()
                env.createSession(bytes,opt)
            }
        }.also{session=it}
        val ids=LongArray(1+text.length*2)
        text.forEachIndexed{i,c->ids[i*2+1]=dictionary.getLong(c.toString())}
        OnnxTensor.createTensor(env,arrayOf(ids)).use{tensor->
            net.run(mapOf("ids" to tensor)).use{res->
                val wave=(res[0].value as Array<*>)[0] as FloatArray
                val peak=wave.fold(0.01f){a,b->maxOf(a,abs(b))}
                return ShortArray(wave.size){(wave[it]*28500/peak).toInt().coerceIn(-32767,32767).toShort()}
            }
        }
    }
    fun play(text:String,done:(Boolean)->Unit){
        if(closed)return
        stop()
        val id=job
        worker.execute{
            val ok=runCatching{
                val parts=SpeechText.parts(text)
                require(parts.isNotEmpty())
                for(part in parts){
                    if(job!=id)return@execute
                    val pcm=generate(part)
                    if(job!=id)return@execute
                    val track=AudioTrack.Builder()
                        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                        .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(16000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                        .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size*2).build()
                    try{
                        audio=track
                        if(job!=id)return@execute
                        check(track.write(pcm,0,pcm.size)==pcm.size)
                        track.play()
                        val until=SystemClock.elapsedRealtime()+pcm.size/16+2500
                        while(job==id&&track.playbackHeadPosition<pcm.size&&SystemClock.elapsedRealtime()<until)Thread.sleep(30)
                        check(track.playbackHeadPosition>0)
                    }finally{audio=null;track.release()}
                }
                true
            }.getOrElse{android.util.Log.w("JoyVoice",it.javaClass.simpleName);false}
            main.post{if(id==job)done(ok)}
        }
    }
    fun stop(){job++;runCatching{audio?.pause()}}
    fun close(){if(closed)return;closed=true;stop();worker.execute{runCatching{session?.close()};session=null}}
}
