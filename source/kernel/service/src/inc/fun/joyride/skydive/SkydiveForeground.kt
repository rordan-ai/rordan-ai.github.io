package inc.`fun`.joyride.skydive

import android.accessibilityservice.AccessibilityService
import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Rect
import android.os.*
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import inc.`fun`.joyride.MainActivity
import inc.`fun`.joyride.R
import inc.`fun`.joyride.GuardList
import inc.`fun`.joyride.StartWidget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

class SkydiveForeground : android.app.Service() {
    companion object {
        private val current = MutableStateFlow<SkydiveForeground?>(null)
        val session = current.asStateFlow()
        val active get() = current.value
    }
    private val main = Handler(Looper.getMainLooper())
    private val timing by lazy { JSONObject(assets.open("skydive/timing.json").bufferedReader()
        .use { it.readText() }) }
    private val transport get() = timing.getJSONObject("transport")
    val handshake get() = transport.getInt("skydiveHandshakeMs")
    private val deadline = Runnable { end("Connection timed out") }
    private val start = SystemClock.elapsedRealtime()
    private lateinit var ax: SkydiveWindows
    private lateinit var screen: Rect
    private var permitted=emptySet<String>()
    private var blocked=emptySet<String>()
    internal fun isBlocked(pkg:String)=pkg in blocked
    internal fun acceptWindow(pkg:String):Boolean{
        if(pkg in blocked && active===this){
            generation=-1
            main.post{end("השיחה הסתיימה · אפליקציה חסומה")}
            return false
        }
        return Gate.allows(pkg,packageName,permitted,blocked)
    }
    private val shade = ShadeRecovery()
    internal fun topSwipe() { shade.drag(SystemClock.elapsedRealtime()) }
    private fun shadeHint() {
        Toast.makeText(this,"שיתוף התמונה מושהה · החליקו למעלה לסגירת הווילון ולהמשך",Toast.LENGTH_LONG).show()
    }
    internal fun currentWindow():Int? {
        if(active!==this)return null
        observe()
        val panel = generation < 0 && runCatching { ax.shadeVisible() }.getOrDefault(false)
        when (shade.check(SystemClock.elapsedRealtime(), panel)) {
            ShadeRecovery.Action.DISMISS -> {
                val ok = runCatching {
                    ax.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
                }.getOrDefault(false)
                main.postDelayed({
                    if (active === this) {
                        observe()
                        if (target == null && runCatching { ax.shadeVisible() }.getOrDefault(false)) shadeHint()
                    }
                }, if (ok) 1000L else 100L)
            }
            ShadeRecovery.Action.HINT -> shadeHint()
            else -> Unit
        }
        if(generation<0)return null
        return target?.id
    }
    internal fun stillFocused():Boolean {
        val t=target?:return false
        return active===this && generation>=0 && runCatching {ax.target()==t}.getOrDefault(false)
    }
    internal fun imageRect(bw:Int,bh:Int,w:Int,h:Int):Rect {
        val area=target?.bounds ?: return Rect(0,0,w,h)
        if(area.isEmpty || bw==screen.width() && bh==screen.height())return Rect(0,0,w,h)
        return Rect(area.left*w/screen.width(),area.top*h/screen.height(),
            area.right*w/screen.width(),area.bottom*h/screen.height())
    }
    internal fun windowService()=ax
    private var controls: SkydiveOverlays? = null
    private var gesture: SkydiveGesture? = null
    private var external:ExternalSession?=null
    internal fun launchByName(label:String):Boolean {
        if (!stillFocused() || label.isBlank())return false
        val item=GuardList.apps(this).filter{it.first in permitted && it.first !in blocked &&
            it.second.equals(label.trim(),true)}.singleOrNull()?:return false
        val open=packageManager.getLaunchIntentForPackage(item.first)?:return false
        if(open.component?.packageName!=item.first || !stillFocused())return false
        return runCatching{ax.startActivity(open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));true}.getOrDefault(false)
    }
    private var speaker:inc.`fun`.joyride.HebrewSpeaker?=null
    internal fun speaking()=reading || speaker?.busy==true || azure?.busy==true
    private fun voiced()=speaker!=null || azure!=null
    private var protectUntil=0L
    private fun protectedRead()=reading || SystemClock.elapsedRealtime()<protectUntil
    private fun endRead(){
        reading=false
        protectUntil=SystemClock.elapsedRealtime()+900L
    }
    private fun direct()=peer!=null && SkyAudio.mode(getSharedPreferences("setup",0))==SkyAudio.DIRECT
    @Volatile private var reading=false
    @Volatile internal var azure:AzureSpeech?=null
    private var lastSpoken=""
    private var lastFeedback=-10000L
    private var lastWaze=-10000L
    private fun acknowledge(reply:String){
        if(protectedRead() || direct())return
        val now=SystemClock.elapsedRealtime()
        if(reply==lastSpoken && now-lastFeedback<3000L)return
        if(reply.contains("וייז")){
            if(now-lastWaze<4500 && !reply.contains("מנווט"))return
            lastWaze=now
        }
        lastSpoken=reply
        lastFeedback=now
        speak(reply)
    }
    private fun speak(text:String,done:()->Unit={}){
        val az=azure
        if(az!=null){
            speaker?.cancel()
            az.say(text,done){
                if(active===this){
                    val fallback=speaker?:inc.`fun`.joyride.HebrewSpeaker(this,false,{}).also{speaker=it;it.init()}
                    fallback.say(text){done()}
                }
            }
        } else speaker?.say(text){done()}
    }
    @Volatile internal var windowEpoch=0L
        private set
    internal fun speechSamples(bytes:ByteArray,rate:Int,channels:Int){
        if(reading || speaker?.busy==true)return
        val epoch=windowEpoch
        azure?.samples(bytes,rate,channels){
            if(active===this){
                if(!handleRead(it,epoch))command(it)
            }
        }
    }
    internal fun transcript(text:String,expected:Long?){
        if(active!==this || direct())return
        if(azure==null) {
            if(!handleRead(text,expected))command(text)
        }else if(VoiceIntent.read(text)==null)VoiceIntent.feedback(text)?.let{acknowledge(it)}
    }
    internal fun handleRead(text:String,expected:Long?):Boolean{
        val app=target?.app
        val req=readingContext.resolve(text,windowEpoch,SystemClock.elapsedRealtime(),
            app=="com.facebook.katana" || app=="com.facebook.lite")?:return false
        if(active!==this || direct() || reading)return true
        protectUntil=SystemClock.elapsedRealtime()+1800L
        if(!voiced()){
            controls?.announce("הקול מושתק. להקראה בחרו קול בתפריט משוב קולי")
            return true
        }
        if(req.isBlank()){
            speak("מה להקריא? אפשר לומר, ההודעה שלפני האחרונה")
            return true
        }
        if(expected==null || expected!=windowEpoch){
            speak("המסך השתנה או לא זוהה בזמן הדיבור. בקשו שוב כשהתוכן מוצג")
            return true
        }
        readScreen(req)
        return true
    }
    internal fun command(text:String){
        if(active!==this || direct() || (speaker==null && azure==null))return
        if(handleRead(text,windowEpoch))return
        readingContext.reset()
        protectUntil=0L
        VoiceIntent.feedback(text)?.let{acknowledge(it)}
    }
    private val readingContext=ReadingContext()
    private val reader=java.util.concurrent.Executors.newSingleThreadExecutor()
    @Volatile private var readId=0L
    private fun readScreen(request:String){
        if(active!==this || reading)return
        val requestedEpoch=windowEpoch
        observe()
        if(!sameReadWindow(requestedEpoch,windowEpoch)){
            speak("המסך השתנה. בקשו שוב כשהתוכן מוצג")
            return
        }
        val t=target
        if(t==null || !stillFocused() || isBlocked(t.app) || t.app=="com.android.systemui"){
            speak("אין כרגע חלון זמין להקראה. פתחו את התוכן ובקשו שוב")
            return
        }
        // A retry refers to this selector even when a previous, different read succeeded.
        readingContext.remember(request,windowEpoch,SystemClock.elapsedRealtime())
        // Discard commands based on a pre-read picture. Keep the current app in focus.
        interruptInput()
        val id=++readId
        val epoch=windowEpoch
        val bounds=Rect(t.bounds ?: screen)
        reading=true
        fun current()=active===this && epoch==windowEpoch && id==readId
        val timeout=Runnable{
            if(current()){
                readId++
                reading=false
                speak("המסך לא החזיר טקסט בזמן")
            }
        }
        main.postDelayed(timeout,4200L)
        fun attempt(retry:Boolean){
            if(!current())return
            reader.execute{
                var hint="לא נמצא טקסט נגיש בחלון הזה"
                val content=runCatching {
                    if(!current())return@runCatching null
                    val root=ax.windows.firstOrNull{it.id==t.id && it.isFocused && it.isActive && it.displayId==0}?.root?:return@runCatching null
                    val items=mutableListOf<VoiceIntent.Piece>()
                    val until=SystemClock.elapsedRealtime()+(if(retry)1100L else 2200L)
                    var remaining=if(retry)800 else 1600
                    var groups=0
                    var excluded=0
                    fun visit(node:android.view.accessibility.AccessibilityNodeInfo,depth:Int,parent:Int=-1){
                        if(!current() || SystemClock.elapsedRealtime()>until){remaining=0;return}
                        if(--remaining<0 || depth>36 || node.windowId!=t.id || node.packageName?.toString()!=t.app ||
                            node.isPassword || node.isEditable || node.isAccessibilityDataSensitive){
                            excluded++
                            return
                        }
                        val id=node.viewIdResourceName.orEmpty().substringAfterLast('/').lowercase()
                        val group=if(node.collectionItemInfo!=null || (parent<0 && node.isClickable && node.childCount in 1..16))groups++ else parent
                        val box=Rect()
                        node.getBoundsInScreen(box)
                        if(!box.isEmpty && !Rect.intersects(box,bounds)){excluded++;return}
                        if(!node.isVisibleToUser)excluded++
                        val visible=node.isVisibleToUser && Rect.intersects(box,bounds)
                        val before=items.size
                        val skipped=excluded
                        val button=node.className.toString().endsWith("Button")
                        val text=if(visible)node.text?.toString()?.trim().orEmpty() else ""
                        val isMessage=id.contains("message")
                        val structured=isMessage || id.contains("post") || id.contains("article")
                        for(i in 0 until minOf(node.childCount,remaining)){
                            if(remaining<=0 || !current())break
                            val child=node.getChild(i)
                            if(child==null)excluded++ else visit(child,depth+1,group)
                        }
                        // Never use a merged parent (text OR description) across a skipped subtree.
                        if(!visible || skipped!=excluded || (button && !structured && !node.isHeading))return
                        val card=structured || node.isHeading || node.collectionItemInfo!=null ||
                            (node.isClickable && node.childCount<=16)
                        val leaf=node.childCount==0
                        if(!leaf && !isMessage){
                            if(!card && text.isBlank())return
                            val children=items.subList(before,items.size)
                            if(ScreenReader.hasBody(children,t.app=="com.facebook.katana" || t.app=="com.facebook.lite"))return
                        }
                        val value=text.ifEmpty{
                            if(button)"" else node.contentDescription?.toString()?.trim().orEmpty()
                        }
                        if(value.isNotBlank())items.add(VoiceIntent.Piece(
                            value.take(1400),box.top,id,node.isHeading,group,text.isEmpty()))
                    }
                    visit(root,0)
        
                    if(remaining<=0)hint="לא הצלחתי לסרוק את כל התוכן בזמן. גללו לפריט המבוקש ונסו שוב"
                    else if(items.isNotEmpty())hint="מצאתי טקסט במסך, אבל לא זיהיתי את הפריט שביקשת"
                    val result=if(remaining<=0 || !current())null else VoiceIntent.onScreen(request,t.app,items)?.take(1400)
                    if(result==null && remaining>0 && items.isNotEmpty()){
                        if((ReadPosition.parse(request)?.index?:0)>0)
                            hint="אין מספיק פריטים מתאימים במסך. אפשר לגלול ולבקש שוב"
                        else if(request.contains("פוסט") || request.contains("כותר"))
                            hint="לא מצאתי את התוכן המבוקש. גללו עד שטקסט הפוסט גלוי ובקשו שוב"
                    }
                    result
                }.getOrNull()
                main.post{
                    if(!current())return@post
                    if(!stillFocused() || target!=t || isBlocked(t.app)){
                        main.removeCallbacks(timeout)
                        reading=false
                        return@post
                    }
                    if(content.isNullOrBlank() && retry){
                        main.postDelayed({attempt(false)},320L)
                        return@post
                    }
                    main.removeCallbacks(timeout)
                    if(!content.isNullOrBlank())readingContext.remember(request,epoch,SystemClock.elapsedRealtime())
                    speak(content?.takeIf{it.isNotBlank()}?:hint){if(current())endRead()}
                }
            }
        }
        attempt(true)
    }
    internal fun tell(value:String){
        if(active!==this)return
        if(ReadOutput.caption(voiced() || direct(),protectedRead()))controls?.announce(value.take(600))
        if(protectedRead() || direct() || (peer!=null && azure?.recognizing==true))return
        if(peer==null){speak(value.take(1000));return}
        if(SystemClock.elapsedRealtime()-lastFeedback<2200 || azure?.busy==true || speaking())return
        val reply=VoiceIntent.actionLabel(value)?:return
        acknowledge(reply)
    }
    internal fun externalDispatch(method:String,q:JSONObject,done:(Boolean)->Unit){
        if(external==null || w<=0 || h<=0)return done(false)
        for(k in listOf("x","y","to_x","to_y"))if(q.has(k)){
            val v=q.getInt(k)
            if(v !in 0..999)return done(false)
            q.put(k,v*(if(k.endsWith("x"))w else h)/1000)
        }
        dispatch(method,q,done)
    }
    private var peer: SkydivePeer? = null
    private var target: SkydiveWindows.Target? = null
    private var serial = 0L
    private var w = 0
    private var h = 0
    private var count = 0
    // Use the encoder clock. Main-thread delivery can batch several callbacks.
    private var secondStart = 0L
    private var inSecond = 0
    private var peak = 0
    @Volatile var generation = -1L
        private set
    private val locked = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = end("Screen locked")
    }
    override fun onBind(intent: Intent?) = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop") { end(); stopSelf(); return START_NOT_STICKY }
        if (active != null) return START_NOT_STICKY

        val task = intent?.getStringExtra("task")
        val access = SkydiveWindows.instance
        if (access == null || task != "" || !GuardList.reviewed(this)) { stopSelf(); return START_NOT_STICKY }
        val vault=KeyStoreConfig(this)
        val selected=vault.selected
        if(intent?.getStringExtra("engine")!=selected.name){stopSelf();return START_NOT_STICKY}
        ax = access
        ax.dismissEndAlert()
        val manager = getSystemService(NotificationManager::class.java)!!
        manager.createNotificationChannel(NotificationChannel("session", getString(R.string.app_name), NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 0, Intent(this, javaClass).setAction("stop"), PendingIntent.FLAG_IMMUTABLE)
        val note = Notification.Builder(this, "session").setSmallIcon(R.drawable.notification_cursor)
            .setContentTitle(getString(R.string.session_active)).setContentText("לחצו לעצירת המיקרופון, השיתוף והשליטה")
            .setContentIntent(stop).setOngoing(true).build()
        val audio = if (task.isEmpty()) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0
        if(intent?.getBooleanExtra("quick",false)==true && (selected!=Engine.SKY ||
            !getSharedPreferences("setup",MODE_PRIVATE).getBoolean("quickSky",false) ||
            !inc.`fun`.joyride.JoyAssistant.selected(this) ||
            checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED ||
            !manager.areNotificationsEnabled() ||
            manager.getNotificationChannel("session")?.importance==NotificationManager.IMPORTANCE_NONE ||
            getSystemService(android.app.KeyguardManager::class.java)?.isKeyguardLocked!=false ||
            getSystemService(PowerManager::class.java)?.isInteractive!=true)){
            stopSelf()
            return START_NOT_STICKY
        }
        try{startForeground(1, note, audio)}catch(_:RuntimeException){
            Toast.makeText(this,"לא ניתן להפעיל שיחה. בדקו את הרשאת המיקרופון ופתחו את Joy",Toast.LENGTH_LONG).show()
            stopSelf()
            return START_NOT_STICKY
        }
        current.value = this
        registerReceiver(locked, IntentFilter(Intent.ACTION_SCREEN_OFF), RECEIVER_NOT_EXPORTED)
        try {
            val settings=getSharedPreferences("setup",MODE_PRIVATE)
            if(selected==Engine.SKY && SkyAudio.preference(settings)==4){
                azure=AzureSpeech(settings.getString("azRegion","")!!,vault.speechKey()){
                    Toast.makeText(this,it,Toast.LENGTH_LONG).show()
                }
            }else if(if(selected==Engine.SKY) SkyAudio.mode(settings)==SkyAudio.READ
                else selected!=Engine.LIVE && settings.getBoolean("spoken66",false)){
                val androidVoice=if(selected==Engine.SKY)SkyAudio.preference(settings)==1 else settings.getBoolean("ttsNetwork",false)
                speaker=inc.`fun`.joyride.HebrewSpeaker(this,androidVoice,{MainActivity.update(it)}).also{it.init()}
            }
            blocked=GuardList.blocked(this)
            permitted=GuardList.apps(this).map{it.first}.toSet()
            screen = ax.getSystemService(WindowManager::class.java)!!.maximumWindowMetrics.bounds
            controls = SkydiveOverlays(ax, timing.getJSONObject("overlay").getLong("announcementMs"))
            gesture = SkydiveGesture(ax, screen, controls!!, timing.getJSONObject("input").getLong("skydiveHoldMs"))
            MainActivity.update(getString(R.string.connecting))
            StartWidget.refresh(this)
            if(intent?.getBooleanExtra("quick",false)!=true)check(ax.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME))
            main.postDelayed(deadline, if(selected==Engine.SKY)handshake.toLong() else 30000L)
            if(selected==Engine.SKY) peer = SkydivePeer(this, task, captureSize()).also { it.start() }
            else {
                val config=try{vault.read()}catch(_:Exception){end("הזינו מפתח חדש בהגדרות המנוע");return START_NOT_STICKY}
                external=ExternalSession(this,config).also{it.start()}
            }
            main.postDelayed({ end(getString(R.string.pill_timeout), timedOut = true) },
                transport.getLong("skydiveCallMs"))
        } catch (_: Exception) { end("Could not start screen sharing. Check app control and try again.") }
        return START_NOT_STICKY
    }

    private var bubble: MicBubble? = null

    internal fun onMicControl(x:Int,y:Int) = bubble?.covers(x,y) == true

    fun connected(voice: Boolean) {
        if (active !== this) return
        main.removeCallbacks(deadline)
        controls?.connected(false)
        if(voice && peer!=null && !direct() && (azure!=null || speaker!=null))speak("אני מקשיבה")
        val sky = peer
        if (voice && sky != null && bubble == null) {
            try {
                bubble = MicBubble(ax) { off ->
                    if (active === this) sky.muteInput(off) {
                        if (active === this) {
                            bubble?.update(off)
                            MainActivity.update(if(off) "המיקרופון מושתק · השיתוף ממשיך" else getString(R.string.listening))
                        }
                    }
                }
                bubble!!.show()
            } catch (_: Exception) {
                end("לא ניתן להציג את כפתור המיקרופון")
                return
            }
        }
        MainActivity.update(getString(if (voice) R.string.listening else R.string.working))
        observe()
        Log.i("Joyride", "Connected in ${SystemClock.elapsedRealtime()-start} ms")
    }

    private fun captureSize() = SkydiveVideo.captureSize(screen.width(), screen.height())

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::screen.isInitialized) observe()
    }

    fun observe() {
        if (active !== this) return
        val bounds = ax.getSystemService(WindowManager::class.java)!!.maximumWindowMetrics.bounds
        val resized = bounds != screen
        val next = runCatching { ax.target() }.getOrNull()
        if(target!=null && next==null)generation=-1L
        if (!resized && target == next) return
        if (resized) {
            // The gesture mapper shares this Rect. Invalidate old coordinates even
            // when the same app and focused view survive rotation.
            screen.set(bounds)
            w = 0
            h = 0
            peer?.resize(captureSize())
        }
        controls?.targetChanged(next != null)
        if(next==null || (reading && target?.id!=next.id) || ((reading || peer==null) && target?.app!=next.app)){
            readId++
            if(reading)azure?.cancel()
            reading=false
            speaker?.cancel()
        }
        if(target?.id!=next?.id || target?.app!=next?.app){readingContext.reset();windowEpoch++;azure?.reset();if(reading)azure?.cancel()}
        val enteredWaze=next?.app=="com.waze" && target?.app!="com.waze"
        target = next
        if(enteredWaze && peer!=null && !isBlocked("com.waze"))acknowledge("אני נכנסת לוייז")
        interruptInput()
    }

    internal fun touchStarted(){
        readingContext.reset()
        windowEpoch++
        azure?.reset()
        if(reading){
            readId++
            azure?.cancel()
            speaker?.cancel()
            endRead()
        }
        interruptInput()
    }
    fun interruptInput() {
        generation = if (target == null) -1L else ++serial
        gesture?.cancel()
        peer?.interrupt()
    }

    fun frame(epoch: Long, stamp: Long, width: Int, height: Int): Boolean {
        if (active !== this || epoch != generation || epoch < 0) return false
        // The encoder can still have a picture from the previous orientation queued.
        if ((width > height) != (screen.width() > screen.height())) return false
        if (w != 0 && (w != width || h != height)) {
            end("Video resolution changed")
            return false
        }
        w = width
        h = height
        if (stamp - secondStart >= 1000) {
            secondStart = stamp
            inSecond = 0
        }
        peak = maxOf(peak, ++inSecond)
        if (++count == 1) Log.i("Joyride", "First picture ${w}x$h in ${SystemClock.elapsedRealtime()-start} ms")
        return true
    }

    fun dispatch(method: String, p: JSONObject, reply: (Boolean) -> Unit) {
        val once=Once(reply)
        val done:(Boolean)->Unit=once::finish
        if (active !== this) return done(false)
        if (method == "drag" && p.optString("phase") == "cancel") {
            gesture?.cancel(p.optLong("gesture_id", -1))
            return done(true)
        }
        observe()
        val window = target ?: return done(false)
        if (!stillFocused() || p.optLong("input_window", -1) != generation || w == 0) return done(false)
        if(ReadOutput.rejectEdit(method,protectedRead(),azure?.recognizing==true))return done(false)
        if(method=="skydive_ink" && ReadOutput.skipInk(voiced() || direct(),protectedRead(),p.optString("text"),p.optBoolean("clear")))return done(true)
        // Shortcuts and typing can start an action without moving the pointer.
        if (method == "press_key" || method == "type_text") controls?.dismissGreeting()
        try {
            when (method) {
                "skydive_label" -> {tell(p.getString("text"));done(true)}
                "skydive_ink" -> done(controls?.draw(p, w, h) == true)
                "type_text" -> done(SkydiveEditor.apply(ax, window, p, p.getString("text")))
                "press_key" -> done(when (p.getString("key").lowercase()) {
                    "back","esc","escape","browser_back","browserback","alt+left" ->
                        ax.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                    "spotlight" -> {
                        val home = packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
                        val pkg = home?.activityInfo?.packageName ?: return done(false)
                        ax.startActivity(Intent(Intent.ACTION_ALL_APPS).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        true
                    }
                    else -> SkydiveEditor.apply(ax, window, p, null)
                })
                else -> gesture!!.apply(method, p, w, h, done)
            }
        } catch (_: Exception) { done(false) }
    }

    fun end(reason: String? = null, timedOut: Boolean = false, accessDenied: Boolean = false) {
        if (active !== this) return
        runCatching { gesture?.cancel() }
        current.value = null
        readId++
        reader.shutdownNow()
        bubble?.close()
        bubble=null
        ax.clearBinding()
        generation = -1
        main.removeCallbacksAndMessages(null)
        unregisterReceiver(locked)
        azure?.close();azure=null
        speaker?.close();speaker=null
        external?.close();external=null
        peer?.close()
        val pillShown = try {
            timedOut && reason != null && controls?.showEndPill(reason) == true
        } catch (e: RuntimeException) {
            Log.w("Joyride", "Could not show timeout message", e)
            false
        }
        if (!pillShown) controls?.close()
        StartWidget.refresh(this)
        if (reason == null && count > 0) StartWidget.sessionCompleted(this)
        if (accessDenied) {
            MainActivity.skydiveDenied()
            // We sent the user home for startup. Don't interrupt another app
            // if they moved on while waiting for the server.
            runCatching {
                val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                val launcher = packageManager.resolveActivity(home, 0)?.activityInfo?.packageName
                if (launcher != null && ax.target()?.app == launcher) {
                    ax.startActivity(Intent(ax, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }.onFailure { Log.w("Joyride", "Could not return to Joyride") }
        } else MainActivity.update(reason.orEmpty())
        val message = reason ?: "Session ended"
        if (reason != null && !pillShown && !accessDenied) Toast.makeText(this, reason, Toast.LENGTH_SHORT).show()
        Log.i("Joyride", "$message · $count usable frames · peak $peak in one second")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    override fun onDestroy() { end(); super.onDestroy() }
}
