package com.c1drive.dashboard

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.View
import android.graphics.RadialGradient
import android.graphics.Shader
import java.util.concurrent.Executors
import kotlin.math.*


// Only the latest drag position is queued. No rendering loop while idle.
class CarView(context: android.content.Context) : View(context) {
    companion object {
        private val worker = Executors.newSingleThreadExecutor()
        private var renderer: Rasterizer? = null
        private data class Key(val pose:Pose,val width:Int,val height:Int,val dragging:Boolean)
        private data class Frame(val key:Key,val body:Bitmap)
        private var cached: Frame? = null
    }
    private var pose: Pose? = null
    private var frame: Frame? = null
    internal val displayedPose get()=frame?.key?.pose
    private var busy = false
    private var dragging = false
    private val filter = Paint(Paint.FILTER_BITMAP_FLAG)
    internal var onFrameReady:(()->Unit)?=null
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 }

    fun request(next: Pose, moving:Boolean=false) {
        dragging=moving
        pose = next
        render()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = render()
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        render()
    }

    private fun Rasterizer.bitmap(state:Pose,w:Int,h:Int):Bitmap =
        Bitmap.createBitmap(draw(state,w,h),w,h,Bitmap.Config.ARGB_8888)

    private fun render() {
        val state = pose ?: return
        val w = width
        val h = height
        if (busy || w < 1 || h < 1 || !isAttachedToWindow) return
        val key=Key(state,w,h,dragging)
        cached?.takeIf{it.key==key}?.let{frame=it;invalidate();onFrameReady?.invoke();return}
        busy = true
        val assets=context.applicationContext.assets
        worker.execute {
            val engine = renderer ?: Rasterizer{assets.open(it)}.also { renderer = it }
            val scale=min(1f,(if(key.dragging)480f else 544f)/max(w,h))
            val rw=max(1,(w*scale).roundToInt())
            val rh=max(1,(h*scale).roundToInt())
            val image=if(key.dragging)engine.bitmap(state,rw,rh) else {
                val large=engine.bitmap(state,2*rw,2*rh)
                Bitmap.createScaledBitmap(large,rw,rh,true).also{large.recycle()}
            }
            val next=Frame(key,image)
            post {
                busy = false
                // A preset change can overtake a slow render. Keep drag previews flowing,
                // but never publish a superseded camera frame after a preset tap.
                if (!isAttachedToWindow) return@post
                if ((!dragging && (state != pose || key.dragging)) || w != width || h != height) {
                    render()
                    return@post
                }
                cached = next
                frame = next
                onFrameReady?.invoke()
                invalidate()
                if (state != pose || w != width || h != height || key.dragging!=dragging) render()
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        val shown = frame ?: return
        val bitmap = shown.body
        val pose = shown.key.pose
        canvas.scale(-1f,1f,width/2f,0f)
        val k=pose.projection(width,height)
        val ground=height*.5f+k*.69f*cos(pose.pitch)
        canvas.save()
        canvas.translate(width*.5f,ground)
        canvas.scale(k,k*max(.075f,sin(pose.pitch)))
        canvas.rotate(Math.toDegrees(pose.yaw.toDouble()).toFloat())
        fun contact(x:Float,z:Float,rx:Float,rz:Float,opacity:Int){
            canvas.save()
            canvas.translate(x,z)
            canvas.scale(rx,rz)
            shadow.shader=RadialGradient(0f,0f,1f,intArrayOf(0xff070b12.toInt(),0x99070b12.toInt(),0x00070b12),
                floatArrayOf(0f,.59f,1f),Shader.TileMode.CLAMP)
            shadow.alpha=opacity
            canvas.drawCircle(0f,0f,1f,shadow)
            canvas.restore()
        }
        contact(0f,0f,2.1f,1.14f,126)
        contact(-.1f,0f,1.82f,.9f,160)
        for(side in intArrayOf(-1,1)){
            contact(-1.317f,.697f*side,.36f,.25f,205)
            contact(1.104f,.697f*side,.36f,.25f,205)
        }
        canvas.restore()
        canvas.drawBitmap(bitmap,null,Rect(0,0,width,height),filter)
    }
}
