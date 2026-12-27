package com.c1drive.dashboard

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.View
import android.animation.ValueAnimator
import android.view.Choreographer
import android.util.LruCache
import android.os.Handler
import android.os.Looper
import android.graphics.RadialGradient
import android.graphics.Shader
import java.util.concurrent.Executors
import kotlin.math.*


// Only the latest drag position is queued. No rendering loop while idle.
class CarView(context: android.content.Context) : View(context) {
    companion object {
        private val worker = Executors.newSingleThreadExecutor()
        private var renderer: Rasterizer? = null
        private data class Key(val pose:Pose,val width:Int,val height:Int,val dragging:Boolean,val software:Boolean)
        private data class Frame(val key:Key,val body:Bitmap)
        private val frames=object:LruCache<Key,Frame>(5*1024*1024){
            override fun sizeOf(key:Key,value:Frame)=value.body.allocationByteCount
        }
        fun trim(){
            frames.evictAll()
            worker.execute{renderer=null;NativeCar.clear()}
        }
        private val main=Handler(Looper.getMainLooper())
    }
    private val software=context.getSharedPreferences("drive2",0).getString("software","false")=="true"
    private val limits=context.renderBudget()
    private var preview=limits.preview
    private var animator:ValueAnimator?=null
    private var scheduled=false
    private val pacer=FramePacer(limits.fps)
    private val vsync=object:Choreographer.FrameCallback{
        override fun doFrame(time:Long){
            scheduled=false
            if(!isAttachedToWindow)return
            if(pacer.due(time,limits.fps))render() else schedule()
        }
    }
    private fun schedule(){
        if(!scheduled && !busy && isAttachedToWindow){
            scheduled=true
            Choreographer.getInstance().postFrameCallback(vsync)
        }
    }
    fun transition(end:Pose){
        animator?.cancel()
        val start=displayedPose
        if(start==null || start==end || software){
            request(end)
            return
        }
        animator=ValueAnimator.ofFloat(0f,1f).apply{
            duration=340
            interpolator=android.view.animation.AccelerateDecelerateInterpolator()
            addUpdateListener{
                val t=it.animatedValue as Float
                pose=cameraFrame(start,end,t)
                dragging=t<1f
                if(dragging)schedule() else render()
            }
            start()
        }
    }
    override fun onDetachedFromWindow(){
        animator?.cancel()
        Choreographer.getInstance().removeFrameCallback(vsync)
        scheduled=false
        super.onDetachedFromWindow()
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
        animator?.cancel()
        dragging=moving
        pose = next
        if(moving)schedule() else render()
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
        val key=Key(state,w,h,dragging,software)
        if(frame?.key==key)return
        frames.get(key)?.let{frame=it;invalidate();onFrameReady?.invoke();return}
        busy = true
        val assets=context.applicationContext.assets
        val size=preview
        worker.execute {
            val started=System.nanoTime()
            fun bitmap(width:Int,height:Int):Bitmap{
                if(!software)NativeCar.image(assets,state,width,height)?.let{return it}
                if(renderer==null)android.util.Log.i("C1Render","Using Kotlin rasterizer")
                val engine=renderer ?: Rasterizer{assets.open(it)}.also{renderer=it}
                return engine.bitmap(state,width,height)
            }
            val scale=min(1f,(if(key.dragging)size.toFloat() else 544f)/max(w,h))
            val rw=max(1,(w*scale).roundToInt())
            val rh=max(1,(h*scale).roundToInt())
            val image=if(key.dragging)bitmap(rw,rh) else {
                val large=bitmap(2*rw,2*rh)
                Bitmap.createScaledBitmap(large,rw,rh,true).also{large.recycle()}
            }
            val next=Frame(key,image)
            val elapsed=System.nanoTime()-started
            main.post {
                busy = false
                // A preset change can overtake a slow render. Keep drag previews flowing,
                // but never publish a superseded camera frame after a preset tap.
                if (!isAttachedToWindow) return@post
                if ((!dragging && (state != pose || key.dragging)) || w != width || h != height) {
                    render()
                    return@post
                }
                if(key.dragging){
                    val target=1_000_000_000L/limits.fps
                    preview=when {
                        elapsed>target -> max(240,preview-48)
                        elapsed<target/2 -> min(limits.preview,preview+12)
                        else -> preview
                    }
                }else{
                    val bytes=limits.cacheMb*1024*1024
                    if(frames.maxSize()!=bytes)frames.resize(bytes)
                    frames.put(key,next)
                }
                frame = next
                onFrameReady?.invoke()
                invalidate()
                if(state!=pose || key.dragging!=dragging)schedule()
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
