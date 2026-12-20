package inc.`fun`.joyride

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.media.*
import android.os.*
import inc.`fun`.joyride.skydive.SkydiveForeground
import inc.`fun`.joyride.skydive.WakePolicy

class HeyJoy:Service(){
    companion object{
        fun name(c:Context)=WakePolicy.safe(c.getSharedPreferences("setup",MODE_PRIVATE).getString("wakeName","joy"))
        fun phrase(c:Context)="Hey "+name(c).replaceFirstChar{it.uppercaseChar()}
        @Volatile var running=false
        @Volatile var message="ההמתנה כבויה"
        @Volatile var off=0L
        @Volatile var frames=0L
    }
    private val main=Handler(Looper.getMainLooper())
    private val power by lazy{getSystemService(PowerManager::class.java)!!}
    private val nm by lazy{getSystemService(NotificationManager::class.java)!!}
    private var lock:PowerManager.WakeLock?=null
    private var worker:Thread?=null
    @Volatile private var active=false
    override fun onBind(i:Intent?)=null
    private fun note(line:String):Notification{
        val stop=PendingIntent.getService(this,641,Intent(this,HeyJoy::class.java).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this,"heyjoy").setSmallIcon(R.drawable.notification_cursor)
            .setContentTitle("${phrase(this)} · מיקרופון מקומי")
            .setContentText(line).setContentIntent(stop).setOngoing(true)
            .addAction(Notification.Action.Builder(null,"עצירה",stop).build()).build()
    }
    override fun onStartCommand(i:Intent?,flags:Int,id:Int):Int{
        if(i?.action=="stop"){message="ההמתנה נעצרה";stopSelf();return START_NOT_STICKY}
        if(active)return START_NOT_STICKY
        try{
            nm.createNotificationChannel(NotificationChannel("heyjoy","מילת השכמה",NotificationManager.IMPORTANCE_LOW))
            nm.createNotificationChannel(NotificationChannel("joyhit","Hey Joy זוהה",NotificationManager.IMPORTANCE_HIGH))
            check(nm.areNotificationsEnabled() && nm.getNotificationChannel("heyjoy").importance>0 && nm.getNotificationChannel("joyhit").importance>0)
            check(SkydiveForeground.active==null && power.isInteractive && !getSystemService(KeyguardManager::class.java)!!.isKeyguardLocked)
            nm.cancel(642)
            startForeground(641,note("מתכונן · לחיצה לעצירה"),ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            val duration=WakePolicy.MAX_LISTEN_MS
            lock=power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Joy:HeyJoy").apply{acquire(duration)}
            active=true;running=true;off=0;frames=0;message="טוען זיהוי מקומי…"
            val start=SystemClock.elapsedRealtime()
            main.postDelayed({if(active){message="הסתיימה שעת המתנה";stopSelf()}},duration)
            worker=Thread({listen(start)},"HeyJoy-local").apply{start()}
        }catch(_:Exception){message="בדקו הרשאות מיקרופון והתראות";stopSelf()}
        return START_NOT_STICKY
    }
    private fun listen(start:Long){
        fun usable()=active && SkydiveForeground.active==null &&
            WakePolicy.usable(start,start+WakePolicy.MAX_LISTEN_MS,SystemClock.elapsedRealtime())
        var hit=false
        var record:AudioRecord?=null
        val buf=ShortArray(1600)
        try{
            OfflineWakeEngine.open(this,name(this)){usable()}.use{e->
                val minimum=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
                require(minimum>0)
                val mic=AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,maxOf(minimum*2,12800))
                record=mic
                check(usable() && mic.state==AudioRecord.STATE_INITIALIZED)
                mic.startRecording()
                check(mic.recordingState==AudioRecord.RECORDSTATE_RECORDING)
                main.post{if(active){
                    message="מוכן · אמרו ${phrase(this)}"
                    nm.notify(641,note("ממתין ל־${phrase(this)} ברקע · לחיצה לעצירה"))
                }}
                while(usable()){
                    val n=mic.read(buf,0,buf.size)
                    check(n>0)
                    frames+=n
                    if(!power.isInteractive)off+=n
                    if(e.accept(buf,n)&&usable()){hit=true;break}
                    buf.fill(0)
                }
            }
        }catch(_:Exception){}catch(_:LinkageError){}
        finally{
            buf.fill(0)
            runCatching{record?.stop()};runCatching{record?.release()}
            main.post{
                if(active){
                    if(hit && usable())wake() else message="ההמתנה הסתיימה · בדקו שהמיקרופון פנוי"
                    stopSelf()
                }
            }
        }
    }
    private fun wake(){
        JoyPhraseService.complete(true,name(this))
        val pending=PendingIntent.getActivity(this,642,Intent(this,WakePrompt::class.java),PendingIntent.FLAG_IMMUTABLE)
        val n=Notification.Builder(this,"joyhit").setSmallIcon(R.drawable.notification_cursor)
            .setContentTitle("שמעתי ${phrase(this)}").setContentText("לחצו לפתיחת ג׳וי ולאישור השיתוף")
            .setContentIntent(pending).setAutoCancel(true).setTimeoutAfter(60000)
            .setVisibility(Notification.VISIBILITY_PUBLIC).build()
        nm.notify(642,n)
        message=if(JoyAssistant.show())"זוהה · נשלחה בקשה לעוזר" else "זוהה · לחצו על ההתראה"
    }
    override fun onDestroy(){
        active=false;running=false
        JoyPhraseService.complete(false)
        main.removeCallbacksAndMessages(null)
        worker?.interrupt()
        if(lock?.isHeld==true)runCatching{lock?.release()}
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
