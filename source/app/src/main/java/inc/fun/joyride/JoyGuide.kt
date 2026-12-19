package inc.`fun`.joyride

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.Gravity
import android.widget.*

internal fun Activity.guide(next: (() -> Unit)? = null): AlertDialog {
    val ctx=this
    val unit=resources.displayMetrics.density
    fun pad(n:Int)=(unit*n).toInt()
    val chapters=assets.open("joy-guide.txt").bufferedReader().use { it.readText() }.trim().split("\n\n")
    val list=LinearLayout(ctx).apply {
        orientation=LinearLayout.VERTICAL
        layoutDirection=View.LAYOUT_DIRECTION_RTL
        setPadding(pad(20),pad(12),pad(20),pad(12))
    }
    for (english in listOf(false,true)) {
        val name=if(english) "joy_tutorial_en" else "joy_tutorial"
        if(resources.getIdentifier(name,"raw",packageName)==0) continue
        list.addView(Button(ctx).apply{
            isAllCaps=false
            text=if(english) "English video · Choose a chapter" else "סרטון בעברית · בחירת פרק"
            setOnClickListener {
                val titles=if(english) arrayOf("Installation","Sign in","Permissions","Accessibility","Block apps","Voice session and stop")
                    else arrayOf("התקנה בטוחה","כניסה ראשונה","הרשאות ומיקרופון","שירות הנגישות","חסימת אפליקציות","שיחה ועצירה")
                AlertDialog.Builder(ctx).setTitle(if(english)"Play from chapter" else "התחלת צפייה מפרק")
                    .setItems(titles){_,index->
                        startActivity(Intent(ctx,JoyTutorial::class.java).putExtra("english",english).putExtra("chapter",index))
                    }.show()
            }
        })
    }
    list.addView(Button(ctx).apply {
        isAllCaps=false
        text="English setup guide"
        setOnClickListener {
            val info=TextView(ctx).apply {
                text=ctx.assets.open("joy-guide-en.txt").bufferedReader().use { it.readText() }
                textDirection=View.TEXT_DIRECTION_LTR
                textSize=16f
                setPadding(pad(18),pad(12),pad(18),pad(12))
                setTextIsSelectable(true)
            }
            AlertDialog.Builder(ctx).setTitle("Joy for Android").setView(ScrollView(ctx).apply { addView(info) })
                .setPositiveButton("Close",null).show()
        }
    })
    for(section in chapters.drop(1)){
        val title=section.substringBefore('\n')
        val body=TextView(ctx).apply{
            text=section.substringAfter('\n')
            textSize=16f
            textDirection=View.TEXT_DIRECTION_RTL
            setLineSpacing(pad(3).toFloat(),1f)
            setPadding(0,pad(4),0,pad(12))
            setTextIsSelectable(true)
            visibility=View.GONE
        }
        list.addView(Button(ctx).apply{
            isAllCaps=false
            gravity=Gravity.START or Gravity.CENTER_VERTICAL
            textDirection=View.TEXT_DIRECTION_RTL
            text="＋  "+title
            setOnClickListener {
                val open=body.visibility!=View.VISIBLE
                body.visibility=if(open)View.VISIBLE else View.GONE
                text=(if(open)"−  " else "＋  ")+title
            }
        })
        list.addView(body)
        if(title.startsWith("מה משותף"))(list.getChildAt(list.childCount-2) as Button).performClick()
    }
    return AlertDialog.Builder(ctx).setTitle("מדריך התקנה והפעלה")
        .setView(ScrollView(ctx).apply{addView(list)})
        .setPositiveButton(if(next==null)"סגירה" else "המשך"){_,_->next?.invoke()}.show()
}

class JoyTutorial:Activity(){
    private lateinit var movie:VideoView
    private var pos=0
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        val english=intent.getBooleanExtra("english",false)
        val starts=if(english) intArrayOf(0,18600,28000,50950,68850,86000) else intArrayOf(0,25000,38650,68800,93500,118000)
        val id=resources.getIdentifier(if(english)"joy_tutorial_en" else "joy_tutorial","raw",packageName)
        if(id==0){finish();return}
        pos=state?.getInt("position")?:starts.getOrElse(intent.getIntExtra("chapter",0)){0}
        movie=VideoView(this)
        val panel=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL
            gravity=Gravity.CENTER
            setBackgroundColor(Color.BLACK)
            addView(FrameLayout(this@JoyTutorial).apply { addView(movie,FrameLayout.LayoutParams(-1,-1,Gravity.CENTER)) },LinearLayout.LayoutParams(-1,0,1f))
            addView(Button(this@JoyTutorial).apply{
                text=if(english)"Back to guide" else "חזרה למדריך"
                setOnClickListener{finish()}
            },LinearLayout.LayoutParams(-1,-2))
            setOnApplyWindowInsetsListener{v,insets->
                val safe=insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
                v.setPadding(safe.left,safe.top,safe.right,safe.bottom)
                insets
            }
        }
        setContentView(panel)
        movie.setMediaController(MediaController(this))
        movie.setOnErrorListener{_,_,_->
            Toast.makeText(this,"לא ניתן לנגן את הסרטון במכשיר זה",Toast.LENGTH_LONG).show()
            finish();true
        }
        movie.setOnPreparedListener { if(pos>0)movie.seekTo(pos);movie.start() }
        movie.setVideoURI(android.net.Uri.parse("android.resource://$packageName/$id"))

    }
    override fun onPause(){
        if(::movie.isInitialized){pos=movie.currentPosition;movie.pause()}
        super.onPause()
    }
    override fun onSaveInstanceState(state:Bundle){state.putInt("position",pos);super.onSaveInstanceState(state)}
    override fun onDestroy(){if(::movie.isInitialized)movie.stopPlayback();super.onDestroy()}
}
