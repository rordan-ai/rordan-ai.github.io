package inc.`fun`.joyride

import android.content.Context
import android.os.*
import android.speech.tts.*
import java.util.Locale

internal class HebrewSpeaker(private val context:Context,private val allowNetwork:Boolean, private val display:(String)->Unit, private val fallback:Boolean=true) {
    private val local=LocalVoice(context)
    private val main=Handler(Looper.getMainLooper())
    private var tts:TextToSpeech?=null
    private var serial=0
    private var engineId=0
    private var closed=false
    private var triedGoogle=false
    private var ready=false
    var busy=false
        private set
    private var done:((Boolean)->Unit)?=null
    private var queued:String?=null
    var state="initializing"
        private set
    fun init(engine:String?=null){
        if(!allowNetwork){
            state="local"
            display("הקראה מקומית בעברית · עוצמת מדיה")
            return
        }
        val id=++engineId
        runCatching{tts?.shutdown()}
        val listener=TextToSpeech.OnInitListener{code->main.post {
            if(!closed && id==engineId)runCatching{configure(code)}.onFailure{unavailable()}
        }}
        try{tts=if(engine==null)TextToSpeech(context,listener) else TextToSpeech(context,listener,engine)}
        catch(_:Exception){unavailable()}
        main.postDelayed({if(!closed&&id==engineId&&state=="initializing")unavailable()},6000)
    }
    private fun configure(code:Int){
        val t=tts
        if(code!=TextToSpeech.SUCCESS||t==null){unavailable();return}
        val configured=runCatching{
            val local=t.voices.orEmpty().filter{it.locale.language in setOf("he","iw")&&(allowNetwork||!it.isNetworkConnectionRequired) && !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)}
                .maxByOrNull{it.quality+if(it.isNetworkConnectionRequired)0 else 10000}
            if(local!=null)t.setVoice(local)==TextToSpeech.SUCCESS
            else t.setLanguage(Locale.forLanguageTag("he-IL"))>=0 && (allowNetwork||t.voice?.isNetworkConnectionRequired==false)
        }.getOrDefault(false)
        if(!configured){
            if(!triedGoogle && runCatching{t.engines.any{it.name=="com.google.android.tts"}}.getOrDefault(false)){
                triedGoogle=true;init("com.google.android.tts");return
            }
            unavailable();return
        }
        t.setOnUtteranceProgressListener(object:UtteranceProgressListener(){
            override fun onStart(id:String?){}
            override fun onDone(id:String?){main.post{finish(id,true)}}
            override fun onError(id:String?){main.post{finish(id,false)}}
        })
        state="ready";ready=true
        display("הקראה בעברית פעילה · עוצמת מדיה")
        queued?.let{play(it)}
    }
    private fun unavailable(){
        engineId++
        if(!fallback){
            state="failed";ready=false
            if(busy)finish(serial.toString(),false)
            return
        }
        state="local";ready=false
        display("עובר להקראה המובנית בעברית")
        if(busy)queued?.let{offline(it)}
    }
    fun say(text:String,after:(Boolean)->Unit){
        if(closed || state=="failed"){after(false);return}
        cancel()
        busy=true;done=after;queued=text
        val id=serial.toString()
        main.postDelayed({if(busy&&id==serial.toString()){local.stop();runCatching{tts?.stop()};finish(id,false)}},(12000L+text.length*240L).coerceAtMost(1000000L))
        if(ready)play(text) else if(state=="local")offline(text)
    }
    private fun offline(text:String){
        queued=null
        val id=serial.toString()
        local.play(text){ok->finish(id,ok)}
    }
    private fun play(text:String){
        val id=serial.toString()
        if(runCatching{tts?.speak(text,TextToSpeech.QUEUE_FLUSH,null,id)}.getOrNull()!=TextToSpeech.SUCCESS)
            finish(id,false)
    }
    private fun finish(id:String?,ok:Boolean){
        if(!busy||id!=serial.toString()||closed)return
        if(!ok && ready && queued!=null){unavailable();return}
        busy=false;queued=null
        if(!ok && ready)display("ההקראה נכשלה · בדקו את מנוע הדיבור")

        val action=done;done=null;action?.invoke(ok)
    }
    fun cancel(){local.stop();serial++;queued=null;done=null;if(busy)runCatching{tts?.stop()};busy=false}
    fun close(){closed=true;cancel();local.close();main.removeCallbacksAndMessages(null);runCatching{tts?.shutdown()}}
}
