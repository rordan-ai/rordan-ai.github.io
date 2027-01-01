package inc.`fun`.joyride

import android.Manifest
import inc.`fun`.joyride.skydive.SkyAudio
import android.animation.ValueAnimator
import android.app.AlertDialog
import android.app.role.RoleManager
import inc.`fun`.joyride.skydive.WakePolicy
import inc.`fun`.joyride.skydive.Engine
import inc.`fun`.joyride.skydive.KeyStoreConfig
import android.app.StatusBarManager
import android.content.*
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.Icon


import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.*
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.animation.DecelerateInterpolator
import android.widget.*
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.ComponentActivity
import androidx.browser.auth.AuthTabIntent
import androidx.browser.customtabs.CustomTabsClient
import inc.`fun`.joyride.art.*
import inc.`fun`.joyride.skydive.SkydiveForeground
import inc.`fun`.joyride.skydive.SkydiveWindows
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import java.net.UnknownHostException

class MainActivity : ComponentActivity() {
    // Only the state-checked loopback request can authenticate the user.
    private val authTab = AuthTabIntent.registerActivityResultLauncher(this) { result ->
        if (result.resultCode == AuthTabIntent.RESULT_CANCELED) cancelCallback?.invoke()
    }
    private enum class Page { WELCOME, SIGN_IN, ACCESS, HOME }
    private val vault by lazy { KeyStoreConfig(this) }
    private val engine get()=vault.selected
    private val ready get()=engine!=Engine.SKY || login.signedIn
    private fun chooseEngine() {
        if(live || pendingStart || signing)return
        dialog=engineDialog {
            setup.edit().remove("quickSky").apply()
            accessDenied=false
            awaitingLogin=false
            denialPending=false
            message=engine.title
            show(if(!ready)Page.SIGN_IN else if(setup.getBoolean("finished",false))Page.HOME else Page.ACCESS,true)
        }
    }
    private fun signOrChoose(){
        if(signing){signIn();return}
        dialog=AlertDialog.Builder(this).setTitle("איך להתחבר?").setItems(arrayOf("ChatGPT · Skydive","בחירת מנוע אחר")){_,i->
            if(i==0){vault.save(Engine.SKY,"","");signIn()}else chooseEngine()
        }.show()
    }
    private val login by lazy { ChatLogin(applicationContext) }
    private val setup by lazy { getSharedPreferences("setup", MODE_PRIVATE) }
    private val live get() = SkydiveForeground.active != null
    private val connected get() = SkydiveWindows.instance != null
    private val controls by lazy { ComponentName(this, SkydiveWindows::class.java) }
    private val accessGuide = AccessGuide.current()
    // A service can still be enabled while Android is rebinding it after an update.
    private val controlsEnabled get() = connected || isServiceEnabled(contentResolver, controls)
    private fun serviceStatus()=when{
        connected -> "שירות הנגישות מחובר"
        controlsEnabled -> "השירות מופעל · ממתין לחיבור Android"
        else -> "שירות הנגישות כבוי · הפעילו את המתג העליון"
    }
    private fun serviceInfo(){
        val hint="במסך הנגישות של Samsung בחרו Installed apps ואז "+getString(R.string.controls_name)+
            ". המתג העליון מפעיל את השירות. המתג Shortcut מציג קיצור דרך ועלול לכבות את השירות בלחיצה. קיצור הדרך אינו דרוש לשימוש ב־Start. הפעלת השירות מאפשרת צילום ופעולות בחלונות מותרים בזמן שיתוף."
        dialog=AlertDialog.Builder(this).setTitle(serviceStatus()).setMessage(hint)
            .setNegativeButton("סגירה",null).setPositiveButton("הגדרות נגישות"){_,_->
                runCatching{startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    .putExtra(":settings:fragment_args_key", controls.flattenToString()))}
            }.show()
    }
    private val controlsWait = ControlsWait()
    private val main = Handler(Looper.getMainLooper())
    private val reconnectTimeout = Runnable { refresh() }
    private val back = OnBackInvokedCallback { goBack() }
    private lateinit var container: ScrollView
    private lateinit var pages: FrameLayout
    private val current get() = pages.getChildAt(pages.childCount - 1)
    private lateinit var page: Page
    private var unwrapped = false
    private var awaitingLogin = false
    private enum class AccessStep { INTRO, GUIDE, RETRY }
    private var accessStep = AccessStep.INTRO
    private var accessDenied = false
    private var widgetStart = false
    private var quickAt=-1L
    private fun readLaunch(i:Intent):Boolean {
        quickAt=-1L
        if(i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY!=0)return false
        if(i.component?.className=="$packageName.AssistantStart"){
            quickAt=i.getLongExtra("issued",-1L)
            return true
        }
        return isWidgetStart(i)
    }
    private fun quickSetting(){
        if(setup.getBoolean("quickSky",false)){
            setup.edit().remove("quickSky").apply()
            return
        }
        dialog=AlertDialog.Builder(this).setTitle("הפעלה מיידית בכפתור הצד ובקול")
            .setMessage("כשהטלפון פתוח ו־Joy היא העוזרת הראשית, לחיצה על כפתור הצד או זיהוי מילת ההשכמה בזמן המתנה יפעילו את Joy. בהפעלה, Joy תשתף מיד מיקרופון ותמונות חלון עם ChatGPT ותוכל לפעול ללא אישור נוסף. גם אפליקציות חדשות מותרות אם לא נחסמו. לחצו על ההתראה לעצירה. כל אדם ליד המכשיר או זיהוי שגוי עלולים להתחיל שיתוף.")
            .setNegativeButton("ביטול",null)
            .setNeutralButton("אפליקציות חסומות"){_,_->editBlocks(false)}
            .setPositiveButton("אישור והפעלה"){_,_->
                if(engine==Engine.SKY && ready && !live && GuardList.save(this,GuardList.blocked(this)))
                    setup.edit().putBoolean("quickSky",true).apply()
            }.show()
    }
    private var offerWidget = false
    private var pendingStart = false
    private var popup: PopupMenu? = null
    private var dialog: AlertDialog? = null

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        container = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            setOnApplyWindowInsetsListener { v, insets ->
                val safe = insets.getInsets(WindowInsets.Type.systemBars() or
                    WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                val pad = ((windowManager.currentWindowMetrics.bounds.width() - safe.left - safe.right - dp(520)) / 2).coerceAtLeast(0)
                v.setPadding(safe.left + pad, safe.top, safe.right + pad, safe.bottom)
                insets
            }
        }
        pages = FrameLayout(this)
        container.addView(pages, MATCH_PARENT, MATCH_PARENT)
        setContentView(container)
        returnToSetup=state?.getBoolean("returnToSetup")==true
        unwrapped = state?.getBoolean("unwrapped") == true
        awaitingLogin = state?.getBoolean("awaitingLogin") ?: signing
        accessStep = state?.getString("accessStep")?.let(AccessStep::valueOf) ?: AccessStep.INTRO
        pendingStart = state?.getBoolean("pendingStart") == true
        controlsWait.deadline = state?.getLong("controlsDeadline") ?: 0L
        accessDenied = state?.getBoolean("accessDenied") == true
        widgetStart = state?.getBoolean("widgetStart") ?: readLaunch(intent)
        val saved = state?.getString("page")?.let(Page::valueOf)
        show(when {
            live -> Page.HOME
            saved != null -> saved
            !setup.getBoolean("welcomed", false) -> Page.WELCOME
            !ready -> Page.SIGN_IN
            !setup.getBoolean("finished", false) -> Page.ACCESS
            else -> Page.HOME
        })
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putBoolean("returnToSetup",returnToSetup)
        out.putString("page", page.name)
        out.putBoolean("unwrapped", (current as? WelcomeView)?.unwrapped ?: unwrapped)
        out.putBoolean("awaitingLogin", awaitingLogin)
        out.putString("accessStep", accessStep.name)
        out.putBoolean("accessDenied", accessDenied)
        out.putBoolean("widgetStart", widgetStart)
        out.putBoolean("pendingStart", pendingStart)
        out.putLong("controlsDeadline", controlsWait.deadline)
    }

    private fun show(next: Page, rebuild: Boolean = false) {
        if(next==Page.ACCESS && ready && controlsEnabled){
            setup.edit().putBoolean("finished",true).apply()
            val resume=pendingStart
            pendingStart=false
            accessStep=AccessStep.INTRO
            show(Page.HOME,true)
            if(resume)startVoice()
            return
        }
        if (::page.isInitialized && page == next && !rebuild) return
        offerWidget = false
        page = next
        val intro = (current as? WelcomeView)?.takeIf {
            next == Page.SIGN_IN && it.width > 0 && ValueAnimator.areAnimatorsEnabled()
        }
        if (intro == null) pages.removeAllViews()
        val screen = when (next) {
            Page.WELCOME -> WelcomeView(this, unwrapped) {
                unwrapped = true
                dialog=guide {
                    setup.edit().putBoolean("welcomed", true).apply()
                    show(Page.SIGN_IN)
                }
            }
            Page.SIGN_IN -> SetupView(this, false, ::goBack, ::signOrChoose) {}
            Page.ACCESS -> SetupView(this, true, ::goBack, ::enableAccess, ::skip)
            Page.HOME -> HomeView(this, {
                if (live) SkydiveForeground.active?.end() else startVoice()
            }, ::options) { browse(Uri.parse("https://discord.gg/qYBbGmwBhr")) }
        }
        pages.findViewWithTag<View>("initial-setup")?.let{pages.removeView(it)}
        if(next!=Page.HOME){
            val setupButton=Button(this).apply{
                tag="initial-setup"
                text="☰  הפעלה ראשונית"
                setOnClickListener{setupList()}
            }
            pages.addView(setupButton,0,FrameLayout.LayoutParams(MATCH_PARENT,dp(52)))
        }
        pages.addView(screen,FrameLayout.LayoutParams(MATCH_PARENT,MATCH_PARENT).apply{
            if(next!=Page.HOME)topMargin=dp(52)
        })
        if (intro != null) {
            // Cover the greeting in place. Joy stays at his final pose until the new page passes.
            intro.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            screen.setBackgroundColor(Color.BLACK)
            screen.translationX = intro.width.toFloat()
            screen.animate().translationX(0f).setDuration(300).setInterpolator(DecelerateInterpolator())
                .withEndAction { pages.removeView(intro) }.start()
        }
        container.scrollTo(0, 0)
        onBackInvokedDispatcher.unregisterOnBackInvokedCallback(back)
        if (next == Page.SIGN_IN || next == Page.ACCESS)
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, back)
        refresh()
    }

    private fun goBack() {
        when (page) {
            Page.SIGN_IN -> { unwrapped = true; show(Page.WELCOME) }
            Page.ACCESS -> {
                if (accessStep != AccessStep.INTRO && controlsEnabled) return finishSetup()
                when (accessStep) {
                    AccessStep.RETRY -> showAccessGuide()
                    AccessStep.GUIDE -> {
                        accessStep = AccessStep.INTRO
                        show(Page.ACCESS, rebuild = true)
                    }
                    AccessStep.INTRO -> if (pendingStart) skip() else show(Page.SIGN_IN)
                }
            }
            else -> Unit
        }
    }

    private fun refresh() {
        if (page == Page.HOME && denialPending && !live) {
            denialPending = false
            accessDenied = true
            widgetStart = false
            pendingStart = false
            controlsWait.deadline = 0L
            awaitingLogin = false
            signInError = null
            offerWidget = false
        }
        if (page == Page.SIGN_IN && awaitingLogin && login.signedIn) {
            awaitingLogin = false
            return show(Page.ACCESS)
        }
        if ((page == Page.ACCESS || page == Page.HOME) && !ready && !live) {
            pendingStart = false
            controlsWait.deadline = 0L
            return show(Page.SIGN_IN)
        }
        if (page == Page.ACCESS && ready && controlsEnabled) return finishSetup()
        when (val view = current) {
            is SetupView -> if (page == Page.SIGN_IN) {
                val title = "חיבור למנוע AI"
                if (finishingLogin) view.show(title, getString(R.string.sharing_notice), "Finishing sign-in…", busy = true)
                else if (signing) view.show(title, "Finish sign-in in your browser, then return here.",
                    if (browserUrl == null) "Opening sign-in…" else "Continue sign-in", busy = browserUrl == null)
                else view.show(title,
                    signInError ?: "בחרו ChatGPT, Gemini Live, Gemini, Claude, OpenRouter או Ollama",
                    "בחירת חיבור")
            } else {
                val controls = getString(R.string.controls_name)
                val title = "יש להפעיל נגישות עבור $controls"
                if (controlsEnabled) view.show(title, "You can turn off $controls in Accessibility at any time.", "Continue")
                else if (accessStep != AccessStep.INTRO)
                    view.showAccessHelp(accessStep == AccessStep.RETRY, ::openAppInfo, ::showAccessGuide, accessGuide)
                else view.show(title, getString(R.string.enable_controls, controls),
                    "Enable app access", canSkip = true)
            }
            is HomeView -> {
                if ((accessDenied || awaitingLogin) && !live) {
                    if (signing || (accessDenied && (!awaitingLogin || signInError != null))) {
                        return view.showAccount(signing, finishingLogin, browserUrl != null, signInError, ::signIn)
                    }
                    message = signInError.orEmpty()
                    awaitingLogin = false
                    accessDenied = false
                }
                if (controlsWait.deadline != 0L && visible.value === this) {
                    main.removeCallbacks(reconnectTimeout)
                    when (controlsWait.advance(SystemClock.uptimeMillis(), connected, controlsEnabled)) {
                        ControlsWait.Result.ENABLE -> return show(Page.ACCESS)
                        ControlsWait.Result.WAIT -> main.postAtTime(reconnectTimeout, controlsWait.deadline)
                        ControlsWait.Result.READY -> requestVoicePermissions()
                        ControlsWait.Result.TIMEOUT -> {
                            pendingStart = false
                            message = getString(R.string.controls_timeout)
                        }
                        ControlsWait.Result.IDLE -> Unit
                    }
                }
                if (!widgetStart && !live && !pendingStart && message.isEmpty() && visible.value === this) {
                    offerWidget = offerWidget || StartWidget.takeOffer(this, setup)
                }
                val status = if (controlsWait.deadline != 0L) getString(R.string.controls_wait) else message
                val info=when{
                    live || pendingStart -> status
                    !connected -> listOf(status,serviceStatus()).filter{it.isNotBlank()}.distinct().joinToString("\n")
                    else -> status.ifBlank{if(engine==Engine.SKY)"" else engine.title}
                }
                view.show(live, pendingStart, info, if (offerWidget) ::addWidget else null)
            }
        }
    }

    private fun browse(uri: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "A web browser is required.", Toast.LENGTH_LONG).show()
        }
    }

    private fun openSignIn(uri: Uri): Boolean {
        val browser = CustomTabsClient.getPackageName(this, null)
        if (browser != null && CustomTabsClient.isAuthTabSupported(this, browser)) {
            val tab = AuthTabIntent.Builder().build()
            tab.intent.setPackage(browser)
            try {
                tab.launch(authTab, uri, ChatLogin.RETURN_SCHEME)
                return true
            } catch (_: ActivityNotFoundException) {
                // The browser may have changed since the capability check.
            }
        }
        startActivity(Intent(Intent.ACTION_VIEW, uri))
        return false
    }

    private fun signIn() {
        val switching = page == Page.HOME
        if (!switching && login.signedIn) return show(Page.ACCESS)
        awaitingLogin = true
        if (signing) {
            try {
                browserUrl?.let { openSignIn(it) }
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, "A web browser is required.", Toast.LENGTH_LONG).show()
            }
            return
        }
        signing = true
        signInError = null
        refresh()
        val auth = login
        val app = applicationContext
        val service = Intent(app, SignInService::class.java)
        fun finishCallback() {
            if (cancelCallback == null) return
            cancelCallback = null
            browserUrl = null
            app.stopService(service)
        }
        loginScope.launch {
            val failure = runCatching {
                auth.login(switching = switching, openBrowser = { uri, cancel ->
                    withContext(Dispatchers.Main) {
                        val activity = awaitActivity()
                        activity.startForegroundService(service)
                        cancelCallback = cancel
                        browserUrl = uri
                        activity.openSignIn(uri)
                    }
                }, awaitReturn = {
                    withContext(Dispatchers.Main) {
                        finishCallback()
                        finishingLogin = true
                        visible.value?.refresh()
                        awaitActivity()
                        Unit
                    }
                })
            }.exceptionOrNull()
            withContext(Dispatchers.Main) {
                finishCallback()
                signing = false
                finishingLogin = false
                signInError = when (failure) {
                    null -> null
                    is ActivityNotFoundException -> "A web browser is required."
                    is ChatLogin.Denied -> "Sign-in didn’t complete. Try again."
                    is UnknownHostException -> "Couldn’t reach OpenAI. Check your connection and try again."
                    is TimeoutCancellationException, is java.net.SocketTimeoutException -> "Sign-in timed out. Try again."
                    is ChatLogin.ExchangeFailed -> "OpenAI couldn’t complete sign-in (HTTP ${failure.status}). Try again."
                    else -> "Sign-in didn’t finish. Check your browser and try again."
                }
                if (failure != null) android.util.Log.w("Joyride", "Sign-in failed: " + failure.javaClass.simpleName)
                visible.value?.refresh()
            }
        }
    }

    private fun showAccessGuide() {
        accessStep = AccessStep.GUIDE
        refresh()
    }

    private fun openAppInfo() {
        try {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
            accessStep = AccessStep.RETRY
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "לחצו לחיצה ארוכה על סמל Joy ובחרו App info (ⓘ).", Toast.LENGTH_LONG).show()
        }
    }

    private fun enableAccess() {
        if (controlsEnabled) return finishSetup()
        try {
            // Stock Settings scrolls to and highlights this preference. Other Settings apps can ignore it.
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .putExtra(":settings:fragment_args_key", controls.flattenToString()))
            accessStep = AccessStep.GUIDE
            val hint = if (accessGuide == AccessGuide.ANDROID) R.string.controls_hint else R.string.galaxy_hint
            Toast.makeText(this, getString(hint, getString(R.string.controls_name)),
                Toast.LENGTH_LONG).show()
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Open Accessibility in Android Settings.", Toast.LENGTH_LONG).show()
        }
    }

    private fun skip() {
        pendingStart = false
        finishSetup()
    }

    private fun finishSetup() {
        accessStep = AccessStep.INTRO
        setup.edit().putBoolean("finished", true).apply()
        val resumeStart = pendingStart
        pendingStart = false
        show(Page.HOME)
        if (resumeStart) startVoice()
    }

    private fun addWidget() {
        offerWidget = false
        refresh()
        if (!StartWidget.requestPin(this, setup)) {
            dialog = AlertDialog.Builder(this).setTitle(R.string.add_widget).setMessage(R.string.manual_widget)
                .setPositiveButton(android.R.string.ok, null).show()
        }
    }

    private fun addTile() {
        val manager = getSystemService(StatusBarManager::class.java)
        if (manager == null) {
            Toast.makeText(this, R.string.manual_tile, Toast.LENGTH_LONG).show()
            return
        }
        manager.requestAddTileService(
            ComponentName(this, StartTile::class.java),
            getString(R.string.app_name),
            Icon.createWithResource(this, R.drawable.notification_cursor),
            mainExecutor
        ) { result ->
            when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED,
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> Unit
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                    Toast.makeText(this, R.string.tile_already_added, Toast.LENGTH_SHORT).show()
                else -> Toast.makeText(this, R.string.manual_tile, Toast.LENGTH_LONG).show()
            }
        }
    }

    private var sample:HebrewSpeaker?=null
    private var clip:android.media.MediaPlayer?=null
    private var azurePreview:inc.`fun`.joyride.skydive.AzureSpeech?=null
    private fun stopSample(){
        azurePreview?.close()
        azurePreview=null
        val previous=sample
        sample=null
        runCatching { previous?.close() }
        val old=clip
        clip=null
        runCatching { old?.release() }
    }
    private fun feedbackSettings(){
        val pane=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL; layoutDirection=View.LAYOUT_DIRECTION_RTL
            setPadding(dp(20),dp(8),dp(20),dp(8))
        }
        val save=setup.edit()
        fun label(line:String)=TextView(this).apply{text=line; pane.addView(this)}
        fun choice(titles:List<String>,index:Int):RadioGroup {
            val group=RadioGroup(this)
            titles.forEach { title->group.addView(RadioButton(this).apply{id=View.generateViewId();text=title}) }
            group.check(group.getChildAt(index).id)
            pane.addView(group)
            return group
        }
        val audio=getSystemService(android.media.AudioManager::class.java)!!
        val stream=android.media.AudioManager.STREAM_MUSIC
        label("עוצמת מדיה ${audio.getStreamVolume(stream)} מתוך ${audio.getStreamMaxVolume(stream)}")
        val commit:()->Unit
        if(engine==Engine.LIVE){
            val voices=listOf("Kore","Puck","Aoede","Charon","Fenrir","Leda","Zephyr")
            label("Gemini Live · הקול יישמע רק בשיחה מחוברת")
            val voice=choice(voices,voices.indexOf(setup.getString("liveVoice","Kore")).coerceAtLeast(0))
            val mute=CheckBox(this).apply{text="השתקת התשובות";isChecked=setup.getBoolean("muteLive",false)}
            pane.addView(mute)
            commit={save.putBoolean("muteLive",mute.isChecked).putString("liveVoice",voices[voice.indexOfChild(voice.findViewById<View>(voice.checkedRadioButtonId))]).apply()}
        }else{
            val sky=engine==Engine.SKY
            label(if(sky)"ChatGPT · בחירת הקול לשיחה הבאה" else "הקראת תשובות בעברית")
            val titles=mutableListOf("קול עברי מובנה","קול Android · ייתכן עיבוד ברשת","ללא משוב קולי")
            if(sky)titles.addAll(listOf("שמע ישיר מ־Skydive","Microsoft Azure · הילה בעברית"))
            val old=if(sky)SkyAudio.preference(setup) else if(!setup.getBoolean("spoken66",false))2 else if(setup.getBoolean("ttsNetwork",false))1 else 0
            val group=choice(titles,old)
            val region=EditText(this).apply{hint="Azure Region";setText(setup.getString("azRegion",""));isSaveEnabled=false}
            val key=EditText(this).apply{hint=if(vault.hasSpeech())"מפתח שמור" else "Azure Speech Key";inputType=129;isSaveEnabled=false;importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO}
            val forget=Button(this).apply{text="מחיקת מפתח Azure";setOnClickListener{
                vault.removeSpeech();key.setText("");key.hint="Azure Speech Key"
                if(SkyAudio.preference(setup)==4)setup.edit().putInt("voice610",2).apply()
            }}
            listOf(region,key,forget).forEach{pane.addView(it)}
            fun selection()=group.indexOfChild(group.findViewById<View>(group.checkedRadioButtonId))
            val note=label("")
            val test=Button(this)
            pane.addView(test)
            fun update(){
                stopSample()
                val n=selection()
                listOf(region,key,forget).forEach{it.visibility=if(n==4)View.VISIBLE else View.GONE}
                test.visibility=if(n in 0..1 || n==4)View.VISIBLE else View.GONE
                test.isEnabled=true
                test.text=if(n==4)"בדיקת קול הילה מול Azure" else if(n==1)"בדיקת קול Android" else "השמעת דוגמה של הקול המובנה"
                note.text=when(n){
                    0->"הקראה של טקסט שמתקבל מהשירות. קול עברי של Meta לשימוש לא מסחרי."
                    1->"הדוגמה תשתמש במנוע הדיבור של הטלפון. אם אינו זמין בשיחה יופעל הקול המובנה."
                    4->"קול AI. שמירה מאשרת שליחת קטעי דיבור בשיחה לתמלול Microsoft ואת המשוב והטקסט המבוקש להקראה. ייתכן חיוב. השתמשו במפתח אישי. הבדיקה שולחת משפט לדוגמה ל־Microsoft. אם ההשמעה תיכשל בשיחה, יופעל גיבוי קולי מקומי."
                    3->"השמע מגיע רק בשיחה חיה, אם השירות מחזיר קול. אין כאן דוגמה או בחירת דובר. למשוב בעברית בחרו בקול המובנה."
                    else->"התשובות לא יושמעו. בחירה זו אינה משתיקה את המיקרופון."
                }
            }
            group.setOnCheckedChangeListener{_,_->update()}
            update()
            test.setOnClickListener{
                if(!test.isEnabled)return@setOnClickListener
                test.isEnabled=false
                note.text="טוען דוגמה…"
                fun finish(ok:Boolean){
                    stopSample()
                    test.isEnabled=true
                    note.text=if(ok)"ההשמעה הסתיימה" else "הקול שנבחר אינו זמין. נסו אפשרות אחרת."
                }
                try {
                    if(selection()==4){
                        val r=region.text.toString().trim().lowercase()
                        val k=key.text.toString().trim().ifEmpty{vault.speechKey()}
                        require(r.matches(Regex("[a-z0-9]{3,32}")) && k.matches(Regex("[a-zA-Z0-9_-]{20,256}")))
                        val preview=inc.`fun`.joyride.skydive.AzureSpeech(r,k){note.text=it}
                        azurePreview=preview
                        preview.say("שלום, אני הילה. עכשיו אפשר לשמוע את המשוב הקולי.",
                            {if(azurePreview===preview)finish(true)},
                            {if(azurePreview===preview){stopSample();test.isEnabled=true}})
                    }else if(selection()==0){
                        val player=checkNotNull(android.media.MediaPlayer.create(this,R.raw.joy_preview))
                        clip=player
                        player.setOnCompletionListener{if(clip===it)finish(true)}
                        player.setOnErrorListener{mp,_,_->if(clip===mp)finish(false);true}
                        player.start()
                    } else {
                        val sp=HebrewSpeaker(this,true,{note.text=it},false)
                        sample=sp
                        sp.init()
                        sp.say("שלום, זוהי דוגמה לקול של הטלפון"){ok->if(sample===sp)finish(ok)}
                    }
                }catch(_:Exception){finish(false)}
            }
            commit={
                val n=selection()
                if(sky && n==4){
                    runCatching{
                        val r=region.text.toString().trim().lowercase()
                        require(r.matches(Regex("[a-z0-9]{3,32}")))
                        vault.saveSpeech(key.text.toString().trim())
                        save.putString("azRegion",r).putInt("voice610",4)
                    }.onFailure{Toast.makeText(this,"בדקו מפתח ואזור. הבחירה לא נשמרה",Toast.LENGTH_LONG).show()}
                }else if(sky)save.putInt("voice610",n)
                else save.putBoolean("spoken66",n!=2).putBoolean("ttsNetwork",n==1)
                save.apply()
            }
        }
        dialog=AlertDialog.Builder(this).setTitle("משוב קולי").setView(ScrollView(this).apply{addView(pane)})
            .setPositiveButton("שמירה"){_,_->commit()}
            .setNegativeButton("ביטול",null).setOnDismissListener{stopSample()}.show()
        dialog?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private var pendingWake=false
    private fun armWake(){
        if(live || pendingStart || HeyJoy.running || visible.value!==this)return
        val missing=listOf(Manifest.permission.RECORD_AUDIO,Manifest.permission.POST_NOTIFICATIONS)
            .filter{checkSelfPermission(it)!=PackageManager.PERMISSION_GRANTED}
        if(missing.isNotEmpty()){requestPermissions(missing.toTypedArray(),641);return}
        try{startForegroundService(Intent(this,HeyJoy::class.java).putExtra("armedAt",SystemClock.elapsedRealtime()))}
        catch(_:RuntimeException){HeyJoy.message="לא ניתן להפעיל כעת את המיקרופון"}
    }
    private fun wakeSettings(){
        val role=getSystemService(RoleManager::class.java)!!
        val pane=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL;layoutDirection=View.LAYOUT_DIRECTION_RTL
            setPadding(dp(20),dp(10),dp(20),dp(8))
        }
        val info=TextView(this).apply{
            text="בחרו שם ואמרו Hey ואחריו השם. ההמתנה מקומית עד שעה, גם במסך כבוי. המיקרופון גלוי בהתראה, ללא שמירת קול. ההמתנה מתחדשת אחרי שיחה עד תום השעה המקורית. בהפעלה מיידית בטלפון פתוח הוא מתחיל שיתוף ושליטה. ייתכן שימוש מוגבר בסוללה."
            textSize=16f
        }
        pane.addView(info)
        val assistant=Button(this).apply{
            setOnClickListener{
                try{
                    if(role.isRoleAvailable(RoleManager.ROLE_ASSISTANT)&&!role.isRoleHeld(RoleManager.ROLE_ASSISTANT))
                        startActivityForResult(role.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT),642)
                    else startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
                }catch(_:Exception){runCatching{startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))}}
            }
        }
        pane.addView(assistant)
        val choose=Button(this).apply{
            setOnClickListener{
                if(HeyJoy.running)return@setOnClickListener
                val names=WakePolicy.NAMES
                AlertDialog.Builder(this@MainActivity).setTitle("שם להשכמה")
                    .setSingleChoiceItems(names.map{"Hey "+it.replaceFirstChar{ch->ch.uppercaseChar()}}.toTypedArray(),names.indexOf(HeyJoy.name(this@MainActivity))){d,i->
                        if(!HeyJoy.running)setup.edit().putString("wakeName",names[i]).apply()
                        d.dismiss()
                    }.setNegativeButton("ביטול",null).show()
            }
        }
        pane.addView(choose)
        val status=TextView(this).apply{textSize=16f}
        pane.addView(status)
        val start=Button(this).apply{
            setOnClickListener{
                if(HeyJoy.running){
                    HeyJoy.message="ההמתנה נעצרה"
                    stopService(Intent(this@MainActivity,HeyJoy::class.java))
                }else armWake()
            }
        }
        pane.addView(start)
        val tick=object:Runnable{
            override fun run(){
                assistant.text=if(role.isRoleHeld(RoleManager.ROLE_ASSISTANT))"Joy הוא העוזר הנבחר · שינוי" else "הגדרת Joy כעוזר ברירת המחדל"
                choose.isEnabled=!HeyJoy.running
                choose.text="בחירת שם · "+HeyJoy.phrase(this@MainActivity)
                status.text=HeyJoy.message+"\nשניות האזנה: "+HeyJoy.frames/16000+" · במסך כבוי: "+HeyJoy.off/16000 +
                    "\nעוצמה: ${HeyJoy.peak} · ביטויים שנקלטו: ${HeyJoy.attempts}" +
                    if(HeyJoy.running && HeyJoy.frames>80000 && !HeyJoy.heard)"\nאין אות קולי ברור. בדקו גישה למיקרופון." else ""
                start.text=if(HeyJoy.running)"עצירת המתנה" else "הפעלת המתנה לשעה"
                main.postDelayed(this,600)
            }
        }
        dialog=AlertDialog.Builder(this).setTitle("Joy ${getString(R.string.joy_build)} · השכמה קולית")
            .setView(ScrollView(this).apply{addView(pane)}).setPositiveButton("סגירה",null)
            .setOnDismissListener{main.removeCallbacks(tick)}.show()
        tick.run()
    }

    private var returnToSetup=false
    private fun setupSteps(menu:Menu){
        val role=getSystemService(RoleManager::class.java)!!
        val notices=getSystemService(android.app.NotificationManager::class.java)!!
        val channels=listOf("session","heyjoy","joyhit")
        val mic=checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED
        val notified=notices.areNotificationsEnabled() && channels.none{
            notices.getNotificationChannel(it)?.importance==android.app.NotificationManager.IMPORTANCE_NONE
        }
        val assistant=role.isRoleHeld(RoleManager.ROLE_ASSISTANT)
        val quick=setup.getBoolean("quickSky",false) && engine==Engine.SKY
        val version=getString(R.string.controls_name)
        var index=0
        fun step(name:String,status:String,help:String,action:String,run:()->Unit){
            index++
            val number=index
            val title="$number. $name"
            menu.add(Menu.NONE,index,index,if(status.isBlank())title else "$title · $status").setOnMenuItemClickListener{
                if(!live && !pendingStart && !signing){
                    dialog=AlertDialog.Builder(this).setTitle(title).setMessage(help)
                        .setNegativeButton("חזרה לשלבים"){_,_->setupList()}
                        .setPositiveButton(action){_,_->
                            if(!live && !pendingStart)runCatching{
                                returnToSetup=number==1 || number==2 || (number==6 && !assistant)
                                run()
                            }.onFailure{
                                returnToSetup=false
                                Toast.makeText(this,"המסך אינו זמין. פתחו Settings במכשיר וחפשו את שם ההגדרה.",Toast.LENGTH_LONG).show()
                            }
                        }.show()
                }
                true
            }
        }
        step("שחרור החסימה","שלוש נקודות ⋮",
            "לחצו למטה על ״פתיחת App info״ וודאו שמופיע השם ${getString(R.string.app_name)}.\n\n" +
            "1. לחצו על שלוש הנקודות ⋮ בחלק העליון של המסך.\n\n" +
            "2. בחרו ״Allow restricted settings״ (התרת הגדרות מוגבלות) כדי לשחרר את החסימה. אשרו רק אם אתם סומכים על מקור ההתקנה.\n\n" +
            "3. חזרו ל־Joy והמשיכו לשלב 2, ״נגישות״.\n\n" +
            "לא רואים את שלוש הנקודות או את האפשרות? המשיכו לשלב 2. אם Android חוסם את הפעלת הנגישות, חזרו לשלב הזה.",
            "פתיחת App info"){openAppInfo()}
        step("נגישות",if(connected)"מחוברת" else if(controlsEnabled)"ממתינה לחיבור" else "כבויה",
            "ב־Accessibility פתחו Installed apps ובחרו $version. הפעילו את המתג הראשי של השירות ואשרו רק אם אתם מסכימים לצפייה בחלון ולשליטה בו. המתג Shortcut הוא קיצור דרך בלבד. אם השירות כבר פועל, השאירו אותו פעיל.",
            "פתיחת Accessibility"){
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).putExtra(":settings:fragment_args_key",controls.flattenToString()))
        }
        step("מיקרופון והתראות",if(mic && notified)"מאושרים" else "לבדיקה",
            "ב־Permissions בחרו Microphone ואפשרו בזמן שימוש. ב־Notifications אפשרו התראות לשיחה ולהשכמה. הן מציגות כשהמיקרופון פועל ומאפשרות לעצור אותו. אישור כאן אינו מתחיל האזנה.",
            if(mic && !notified)"פתיחת התראות" else "בדיקת הרשאות"){
            val missing=listOf(Manifest.permission.RECORD_AUDIO,Manifest.permission.POST_NOTIFICATIONS)
                .filter{checkSelfPermission(it)!=PackageManager.PERMISSION_GRANTED}
            if(missing.isNotEmpty())requestPermissions(missing.toTypedArray(),647)
            else if(!notified)startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,packageName))
            else openAppInfo()
        }
        step("חיבור למנוע",if(engine==Engine.SKY && login.signedIn)"ChatGPT מחובר" else engine.title,
            "להפעלה מיידית בחרו ChatGPT · Skydive והתחברו לחשבון. אם החשבון כבר מחובר אין צורך להתחבר מחדש.",
            if(engine==Engine.SKY && login.signedIn)"חזרה לשלבים" else "בחירת חיבור"){
            if(engine==Engine.SKY && login.signedIn)setupList()
            else if(page==Page.WELCOME){unwrapped=true;dialog=guide{setup.edit().putBoolean("welcomed",true).apply();show(Page.SIGN_IN)}}
            else if(page==Page.SIGN_IN)signOrChoose() else chooseEngine()
        }
        step("אפליקציות חסומות","${GuardList.blocked(this).size}",
            "סמנו יישומים שאין לשתף או להפעיל. שאר היישומים הרגילים זמינים לעוזרת, כולל יישומים חדשים. לחצו על שמירה גם אם הרשימה ריקה.",
            "בחירת יישומים"){editBlocks(false)}
        step("עוזר ברירת מחדל",if(assistant)"Joy נבחרה" else "לבחירה",
            "בחרו $version תחת Digital assistant app. בסמסונג בדקו גם ב־Settings › Advanced features › Side button שהלחיצה הארוכה מפעילה את העוזר הדיגיטלי. אם הכפתור כבר עובד, אין צורך לשנותו.",
            if(assistant)"חזרה לשלבים" else "בחירת עוזר"){
            if(assistant)setupList()
            else if(role.isRoleAvailable(RoleManager.ROLE_ASSISTANT))startActivityForResult(role.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT),642)
            else startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
        }
        step("משוב קולי",if(engine==Engine.SKY && SkyAudio.preference(setup)==4)"Azure נבחר" else "בחירת קול",
            "אפשר לבחור קול מובנה. לשימוש בהילה בחרו Microsoft Azure, הזינו קוד אזור של משאב הדיבור ומפתח אישי, לחצו על בדיקת קול ושמרו. הבדיקה שולחת משפט לדוגמה בלבד. בזמן שימוש נשלחים לשירות גם דיבור וטקסט להקראה.",
            "הגדרת קול"){feedbackSettings()}
        step("הפעלה מיידית",if(quick)"פעילה" else "לבחירה",
            "אפשרות לבחירתכם. במכשיר פתוח, הפעלת העוזר בכפתור או במילת השכמה תתחיל מיד שיתוף מיקרופון ותמונות חלון עם ChatGPT ושליטה ביישומים מותרים. גם קול של אדם אחר עלול להפעיל את העוזר. אפשר לכבות בתפריט הראשי.",
            if(quick)"חזרה לשלבים" else "הגדרת הפעלה מיידית"){
            if(quick)setupList() else if(engine==Engine.SKY && ready)quickSetting()
            else Toast.makeText(this,"השלימו חיבור ל־ChatGPT בשלב 4",Toast.LENGTH_LONG).show()
        }
        step("השכמה קולית",if(HeyJoy.running)"המתנה פעילה" else "לבחירה",
            "בחרו שם ולחצו על הפעלת המתנה לשעה. חכו לחיווי מוכן, עברו למסך הבית ואמרו Hey Joy אם בחרתם Joy. ההמתנה חוזרת אחרי שיחה עד תום השעה. במקרה של הפסקות ברקע, בדקו ב־App info את Battery. המתנה ממושכת עלולה להגדיל צריכת סוללה.",
            "הגדרת השכמה"){wakeSettings()}
    }
    private fun setupList(){
        if(live || pendingStart || signing || isFinishing || isDestroyed)return
        val menu=PopupMenu(this,container).menu
        setupSteps(menu)
        dialog=AlertDialog.Builder(this).setTitle("הפעלה ראשונית")
            .setItems(Array(menu.size()){menu.getItem(it).title}){_,i->menu.performIdentifierAction(i+1,0)}
            .setNegativeButton("סגירה",null).show()
    }

    private fun options(anchor: View) {
        if (live || pendingStart || signing || popup != null) return
        val options = PopupMenu(this, anchor, Gravity.END, 0, R.style.InstantPopupMenu)
        setupSteps(options.menu.addSubMenu("הפעלה ראשונית"))
        options.menu.add("אפליקציות חסומות · ${GuardList.blocked(this).size}").setOnMenuItemClickListener{editBlocks(false);true}
        if(engine==Engine.SKY)options.menu.add("הפעלה מיידית בכפתור הצד ובקול").apply{
            isCheckable=true
            isChecked=setup.getBoolean("quickSky",false)
            setOnMenuItemClickListener{quickSetting();true}
        }
        options.menu.add("מדריך התקנה והפעלה").setOnMenuItemClickListener{dialog=guide();true}
        options.menu.add("מנוע AI · ${engine.title}").setOnMenuItemClickListener{chooseEngine();true}
        options.menu.add(serviceStatus()).setOnMenuItemClickListener{serviceInfo();true}
        options.menu.add("משוב קולי").setOnMenuItemClickListener{feedbackSettings();true}
        options.menu.add(if(HeyJoy.running) "עצירת האזנה ברקע" else "הפעלת Hey Joy ברקע לשעה").setOnMenuItemClickListener {
            if(HeyJoy.running) {
                HeyJoy.message="ההמתנה נעצרה"
                stopService(Intent(this,HeyJoy::class.java))
            } else {
                val role=getSystemService(RoleManager::class.java)!!
                val via=if(role.isRoleHeld(RoleManager.ROLE_ASSISTANT))
                    "לאחר זיהוי ייפתח העוזר." else "לאחר זיהוי לחצו על ההתראה. לפתיחה אוטומטית הגדירו את Joy כעוזר ברירת המחדל."
                dialog=AlertDialog.Builder(this).setTitle("Hey Joy · האזנה ברקע")
                    .setMessage("המיקרופון יאזין מקומית עד שעה גם מחוץ לאפליקציה. אחרי שיחה ההמתנה תתחדש עד סוף השעה המקורית. האזנה זו תחליף את שם ההשכמה ל־Joy. לעצירה לחצו על ההתראה. $via הפעלה מיידית בטלפון פתוח מתחילה שיתוף ושליטה ללא לחיצה. בטלפון נעול נדרשת פתיחת נעילה.")
                    .setNegativeButton("ביטול",null)
                    .setPositiveButton("הפעלת האזנה"){_,_->
                        if(!HeyJoy.running && !live){
                            setup.edit().putString("wakeName","joy").apply()
                            armWake()
                        }
                    }.show()
            }
            true
        }
        options.menu.add("השכמה קולית ועוזר").setOnMenuItemClickListener{wakeSettings();true}
        options.menu.add(R.string.add_widget).setOnMenuItemClickListener {
            addWidget()
            true
        }
        options.menu.add(R.string.add_tile).setOnMenuItemClickListener {
            addTile()
            true
        }
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            options.menu.add(R.string.replay_setup).setOnMenuItemClickListener {
                unwrapped = false
                show(Page.WELCOME)
                true
            }
        }
        if (engine==Engine.SKY && !accessDenied) options.menu.add(R.string.switch_account).setOnMenuItemClickListener {
            setup.edit().remove("quickSky").apply()
            signIn()
            true
        }
        if(engine==Engine.SKY) options.menu.add(R.string.sign_out).setOnMenuItemClickListener {
            accessDenied = false
            awaitingLogin = false
            setup.edit().remove("quickSky").apply()
            login.signOut()
            setup.edit().remove("finished").apply()
            message = ""
            show(Page.SIGN_IN)
            true
        }
        options.setOnDismissListener { popup = null }
        popup = options
        options.show()
    }

    private fun startVoice() {
        if (page != Page.HOME || accessDenied || signing || live || pendingStart) return
        offerWidget = false
        message = ""
        if (!ready) return show(Page.SIGN_IN)
        if(engine.cloud && !vault.has(engine)){chooseEngine();return}
        pendingStart = true
        controlsWait.begin(SystemClock.uptimeMillis())
        refresh()
    }

    private fun requestVoicePermissions() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), MICROPHONE)
        else share()
    }

    private var authorizedPending=false
    private fun share(){
        pendingStart=false
        if(visible.value!==this || live || !ready || !connected)return

        val issued=quickAt
        quickAt=-1L
        if(issued>=0 && SystemClock.elapsedRealtime()-issued in 0L..3000L &&
            engine==Engine.SKY && setup.getBoolean("quickSky",false) && GuardList.reviewed(this) &&
            getSystemService(android.app.KeyguardManager::class.java)?.isKeyguardLocked==false &&
            getSystemService(android.app.NotificationManager::class.java)?.areNotificationsEnabled()==true &&
            getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_ASSISTANT)==true){
            if(runCatching{startForegroundService(Intent(this,SkydiveForeground::class.java)
                .putExtra("task","").putExtra("engine",engine.name))}.isSuccess)return
        }
        val n=GuardList.blocked(this).size
        val chosen=engine
        val disclosure=when(chosen){
            Engine.SKY->"המיקרופון ותמונות החלון הפעיל יישלחו ל־ChatGPT דרך האינטרנט."
            Engine.LIVE->"שמע רציף ותמונות של החלון הפעיל יישלחו ל־Google. ייתכנו חיובי API. "+if(setup.getBoolean("muteLive",false))"השמע מושתק." else "תשובות יישמעו בקול."
            else->"Android יתמלל פקודות ועשוי לשלוח שמע לרשת. התמליל ותמונות החלון הפעיל יועברו אל ${chosen.title}."+
                (if(chosen.cloud)" ייתכן חיוב נפרד לכל שלב." else " ודאו שרק שרת מהימן פועל בכתובת המקומית.")
        }
        dialog=AlertDialog.Builder(this).setTitle("Joy ${getString(R.string.joy_build)} · ${chosen.title}")
            .setMessage("ברירת המחדל היא גישה לכל האפליקציות הרגילות, כולל חדשות. חסומות כרגע $n. אפשר לחסום בכל עת מחוץ לשיחה. $disclosure אפשר ללחוץ, להקליד ולבצע פעולות ללא אישור נוסף. תוכן שמוצג באפליקציה אחרת, למשל במסך הבית, עשוי להיחשף. לעצירה לחצו על ההתראה או חזרו ל־Joyride.")
            .setNegativeButton("ביטול"){_,_->refresh()}
            .setNeutralButton("רשימת חסימה"){_,_->editBlocks(true)}
            .setPositiveButton("שיתוף והתחלה"){_,_->
                if(visible.value===this && connected && ready && chosen==engine && !live &&
                    (GuardList.reviewed(this) || GuardList.save(this,GuardList.blocked(this)))){
                    startForegroundService(Intent(this,SkydiveForeground::class.java).putExtra("task","").putExtra("engine",chosen.name))
                }
            }.setOnCancelListener{refresh()}.show()
    }

    private fun editBlocks(startAfter:Boolean){
        if(live || isFinishing)return
        val picker=BlockPicker(this)
        dialog=AlertDialog.Builder(this)
            .setTitle("Joy ${getString(R.string.joy_build)} · אפליקציות חסומות")
            .setView(picker)
            .setOnDismissListener{picker.close()}
            .setNegativeButton("ביטול"){_,_->refresh()}
            .setPositiveButton("שמירה"){_,_->
                if(!live && GuardList.save(this,picker.selected)){
                    if(startAfter)share() else refresh()
                }else Toast.makeText(this,"השמירה נכשלה",Toast.LENGTH_LONG).show()
            }.setOnCancelListener{refresh()}.show()
        dialog?.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
    }

    override fun onRequestPermissionsResult(code: Int, names: Array<String>, grants: IntArray) {
        super.onRequestPermissionsResult(code, names, grants)
        if(code==647){
            if(grants.isEmpty() || grants.any{it!=PackageManager.PERMISSION_GRANTED})
                Toast.makeText(this,"להשלמת ההרשאות פתחו App info ואז Permissions או Notifications",Toast.LENGTH_LONG).show()
            setupList()
            return
        }
        if(code==641){
            if(grants.isNotEmpty()&&grants.all{it==PackageManager.PERMISSION_GRANTED}){
                if(visible.value===this)armWake() else pendingWake=true
            }else HeyJoy.message="נדרשים אישורי מיקרופון והתראות"
            return
        }
        if (code != MICROPHONE || !pendingStart) return
        if (grants.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            if(visible.value===this)share() else authorizedPending=true
        }
        else {
            pendingStart = false
            message = "Allow microphone access to start a voice session."
            refresh()
        }
    }

    // Only the private widget alias may request Start. Recents and ordinary launches just open the UI.
    private fun isWidgetStart(source: Intent) = source.component?.className == "$packageName.WidgetStart" &&
        source.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        widgetStart = readLaunch(intent)
    }

    override fun onResume() {
        super.onResume()
        visible.value = this
        if(returnToSetup){
            returnToSetup=false
            main.post{if(visible.value===this && !widgetStart)setupList()}
        }
        if(pendingWake){pendingWake=false;armWake()}
        if(authorizedPending){authorizedPending=false;share()}
        refresh()
        if (widgetStart) {
            widgetStart = false
            if (page == Page.HOME && !live && !pendingStart) {
                dialog?.dismiss()
                startVoice()
            }
        }
    }

    override fun onPause() {
        quickAt=-1L
        if(sample!=null || clip!=null)dialog?.dismiss()
        main.removeCallbacks(reconnectTimeout)
        popup?.dismiss()
        offerWidget = false
        visible.compareAndSet(this, null)
        super.onPause()
    }

    override fun onDestroy() {
        dialog?.dismiss()
        super.onDestroy()
    }

    companion object {
        internal fun isServiceEnabled(resolver: ContentResolver, service: ComponentName): Boolean {
            val enabled = Settings.Secure.getString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            return enabled?.split(':')?.any { ComponentName.unflattenFromString(it) == service } == true
        }

        private const val MICROPHONE = 1
        private const val SCREEN = 2
        private val visible = MutableStateFlow<MainActivity?>(null)
        private val loginScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineName("ChatGPT sign-in"))
        private const val RETURN_TIMEOUT_MS = 180_000L
        private suspend fun awaitActivity() = withTimeout(RETURN_TIMEOUT_MS) { visible.filterNotNull().first() }

        private var finishingLogin = false
        private var signing = false
        private var browserUrl: Uri? = null
        private var cancelCallback: (() -> Unit)? = null
        private var signInError: String? = null
        private var message = ""
        private var denialPending = false

        internal fun skydiveDenied() {
            denialPending = true
            update("")
        }

        fun update(text: String? = null) {
            if (text != null) message = text
            visible.value?.refresh()
        }
    }
}

