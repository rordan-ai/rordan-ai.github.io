package inc.`fun`.joyride

import android.app.*
import android.app.role.RoleManager
import android.content.*
import android.os.*
import android.service.voice.*
import android.speech.RecognitionService
import android.speech.SpeechRecognizer
import android.widget.*
import android.view.*
import inc.`fun`.joyride.skydive.SkydiveForeground

import inc.`fun`.joyride.skydive.WakeTicket
import inc.`fun`.joyride.skydive.Engine
import inc.`fun`.joyride.skydive.KeyStoreConfig
import inc.`fun`.joyride.skydive.SkydiveWindows

class JoyAssistant:VoiceInteractionService(){
    companion object {
        private var current:JoyAssistant?=null
        private val wakeTicket=WakeTicket()
        internal fun selected(c:Context):Boolean =
            runCatching { c.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_ASSISTANT)==true }.getOrDefault(false) ||
                runCatching { VoiceInteractionService.isActiveService(c,ComponentName(c, JoyAssistant::class.java)) }.getOrDefault(false)
        fun consume(token:String?)=wakeTicket.consume(token,SystemClock.elapsedRealtime())
        fun show(fromDetector:Boolean=false):Boolean{
            val a=current?:return false
            return runCatching{
                if(!selected(a))return false
                val args=Bundle().apply{putBoolean("localWake",true)}
                if(fromDetector && a.getSharedPreferences("setup",0).getBoolean("quickSky",false) &&
                    a.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked==false &&
                    a.getSystemService(PowerManager::class.java)?.isInteractive==true){
                    args.putString("wakeTicket",wakeTicket.issue(SystemClock.elapsedRealtime()))
                }
                a.showSession(args,0);true
            }.getOrDefault(false)
        }
    }
    override fun onReady(){
        super.onReady()
        setDisabledShowContext(VoiceInteractionSession.SHOW_WITH_ASSIST or VoiceInteractionSession.SHOW_WITH_SCREENSHOT)
        current=this
    }
    override fun onLaunchVoiceAssistFromKeyguard(){show()}
    override fun onShutdown(){
        if(current===this){current=null;stopService(Intent(this,HeyJoy::class.java))}
        super.onShutdown()
    }
    override fun onDestroy(){if(current===this)current=null;super.onDestroy()}
}

internal object AssistantPolicy {
    private val external = VoiceInteractionSession.SHOW_SOURCE_APPLICATION or
        VoiceInteractionSession.SHOW_SOURCE_ACTIVITY or VoiceInteractionSession.SHOW_SOURCE_NOTIFICATION

    fun permittedSource(flags:Int, localWake:Boolean, verifiedWake:Boolean):Boolean =
        if(localWake) verifiedWake else flags and external == 0

    enum class Next { START, WAIT, PROMPT, STOP }
    fun next(elapsed:Long, unlocked:Boolean, authorized:Boolean, connected:Boolean, active:Boolean):Next = when {
        active || !unlocked || elapsed !in 0L..4000L -> Next.STOP
        !authorized -> Next.PROMPT
        !connected -> Next.WAIT
        else -> Next.START
    }
}

private fun Context.unlocked() =
    getSystemService(KeyguardManager::class.java)?.isKeyguardLocked==false &&
    getSystemService(PowerManager::class.java)?.isInteractive==true

class JoySessionService:VoiceInteractionSessionService(){
    override fun onNewSession(args:Bundle?):VoiceInteractionSession=object:VoiceInteractionSession(this){
        override fun onPrepareShow(args:Bundle?,flags:Int){
            super.onPrepareShow(args,flags)
            setUiEnabled(false)
        }
        override fun onShow(args:Bundle?,flags:Int){
            super.onShow(args,flags)
            if(SkydiveForeground.active!=null){hide();return}
            val local=args?.getBoolean("localWake")==true
            val verified=local && JoyAssistant.consume(args?.getString("wakeTicket"))
            val quick=AssistantPolicy.permittedSource(flags,local,verified) && context.unlocked() &&
                context.getSharedPreferences("setup",0).getBoolean("quickSky",false)
            val target=if(quick)AssistantStart.request(context) else Intent(context,WakePrompt::class.java)
            runCatching{startAssistantActivity(target)}.onFailure{
                // Keep the same one-use request when a vendor rejects assistant task mode.
                runCatching{context.startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}.onFailure{
                    Toast.makeText(context,"לא ניתן לפתוח את Joy. בדקו את בחירת העוזר בהגדרות",Toast.LENGTH_LONG).show()
                }
            }
            hide()
        }
    }
}

