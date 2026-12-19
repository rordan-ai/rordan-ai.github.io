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
    private var waiting=false
    private val poll=object:Runnable{
        override fun run(){
            if(closed||!live())return
            ui.postDelayed(this,450L)
            if(waiting)return
            val window=owner.currentWindow()?:return
            val token=owner.generation
            if(token<0)return
            waiting=true
            try{
                owner.windowService().takeScreenshotOfWindow(window,owner.mainExecutor,
                    object:AccessibilityService.TakeScreenshotCallback{
                        override fun onFailure(errorCode:Int){waiting=false;failed()}
                        override fun onSuccess(result:AccessibilityService.ScreenshotResult){
                            val buffer=result.hardwareBuffer
                            try{
                                if(!valid(window,token)){waiting=false;return}
                                val bitmap=Bitmap.wrapHardwareBuffer(buffer,result.colorSpace) ?: error("No image")
                                val dims=size
                                val canvas=surface.lockHardwareCanvas()
                                epoch=-1
                                try{
                                    canvas.drawColor(Color.BLACK)
                                    canvas.drawBitmap(bitmap,null,Rect(0,0,dims.first,dims.second),null)
                                    if(valid(window,token))epoch=token
                                }finally{surface.unlockCanvasAndPost(canvas)}
                                failures=0
                            }catch(_:Exception){waiting=false;failed()}
                            finally{buffer.close()}
                        }
                    })
            }catch(_:Exception){waiting=false;failed()}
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
            ui.post{waiting=false}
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
