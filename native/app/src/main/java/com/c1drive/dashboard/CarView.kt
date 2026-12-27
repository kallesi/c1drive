package com.c1drive.dashboard

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.View
import android.view.TextureView
import android.view.Surface
import android.graphics.SurfaceTexture
import android.widget.FrameLayout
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
class CarView(context: android.content.Context) : FrameLayout(context) {
    companion object {
        private val worker = Executors.newSingleThreadExecutor()
        private var renderer: Rasterizer? = null
        private data class Key(val pose:Pose,val width:Int,val height:Int,val dragging:Boolean)
        private data class Frame(val key:Key,val body:Bitmap)
        private val frames=object:LruCache<Key,Frame>(5*1024*1024){
            override fun sizeOf(key:Key,value:Frame)=value.body.allocationByteCount
        }
        fun trim(){
            frames.evictAll()
            worker.execute{renderer=null}
        }
        private val main=Handler(Looper.getMainLooper())
    }
    private var software=context.getSharedPreferences("drive2",0).getString("software","false")=="true"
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
    private var presented:Key?=null
    internal val displayedPose get()=presented?.pose ?: frame?.key?.pose
    private var busy = false
    private var dragging = false
    private val filter = Paint(Paint.FILTER_BITMAP_FLAG)
    internal var onFrameReady:(()->Unit)?=null
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 }

    private var window:Output?=null
    private var texture:TextureView?=null

    init {
        setWillNotDraw(false)
        if(!software){
            val layer=TextureView(context)
            texture=layer
            layer.isOpaque=false
            layer.surfaceTextureListener=object:TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(surface:SurfaceTexture,w:Int,h:Int){
                    window=Output(surface)
                    render()
                }
                override fun onSurfaceTextureSizeChanged(surface:SurfaceTexture,w:Int,h:Int){
                    presented=null
                    render()
                }
                override fun onSurfaceTextureUpdated(surface:SurfaceTexture){
                    val output=window ?: return
                    // TextureView can notify before RenderThread advances the surface timestamp.
                    if(output.surface===surface)output.updated()
                }
                override fun onSurfaceTextureDestroyed(surface:SurfaceTexture):Boolean {
                    val output=window ?: return true
                    if(output.surface!==surface)return true
                    window=null
                    presented=null
                    busy=false
                    output.dispose()
                    return false // Release the texture only after EGL disconnects.
                }
            }
            addView(layer,LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.MATCH_PARENT))
        }
    }

    override fun onWindowVisibilityChanged(visibility:Int){
        super.onWindowVisibilityChanged(visibility)
        window?.watch(visibility==VISIBLE)
    }

    private fun fallback(){
        if(software)return
        android.util.Log.w("C1Render","Direct presentation unavailable; using software")
        software=true
        texture?.let{removeView(it)}
        texture=null
        busy=false
        presented=null
        onFrameReady?.invoke()
        invalidate()
        render()
    }

    private inner class Output(val surface:SurfaceTexture){
        val native=NativeCar(Surface(surface))
        val gate=Presentation<Key>()
        private val timeout=Runnable{
            if(window===this && gate.pending!=null && isShown && windowVisibility==VISIBLE)fallback()
        }

        fun watch(visible:Boolean){
            main.removeCallbacks(timeout)
            if(visible && gate.pending!=null)main.postDelayed(timeout,2500)
        }

        fun submit(key:Key){
            gate.begin(key)
            busy=true
            val assets=context.applicationContext.assets
            worker.execute {
                val ok=native.submit(assets,key.pose,key.width,key.height)
                main.post{
                    if(window!==this@Output)return@post
                    if(!ok)fallback()
                    else {
                        watch(windowVisibility==VISIBLE)
                        accept(gate.swapComplete())
                    }
                }
            }
        }

        fun updated()=accept(gate.textureUpdated())
        private fun accept(key:Key?){
            if(key==null)return
            main.removeCallbacks(timeout)
            if(presented==null)android.util.Log.i("C1Render","First direct frame acknowledged")
            presented=key
            busy=false
            invalidate()
            onFrameReady?.invoke()
            if(key.pose!=pose || key.dragging!=dragging || key.width!=width || key.height!=height)schedule()
        }
        fun dispose(){
            main.removeCallbacks(timeout)
            worker.execute{
                try {native.close()} finally {surface.release()}
            }
        }
    }

    fun request(next: Pose, moving:Boolean=false) {
        animator?.cancel()
        dragging=moving
        pose = next
        if(moving)schedule() else render()
    }

    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){
        super.onSizeChanged(w,h,oldw,oldh)
        if(software)render()
    }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if(!software && !isHardwareAccelerated)fallback()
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
        if(!software){
            val output=window ?: return
            if(presented!=key)output.submit(key)
            return
        }
        if(frame?.key==key)return
        frames.get(key)?.let{frame=it;invalidate();onFrameReady?.invoke();return}
        busy = true
        val assets=context.applicationContext.assets
        val size=preview
        worker.execute {
            val started=System.nanoTime()
            fun bitmap(width:Int,height:Int):Bitmap{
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
        val pose=displayedPose ?: return
        canvas.save()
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
        frame?.let{canvas.drawBitmap(it.body,null,Rect(0,0,width,height),filter)}
        canvas.restore()
    }
}
