package inc.`fun`.joyride.skydive

import android.graphics.*
import android.view.*
import android.view.WindowManager.LayoutParams
import android.widget.Button
import kotlin.math.*

/** Lives only for the connected call. No global overlay permission. */
internal class MicBubble(private val service: SkydiveWindows, val readScreen: () -> Unit, val toggle: (Boolean) -> Unit) {
    private val wm = service.getSystemService(WindowManager::class.java)!!
    private val d = service.resources.displayMetrics.density
    private val size = (56*d).roundToInt()
    private val params = LayoutParams(size, size, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCH_MODAL or
        LayoutParams.FLAG_SECURE, PixelFormat.TRANSLUCENT).apply {
        gravity = Gravity.TOP or Gravity.LEFT
        x = (12*d).toInt()
        y = wm.currentWindowMetrics.bounds.height()/3
    }
    private var muted = false
    private var pending = false
    private val button = object : Button(service) {
        private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 2.6f
        }
        override fun onDraw(c: Canvas) {
            c.save()
            c.scale(width/56f,height/56f)
            val bg = if(pending) 0xff605c55.toInt() else if(muted) 0xffb42333.toInt() else 0xff006951.toInt()
            pen.style = Paint.Style.FILL
            pen.color = bg
            c.drawCircle(28f,28f,27f,pen)
            pen.color = Color.WHITE
            c.drawRoundRect(22f,11f,34f,32f,6f,6f,pen)
            pen.style = Paint.Style.STROKE
            c.drawArc(17f,14f,39f,37f,0f,180f,false,pen)
            c.drawLine(28f,37f,28f,44f,pen)
            c.drawLine(23f,44f,33f,44f,pen)
            if (muted) {
                pen.color = bg
                c.drawLine(14f,11f,44f,41f,pen)
                pen.color = Color.WHITE
                c.drawLine(13f,13f,43f,43f,pen)
            }
            c.restore()
        }
    }
    fun update(off:Boolean) {
        muted = off
        pending = false
        button.contentDescription = if(off) "המיקרופון מושתק. לחיצה להפעלה" else "המיקרופון פעיל. לחיצה להשתקה"
        button.invalidate()
    }
    fun show() {
        button.background = null
        button.setPadding(0,0,0,0)
        button.setOnClickListener {
            if (!pending) {
                pending = true
                button.invalidate()
                toggle(!muted)
            }
        }
        val slop = ViewConfiguration.get(service).scaledTouchSlop
        var sx = 0f
        var sy = 0f
        var left = 0
        var top = 0
        var drag = false
        button.setOnTouchListener { view, e ->
            when(e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sx=e.rawX; sy=e.rawY; left=params.x; top=params.y; drag=false
                }
                MotionEvent.ACTION_POINTER_DOWN -> drag=true
                MotionEvent.ACTION_MOVE -> {
                    val dx=e.rawX-sx
                    val dy=e.rawY-sy
                    if(hypot(dx,dy)>slop) drag=true
                    if(drag && view.isAttachedToWindow) {
                        val bounds=wm.currentWindowMetrics.bounds
                        params.x=(left+dx.roundToInt()).coerceIn(0,max(0,bounds.width()-size))
                        params.y=(top+dy.roundToInt()).coerceIn(0,max(0,bounds.height()-size))
                        wm.updateViewLayout(view,params)
                    }
                }
                MotionEvent.ACTION_UP -> if(!drag) {
                    if(e.eventTime-e.downTime>=ViewConfiguration.getLongPressTimeout())readScreen()
                    else view.performClick()
                }
            }
            true
        }
        update(false)
        wm.addView(button,params)
    }
    fun covers(x:Int,y:Int):Boolean {
        if(!button.isAttachedToWindow) return true
        val loc=IntArray(2)
        button.getLocationOnScreen(loc)
        return x in (loc[0]-2)..(loc[0]+size+2) && y in (loc[1]-2)..(loc[1]+size+2)
    }
    fun close() {
        if(button.parent!=null) runCatching { wm.removeViewImmediate(button) }
    }
}
