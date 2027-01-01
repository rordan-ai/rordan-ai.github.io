package inc.`fun`.joyride.skydive

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.Surface
import org.webrtc.CapturerObserver
import org.webrtc.SurfaceTextureHelper

/** Never sample the full display. One outstanding frame bound to a specific window and epoch. */
internal class WindowFeed(private val owner:SkydiveForeground,private val texture:SurfaceTextureHelper,
    private val sink:CapturerObserver, initial:Pair<Int,Int>,private val live:()->Boolean){
    private val ui=Handler(Looper.getMainLooper())
    private val surface=Surface(texture.surfaceTexture)
    @Volatile private var size=initial
    @Volatile private var epoch=-1L
    @Volatile private var closed=false
    private var failures=0
    private val gate=CaptureGate()
    private fun now()=android.os.SystemClock.elapsedRealtime()
    private val poll=object:Runnable{
        override fun run(){
            if(closed||!live())return
            ui.postDelayed(this,450L)
            when(gate.poll(now())){
                CaptureGate.Result.WAIT -> return
                CaptureGate.Result.STOP -> {owner.end("תצוגת החלון נתקעה. יש לפתוח שיחה חדשה");return}
                CaptureGate.Result.RETRY -> {failed();return}
                CaptureGate.Result.READY -> Unit
            }
            val window=owner.currentWindow()?:return
            val token=owner.generation
            if(token<0)return
            val ticket=gate.begin(now())
            try{
                owner.windowService().takeScreenshotOfWindow(window,owner.mainExecutor,
                    object:AccessibilityService.TakeScreenshotCallback{
                        override fun onFailure(errorCode:Int){if(gate.accepts(ticket)){gate.finish(ticket);failed()}}
                        override fun onSuccess(result:AccessibilityService.ScreenshotResult){
                            val buffer=result.hardwareBuffer
                            try{
                                if(!gate.accepts(ticket))return
                                if(!valid(window,token)){gate.finish(ticket);return}
                                val bitmap=Bitmap.wrapHardwareBuffer(buffer,result.colorSpace) ?: error("No image")
                                val dims=size
                                val canvas=surface.lockHardwareCanvas()
                                gate.posted(ticket,now())
                                epoch=-1
                                try{
                                    canvas.drawColor(Color.BLACK)
                                    val dest=owner.imageRect(bitmap.width,bitmap.height,dims.first,dims.second)
                                    canvas.drawBitmap(bitmap,null,dest,null)
                                    if(valid(window,token))epoch=token
                                }finally{surface.unlockCanvasAndPost(canvas)}
                                failures=0
                            }catch(_:Exception){if(gate.accepts(ticket))gate.finish(ticket);failed()}
                            finally{buffer.close()}
                        }
                    })
            }catch(_:Exception){if(gate.accepts(ticket))gate.finish(ticket);failed()}
        }
    }
    private fun valid(id:Int,token:Long)=!closed && live() && owner.currentWindow()==id && owner.generation==token
    private fun failed(){if(!closed&&live()&&++failures>=5)owner.end("שיתוף החלון לא זמין")}
    fun resize(next:Pair<Int,Int>){size=next;texture.setTextureSize(next.first,next.second)}
    fun start(){
        resize(size)
        sink.onCapturerStarted(true)
        texture.startListening{frame->
            val tag=epoch
            if(tag>=0 && !closed && live() && owner.generation==tag)sink.onFrameCaptured(frame)
            ui.post{gate.finish(gate.ticket)}
        }
        ui.post(poll)
    }
    fun dispose(){
        closed=true
        ui.removeCallbacksAndMessages(null)
        texture.stopListening()
        sink.onCapturerStopped()
        surface.release()
    }
}
