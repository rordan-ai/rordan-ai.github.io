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

class JoyAssistant:VoiceInteractionService(){
    companion object {
        private var current:JoyAssistant?=null
        private val wakeTicket=WakeTicket()
        fun consume(token:String?)=wakeTicket.consume(token,SystemClock.elapsedRealtime())
        fun show(fromDetector:Boolean=false):Boolean{
            val a=current?:return false
            return runCatching{
                if(!a.getSystemService(RoleManager::class.java)!!.isRoleHeld(RoleManager.ROLE_ASSISTANT))return false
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

class JoySessionService:VoiceInteractionSessionService(){
    override fun onNewSession(args:Bundle?):VoiceInteractionSession=object:VoiceInteractionSession(this){
        override fun onCreateContentView():View=Button(context).apply{
            text="פתיחת Joy"
            setOnClickListener{openPrompt()}
        }
        override fun onShow(args:Bundle?,flags:Int){
            super.onShow(args,flags)
            val manual=args?.getBoolean("localWake")!=true &&
                flags and (VoiceInteractionSession.SHOW_SOURCE_APPLICATION or VoiceInteractionSession.SHOW_SOURCE_ACTIVITY or VoiceInteractionSession.SHOW_SOURCE_NOTIFICATION)==0
            val detected=args?.getBoolean("localWake")==true && JoyAssistant.consume(args?.getString("wakeTicket"))
            if((manual || detected) && quick()){
                context.getSystemService(NotificationManager::class.java)?.cancel(642)
                hide()
                return
            }
            openPrompt()
        }
        private fun quick():Boolean=runCatching{
            val c=context
            val notices=c.getSystemService(NotificationManager::class.java)?:return false
            if(!notices.areNotificationsEnabled() || notices.getNotificationChannel("session")?.importance==NotificationManager.IMPORTANCE_NONE)return false
            if(!c.getSharedPreferences("setup",0).getBoolean("quickSky",false) ||
               c.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked!=false ||
               c.getSystemService(PowerManager::class.java)?.isInteractive!=true ||
               c.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_ASSISTANT)!=true ||
               c.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=0 ||
               !GuardList.reviewed(c) || !ChatLogin(c.applicationContext).signedIn ||
               inc.`fun`.joyride.skydive.KeyStoreConfig(c).selected!=inc.`fun`.joyride.skydive.Engine.SKY ||
               SkydiveForeground.active!=null)return false
            if(inc.`fun`.joyride.skydive.SkydiveWindows.instance==null)return false
            c.startForegroundService(Intent(c,SkydiveForeground::class.java).putExtra("task","").putExtra("engine","SKY").putExtra("quick",true))
            true
        }.getOrDefault(false)
        private fun openPrompt(){
            if(SkydiveForeground.active!=null){hide();return}
            runCatching{
                startAssistantActivity(Intent(context,WakePrompt::class.java))
            }.onSuccess{hide()}
        }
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