/** Foreground handoff for Android's microphone permission check. No home action or share dialog. */
class AssistantStart:Activity(){
    companion object {
        private val handoff=WakeTicket()
        internal fun request(c:Context)=Intent(c,AssistantStart::class.java)
            .putExtra("handoff",handoff.issue(SystemClock.elapsedRealtime()))
    }
    private val handler=Handler(Looper.getMainLooper())
    private var started=-1L
    private val retry=Runnable{attempt()}
    private var done=false
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        // ACTION_ASSIST here requires the system signature permission in the manifest.
        if(state!=null || !unlocked() || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY!=0 ||
            (intent.action!=Intent.ACTION_ASSIST && !handoff.consume(intent.getStringExtra("handoff"),SystemClock.elapsedRealtime()))){
            finish()
            return
        }
        started=SystemClock.elapsedRealtime()
    }
    override fun onResume(){
        super.onResume()
        if(!isFinishing && started>=0)handler.post(retry)
    }
    override fun onPause(){
        handler.removeCallbacks(retry)
        done=true
        super.onPause()
        if(!isFinishing)finish()
    }
    private fun attempt(){
        if(done || isFinishing || isDestroyed)return
        val elapsed=SystemClock.elapsedRealtime()-started
        val connected=SkydiveWindows.instance!=null
        val live=SkydiveForeground.active!=null
        if(!connected && !live && unlocked() && elapsed in 0L..3999L &&
            getSharedPreferences("setup",0).getBoolean("quickSky",false)){
            handler.postDelayed(retry,100)
            return
        }
        val enabled=getSharedPreferences("setup",0).getBoolean("quickSky",false)
        val notices=getSystemService(NotificationManager::class.java)
        val authorized=enabled && JoyAssistant.selected(this) &&
            notices?.areNotificationsEnabled()==true &&
            notices.getNotificationChannel("session")?.importance!=NotificationManager.IMPORTANCE_NONE &&
            checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==0 &&
            GuardList.reviewed(this) && KeyStoreConfig(this).selected==Engine.SKY &&
            ChatLogin(applicationContext).signedIn
        when(AssistantPolicy.next(elapsed,unlocked(),authorized,connected,live)){
            AssistantPolicy.Next.WAIT -> {
                // Accessibility may be enabled but still binding after a process start or update.
                handler.postDelayed(retry,100)
                return
            }
            AssistantPolicy.Next.START -> {
                getSystemService(NotificationManager::class.java)?.cancel(642)
                runCatching {
                    startForegroundService(Intent(this,SkydiveForeground::class.java)
                        .putExtra("task","").putExtra("engine",Engine.SKY.name).putExtra("quick",true))
                }.onFailure {
                    Toast.makeText(this,"Android מנע הפעלת מיקרופון. בדקו הרשאות ב־Joy",Toast.LENGTH_LONG).show()
                }
            }
            AssistantPolicy.Next.PROMPT -> {
                if(enabled)Toast.makeText(this,"השלימו הפעלה ראשונית ב־Joy ובדקו הרשאות מיקרופון והתראות",Toast.LENGTH_LONG).show()
                startActivity(Intent().setClassName(this,"$packageName.WidgetStart").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            AssistantPolicy.Next.STOP -> if(!live && !connected && unlocked())
                Toast.makeText(this,R.string.controls_timeout,Toast.LENGTH_LONG).show()
        }
        done=true
        finish()
    }
}

/** Private phrase recognizer only reports a match from an already consented local standby. */
class JoyPhraseService:RecognitionService(){
    companion object{
        private var client:Callback?=null
        fun complete(hit:Boolean,name:String="joy"){
            val c=client?:return
            client=null
            runCatching{
                if(hit)c.results(Bundle().apply{putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION,arrayListOf("hey $name"))})
                else c.error(SpeechRecognizer.ERROR_NO_MATCH)
            }
        }
    }
    override fun onStartListening(intent:Intent,listener:Callback){
        if(!HeyJoy.running || client!=null)listener.error(SpeechRecognizer.ERROR_RECOGNIZER_BUSY)
        else{client=listener;listener.readyForSpeech(Bundle())}
    }
    override fun onStopListening(listener:Callback){if(client===listener)complete(false)}
    override fun onCancel(listener:Callback){if(client===listener)client=null}
}

class WakePrompt:Activity(){
    private val lock by lazy{getSystemService(KeyguardManager::class.java)!!}
    private var opened=false
    private val unlockCheck=object:Runnable{
        override fun run(){
            if(opened||isFinishing||isDestroyed)return
            if(hasWindowFocus())proceed()
            if(!opened)handler.postDelayed(this,400)
        }
    }
    private val handler=Handler(Looper.getMainLooper())
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        getSystemService(NotificationManager::class.java)?.cancel(642)
        setContentView(LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setPadding(48,64,48,64)
            addView(TextView(context).apply{text=HeyJoy.phrase(context);textSize=35f})
            addView(TextView(context).apply{text="כדי להמשיך יש לפתוח את נעילת הטלפון";textSize=19f;gravity=Gravity.CENTER})
            addView(Button(context).apply{
                text="פתיחת Joy"
                setOnClickListener{
                    if(!lock.isKeyguardLocked)proceed()
                    else lock.requestDismissKeyguard(this@WakePrompt,object:KeyguardManager.KeyguardDismissCallback(){
                        override fun onDismissSucceeded(){proceed()}
                    })
                }
            })
            addView(Button(context).apply{text="ביטול";setOnClickListener{finish()}})
        })
        handler.postDelayed({finish()},30000)
    }
    override fun onResume(){
        super.onResume()
        handler.removeCallbacks(unlockCheck)
        handler.post(unlockCheck)
    }
    override fun onPause(){handler.removeCallbacks(unlockCheck);super.onPause()}
    override fun onWindowFocusChanged(focus:Boolean){super.onWindowFocusChanged(focus);if(focus)proceed()}
    private fun proceed(){
        if(opened||isFinishing||isDestroyed||lock.isKeyguardLocked)return
        opened=true
        startActivity(Intent().setClassName(this,"$packageName.WidgetStart").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
    override fun onDestroy(){handler.removeCallbacksAndMessages(null);super.onDestroy()}
}
