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
        @Volatile var peak=0
        @Volatile var heard=false
        @Volatile var attempts=0
        @Volatile var frames=0L
    }
    private val main=Handler(Looper.getMainLooper())
    private val power by lazy{getSystemService(PowerManager::class.java)!!}
    private val nm by lazy{getSystemService(NotificationManager::class.java)!!}
    private var lock:PowerManager.WakeLock?=null
    private var worker:Thread?=null
    @Volatile private var active=false
    override fun onBind(i:Intent?)=null
    private var deadline=0L
    private fun note(line:String):Notification{
        val stop=PendingIntent.getService(this,641,Intent(this,HeyJoy::class.java).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this,"heyjoy").setSmallIcon(R.drawable.notification_cursor)
            .setContentTitle("${phrase(this)} · מיקרופון מקומי")
            .setWhen(System.currentTimeMillis()+(deadline-SystemClock.elapsedRealtime()).coerceAtLeast(0L))
            .setUsesChronometer(true).setChronometerCountDown(true).setShowWhen(true)
            .setContentText(line).setContentIntent(stop).setOngoing(true)
            .addAction(Notification.Action.Builder(null,"סיום ההאזנה לשעה",stop).build()).build()
    }
    override fun onStartCommand(i:Intent?,flags:Int,id:Int):Int{
        if(i?.action=="stop"){message="ההמתנה נעצרה";stopSelf();return START_NOT_STICKY}
        if(active)return START_NOT_STICKY
        try{
            nm.createNotificationChannel(NotificationChannel("heyjoy","מילת השכמה",NotificationManager.IMPORTANCE_LOW))
            nm.createNotificationChannel(NotificationChannel("joyhit","Hey Joy זוהה",NotificationManager.IMPORTANCE_HIGH))
            check(nm.areNotificationsEnabled() && nm.getNotificationChannel("heyjoy").importance>0 && nm.getNotificationChannel("joyhit").importance>0)
            val start=i?.getLongExtra("armedAt",-1L)?:-1L
            val duration=WakePolicy.remaining(start,SystemClock.elapsedRealtime())
            if(duration<=0){stopSelf();return START_NOT_STICKY}
            if(flags and START_FLAG_REDELIVERY==0)check(SkydiveForeground.active==null && power.isInteractive && !getSystemService(KeyguardManager::class.java)!!.isKeyguardLocked)
            nm.cancel(642)
            deadline=start+WakePolicy.MAX_LISTEN_MS
            startForeground(641,note("מתכונן · לחיצה לעצירה"),ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            lock=power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Joy:HeyJoy").apply{acquire(duration)}
            active=true;running=true;off=0;frames=0;peak=0;heard=false;attempts=0;message="טוען זיהוי מקומי…"
            main.postDelayed({if(active){message="הסתיימה שעת המתנה";stopSelf()}},duration)
            resumeWhenIdle(start)
        }catch(_:Exception){message="בדקו הרשאות מיקרופון והתראות";stopSelf()}
        return if(active)START_REDELIVER_INTENT else START_NOT_STICKY
    }
    private fun resumeWhenIdle(start:Long){
        if(!active)return
        if(WakePolicy.remaining(start,SystemClock.elapsedRealtime())==0L){
            message="הסתיימה שעת המתנה"
            stopSelf()
            return
        }
        if(SkydiveForeground.active!=null){
            main.postDelayed({resumeWhenIdle(start)},700L)
            return
        }
        message="טוען זיהוי מקומי…"
        worker=Thread({listen(start)},"HeyJoy-local").apply{start()}
    }
    private var micRetries=0
    private fun listen(start:Long){
        val priorFrames=frames
        var recoverable=false
        fun usable()=active && SkydiveForeground.active==null &&
            WakePolicy.usable(start,start+WakePolicy.MAX_LISTEN_MS,SystemClock.elapsedRealtime())
        var hit=false
        var stage="טעינת מודל הזיהוי"
        var failure:String?=null
        var record:AudioRecord?=null
        val buf=ShortArray(1600)
        try{
            OfflineWakeEngine.open(this,name(this)){usable()}.use{e->
                stage="פתיחת המיקרופון"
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
                stage="קריאת המיקרופון"
                while(usable()){
                    val n=mic.read(buf,0,buf.size)
                    check(n>0)
                    var level=0
                    for(j in 0 until n)level=maxOf(level,kotlin.math.abs(buf[j].toInt()))
                    peak=level
                    if(level>150)heard=true
                    frames+=n
                    if(!power.isInteractive)off+=n
                    stage="זיהוי הביטוי"
                    val matched=e.accept(buf,n)
                    if(attempts!=e.finalized && !matched){
                        message="נקלט דיבור ללא התאמה · אמרו "+phrase(this)
                    }
                    attempts=e.finalized
                    stage="קריאת המיקרופון"
                    if(matched&&usable()){hit=true;break}
                    buf.fill(0)
                }
            }
        }catch(ex:Exception){
            recoverable=ex !is SecurityException && (stage=="פתיחת המיקרופון" || stage=="קריאת המיקרופון")
            failure="תקלה בשלב $stage · ${ex.javaClass.simpleName}"}
        catch(ex:LinkageError){failure="מנוע הדיבור לא נטען · ${ex.javaClass.simpleName}"}
        finally{
            buf.fill(0)
            runCatching{record?.stop()};runCatching{record?.release()}
            main.post{
                if(active){
                    worker=null
                    if(frames-priorFrames>=80000L)micRetries=0
                    if(WakePolicy.remaining(start,SystemClock.elapsedRealtime())==0L){
                        message="הסתיימה שעת המתנה"
                        stopSelf()
                    }else if(failure!=null && recoverable && micRetries<3 && SkydiveForeground.active==null){
                        micRetries++
                        message="ממתינה שהמיקרופון יתפנה"
                        nm.notify(641,note(message))
                        main.postDelayed({resumeWhenIdle(start)},1200L*micRetries)
                    }else if(failure!=null && SkydiveForeground.active==null){
                        message=failure.orEmpty()
                        android.widget.Toast.makeText(this,message,android.widget.Toast.LENGTH_LONG).show()
                        stopSelf()
                    }else{
                        message="המתנה מושהית בזמן השיחה"
                        nm.notify(641,note("ההמתנה תתחדש אחרי השיחה · לחיצה תבטל את ההמתנה"))
                        if(hit && usable())wake()
                        main.postDelayed({resumeWhenIdle(start)},if(hit)5500L else 900L)
                    }
                }
            }
        }
    }
    private fun wake(){
        android.widget.Toast.makeText(this,"זוהה "+phrase(this),android.widget.Toast.LENGTH_SHORT).show()
        JoyPhraseService.complete(true,name(this))
        val pending=PendingIntent.getActivity(this,642,Intent(this,WakePrompt::class.java),PendingIntent.FLAG_IMMUTABLE)
        val n=Notification.Builder(this,"joyhit").setSmallIcon(R.drawable.notification_cursor)
            .setContentTitle("שמעתי ${phrase(this)}").setContentText("אם ג׳וי לא נפתחה, לחצו כאן")
            .setContentIntent(pending).setAutoCancel(true).setTimeoutAfter(60000)
            .setVisibility(Notification.VISIBILITY_PUBLIC).build()
        nm.notify(642,n)
        message=if(JoyAssistant.show(fromDetector=true))"זוהה · נשלחה בקשה לעוזר" else "זוהה · לחצו על ההתראה"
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
