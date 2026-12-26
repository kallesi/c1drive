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
class CarView(context: android.content.Context, private val showroom:Boolean=false) : View(context) {
    companion object {
        private val worker = Executors.newSingleThreadExecutor()
        private var renderer: Rasterizer? = null
        private data class Key(val pose:Pose,val width:Int,val height:Int,val showroom:Boolean,val dragging:Boolean)
        private data class Frame(val key:Key,val body:Bitmap,val floor:Bitmap?)
        private var cached: Frame? = null
    }
    private var pose: Pose? = null
    private var frame: Frame? = null
    internal val hasDrivingFrame get()=frame?.key?.pose?.driving==true
    private var busy = false
    private var dragging = false
    private val filter = Paint(Paint.FILTER_BITMAP_FLAG)
    private val studioFilter = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter=android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply{setSaturation(.71f)})
    }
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

    private fun studio(state:Pose,w:Int,h:Int):Bitmap {
        val five = state.doors == "5"
        val crop = StudioFrame.forCar(state.model, five)
        // Decode one body style only. The C1 antenna and front tire overlap
        // in height, so mask opposite ends of the narrow shared strip.
        val image = context.assets.open(state.model + ".png").use {
            @Suppress("DEPRECATION")
            val decoder = android.graphics.BitmapRegionDecoder.newInstance(it, false)!!
            try {
                decoder.decodeRegion(Rect(0, crop.top, StudioFrame.WIDTH, crop.bottom),
                    android.graphics.BitmapFactory.Options().apply {
                        inBitmap = Bitmap.createBitmap(StudioFrame.WIDTH, crop.bottom - crop.top, Bitmap.Config.ARGB_8888)
                    })!!.let { decoded ->
                        if (decoded.isMutable) decoded else decoded.copy(Bitmap.Config.ARGB_8888, true)
                    }
            } finally { decoder.recycle() }
        }
        if (state.model == "C1") {
            val x = if (five) 0 else StudioFrame.SPLIT_X
            val w = if (five) StudioFrame.SPLIT_X else image.width - x
            val h = StudioFrame.RIGHT_SEAM - StudioFrame.LEFT_SEAM
            image.setPixels(IntArray(w*h), 0, w, x, StudioFrame.LEFT_SEAM - crop.top, w, h)
        }
        val palette = Illustration(state.paint)
        val line = IntArray(image.width)
        val belt = image.height * 41 / 100
        for (row in 0 until image.height) {
            image.getPixels(line,0,line.size,0,row,line.size,1)
            for (i in line.indices) {
                val upper = row < belt + (i-600)/14
                line[i] = palette.shade(line[i],upper)
            }
            image.setPixels(line,0,line.size,0,row,line.size,1)
        }
        // A 2:1 prefilter removes subpixel highlights before the final
        // bilinear scale. Keep full resolution on large displays.
        if (min(w.toFloat()/image.width,h.toFloat()/image.height) <= .5f) {
            val result=Bitmap.createScaledBitmap(image,image.width/2,image.height/2,true)
            image.recycle()
            return result
        }
        return image
    }

    // The full-density model and its view from below the floor share the
    // same orthographic camera. Only decode the selected profile.
    private fun layer(state:Pose,floor:Boolean,viewWidth:Int):Bitmap {
        val style=if(state.doors=="5")"five" else "three"
        val suffix=if(floor)"Floor" else ""
        val settings=android.graphics.BitmapFactory.Options().apply {inMutable=true}
        val decoded=context.assets.open("showroom/${state.model}$style$suffix.webp").use{
            android.graphics.BitmapFactory.decodeStream(it,null,settings)!!
        }
        val image=if(!floor && viewWidth<=624){
            Bitmap.createScaledBitmap(decoded,624,384,true).also{decoded.recycle()}
        }else decoded
        val palette=Illustration(state.paint)
        val line=IntArray(image.width)
        val original=state.paint==0xff328aff.toInt()
        if(original && !floor)return image
        for(row in 0 until image.height){
            image.getPixels(line,0,line.size,0,row,line.size,1)
            // Below-floor view is flipped on the canvas. Fade with distance
            // from the tires, preserving a clear silhouette at the contact line.
            val fade=((row-128)/120f).coerceIn(0f,1f)
            for(i in line.indices){
                val pixel=line[i]
                if(pixel ushr 24==0)continue
                val color=if(original)pixel else palette.shade(pixel,false)
                line[i]=if(!floor)color else (color and 0xffffff) or
                    (((color ushr 24)*.33f*fade*fade).toInt() shl 24)
            }
            image.setPixels(line,0,line.size,0,row,line.size,1)
        }
        return image
    }

    private fun Rasterizer.bitmap(state:Pose,w:Int,h:Int,studio:Boolean):Bitmap =
        Bitmap.createBitmap(draw(state,w,h,studio),w,h,Bitmap.Config.ARGB_8888)

    private fun render() {
        val state = pose ?: return
        val w = width
        val h = height
        if (busy || w < 1 || h < 1 || !isAttachedToWindow) return
        val key=Key(state,w,h,showroom,dragging)
        cached?.takeIf{it.key==key}?.let{frame=it;invalidate();return}
        busy = true
        worker.execute {
            val parked=!showroom && state.yaw==.535f && state.pitch==.165f
            val studioView=showroom && state.yaw==HOME_YAW && state.pitch==HOME_PITCH
            val image=if(studioView)layer(state,false,w) else if(parked)studio(state,w,h) else {
                val engine = renderer ?: Rasterizer{context.assets.open(it)}.also { renderer = it }
                if(showroom && key.dragging){
                    // Spend less time on intermediate frames. On release the
                    // same camera is rendered again with 2x supersampling.
                    val k=min(1f,480f/max(w,h))
                    engine.bitmap(state,max(1,(w*k).roundToInt()),max(1,(h*k).roundToInt()),true)
                }else if(showroom || state.driving){
                    val k=min(1f,544f/max(w,h))
                    val rw=max(1,(w*k).roundToInt())
                    val rh=max(1,(h*k).roundToInt())
                    val large=engine.bitmap(state,2*rw,2*rh,true)
                    // Exact 2:1 box filter even on head units that disable GPU filtering.
                    Bitmap.createScaledBitmap(large,rw,rh,true).also{large.recycle()}
                }else{
                    val scale=min(1.5f,768f/max(w,h))
                    engine.bitmap(state,max(1,(w*scale).toInt()),max(1,(h*scale).toInt()),false)
                }
            }
            val next=Frame(key,image,if(studioView)layer(state,true,w) else null)
            post {
                busy = false
                cached = next
                frame = next
                invalidate()
                if (state != pose || w != width || h != height || key.dragging!=dragging) render()
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        val shown = frame ?: return
        val bitmap = shown.body
        val pose = shown.key.pose
        val bodyHeight=height.toFloat()
        if(showroom)canvas.scale(-1f,1f,width/2f,0f)
        val size = min(width.toFloat(), height*1.65f)
        val factor=min(width.toFloat()/bitmap.width,bodyHeight/bitmap.height)
        val dx=((width-bitmap.width*factor)/2).roundToInt()
        val drawHeight=bitmap.height*factor
        val dy=((bodyHeight-drawHeight)/2).roundToInt()
        if(showroom || pose.driving){
            // Project the shadow onto the same ground plane as the wheel mesh.
            val mirror=shown.floor
            val k=if(mirror==null)pose.projection(width,height) else min(width/4.16f,height/3.02f)
            val center=if(mirror==null)height*.5f else height*.421f
            val ground=center+k*.69f*cos(pose.pitch)
            if(mirror!=null){
                canvas.save()
                canvas.translate(width*.5f,2*ground-center)
                canvas.scale(k/150f,-k/150f)
                canvas.drawBitmap(mirror,-mirror.width*.5f,-mirror.height*.5f,studioFilter)
                canvas.restore()
            }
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
            if(mirror!=null){
                canvas.translate(width*.5f,center)
                val unit=k*4.16f/bitmap.width
                canvas.scale(unit,unit)
                canvas.drawBitmap(bitmap,-bitmap.width*.5f,-bitmap.height*.5f,studioFilter)
                return
            }
        }else if (pose.pitch < .45f) {
            fun pool(x:Float,y:Float,r:Float,aspect:Float){
                canvas.save()
                canvas.translate(x,y)
                canvas.rotate(5.5f)
                canvas.scale(1f,aspect)
                shadow.alpha=255
                shadow.shader=RadialGradient(0f,0f,r,intArrayOf(0xff020409.toInt(),0xd3030710.toInt(),0),floatArrayOf(0f,.58f,1f),Shader.TileMode.CLAMP)
                canvas.drawCircle(0f,0f,r,shadow)
                canvas.restore()
            }
            if(pose.yaw==.535f && pose.pitch==.165f){
                val current = pose
                val car = StudioFrame.forCar(current.model, current.doors == "5")
                canvas.save()
                canvas.translate(dx.toFloat(), dy.toFloat())
                val unit=bitmap.width*factor/StudioFrame.WIDTH
                canvas.scale(unit, unit)
                val centerY = (car.frontY + car.rearY) * .5f - 42f
                pool(620f,centerY,614f,.215f)
                pool(585f,centerY + 16f,516f,.14f)
                pool(car.rearX.toFloat(),car.rearY - 5f,129f,.16f)
                pool(745f,car.frontY - 6f,158f,.15f)
                pool(1054f,car.farY - 6f,125f,.14f)
                canvas.restore()
            }else pool(width*.5f,bodyHeight*.5f+size*.17f,size*.49f,.2f)
        }
        canvas.drawBitmap(bitmap, null, Rect(dx,dy,width-dx,dy+drawHeight.roundToInt()), if(pose.yaw==.535f && pose.pitch==.165f)studioFilter else filter)
    }
}
