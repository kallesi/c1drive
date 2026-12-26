package com.c1drive.dashboard

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import java.io.DataInputStream
import android.content.res.AssetManager
import android.view.View
import android.graphics.RadialGradient
import android.graphics.Shader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import kotlin.math.*


internal const val HOME_YAW=.81f
internal const val HOME_PITCH=.335f

data class Pose(val yaw: Float, val pitch: Float, val model: String, val doors: String, val paint: Int)

internal fun Pose.projection(w:Int,h:Int):Float {
    val span=abs(sin(yaw))*1.94f+abs(cos(yaw))*.95f
    // The roof is shorter than the wheelbase. Fit both it and the lower body.
    val body=1.43f*cos(pitch)+2f*span*sin(pitch)
    val roof=1.99f*cos(pitch)+1.4f*sin(pitch)
    return min(w/3.95f,h/(max(body,roof)+.07f))
}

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
    private var busy = false
    private var dragging = false
    private val filter = Paint(Paint.FILTER_BITMAP_FLAG)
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
                val engine = renderer ?: Rasterizer(context.assets).also { renderer = it }
                if(showroom && key.dragging){
                    // Spend less time on intermediate frames. On release the
                    // same camera is rendered again with 2x supersampling.
                    val k=min(1f,480f/max(w,h))
                    engine.draw(state,max(1,(w*k).roundToInt()),max(1,(h*k).roundToInt()),true)
                }else if(showroom){
                    val k=min(1f,544f/max(w,h))
                    val rw=max(1,(w*k).roundToInt())
                    val rh=max(1,(h*k).roundToInt())
                    val large=engine.draw(state,2*rw,2*rh,true)
                    // Exact 2:1 box filter even on head units that disable GPU filtering.
                    Bitmap.createScaledBitmap(large,rw,rh,true).also{large.recycle()}
                }else{
                    val scale=min(1.5f,768f/max(w,h))
                    engine.draw(state,max(1,(w*scale).toInt()),max(1,(h*scale).toInt()),false)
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
        if(showroom){
            // Project the shadow onto the same ground plane as the wheel mesh.
            val mirror=shown.floor
            val k=if(mirror==null)pose.projection(width,height) else min(width/4.16f,height/3.02f)
            val center=if(mirror==null)height*.5f else height*.421f
            val ground=center+k*.69f*cos(pose.pitch)
            if(mirror!=null){
                canvas.save()
                canvas.translate(width*.5f,2*ground-center)
                canvas.scale(k/150f,-k/150f)
                canvas.drawBitmap(mirror,-mirror.width*.5f,-mirror.height*.5f,filter)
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
                canvas.drawBitmap(bitmap,-bitmap.width*.5f,-bitmap.height*.5f,filter)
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
        canvas.drawBitmap(bitmap, null, Rect(dx,dy,width-dx,dy+drawHeight.roundToInt()), filter)
    }
}

private class Mesh(assets:AssetManager,key:String) {
    val vertices:ByteBuffer
    val faces:ShortArray
    init {
        DataInputStream(assets.open("$key.mesh")).use { stream ->
            val vertexBytes=stream.readInt()
            val faceBytes=stream.readInt()
            fun block(count:Int)=ByteBuffer.wrap(ByteArray(count).also{stream.readFully(it)})
                .order(ByteOrder.LITTLE_ENDIAN)
            vertices=block(vertexBytes)
            faces=ShortArray(faceBytes/2)
            block(faceBytes).asShortBuffer().get(faces)
        }
    }
}

// Orthographic projection, per-vertex lighting and a software depth buffer.
private class Rasterizer(private val assets:AssetManager) {
    private val parts = mutableMapOf<String,Mesh>()
    private val palette = intArrayOf(0x191c21,0xc0c9d6,0,0xeb2632,0x15181c,0x12161a,
        0xe2f3ff,0xd02231,0xc5d5e0,0x536375,0x080f1c,0x172b40,0x20344a)
    private val x = FloatArray(65536)
    private val y = FloatArray(65536)
    private val z = FloatArray(65536)
    private val colors = IntArray(65536)
    private var pixels = IntArray(0)
    private var depth = FloatArray(0)

    fun draw(pose: Pose, w: Int, h: Int, showroom:Boolean): Bitmap {
        if (pixels.size != w*h) {
            pixels = IntArray(w*h)
            depth = FloatArray(w*h)
        }
        pixels.fill(0)
        depth.fill(Float.NEGATIVE_INFINITY)
        val a = sin(pose.yaw)
        val b = cos(pose.yaw)
        val c = sin(pose.pitch)
        val d = cos(pose.pitch)
        val scale = if(showroom)pose.projection(w,h) else min(w/4.15f,h/(2.35f + c*(1.9f*abs(a)+.32f)))
        palette[2] = tint(pose.paint,0xff798392.toInt(),.19f)
        fun part(key: String, tx: Float = 0f, side: Int = 0) {
            val mesh = parts.getOrPut(key){Mesh(assets,key)}
            val v = mesh.vertices
            v.rewind()
            val k = if (side == 0) 1f else 1.065f
            for (i in 0 until v.capacity()/10) {
                val px = v.short*.0001f*k + tx
                val py = v.short*.0001f*k + (if (side == 0) 0f else .293f)
                // The source wheel has the alloy face on its negative Z side.
                val axis=if(side==0)1 else -side
                val pz = v.short*.0001f*axis + .697f*side
                val distance = a*px + b*pz
                x[i] = w*.5f + scale*(b*px-a*pz)
                y[i] = h*.5f - scale*(d*(py-.69f)-c*distance)
                z[i] = c*(py-.69f) + d*distance
                val nx = v.get()/126f
                val ny = v.get()/126f
                val nz = v.get()/126f*axis
                val id = v.get().toInt()
                val base = palette[id]
                val normal = if ((nx*a+nz*b)*d+ny*c<0) -1f else 1f
                val up=ny*normal
                val facing=(nx*a+nz*b)*normal
                val keyLight=max(0f,normal*(.45f*nx+.82f*ny+.35f*nz))
                // Broad diffuse lobes, dark glass and satin bodywork.
                val lift=((py-.28f)/.72f).coerceIn(0f,1f)
                val gain=when(id){
                    2 -> (.56f+.28f*keyLight+.12f*up)*(.61f+.39f*lift)
                    10,11,12 -> .37f+.26f*up
                    1 -> .48f+.48f*keyLight
                    else -> .76f+.35f*keyLight
                }
                val edge=(1f-abs(up*c+facing*d)).coerceIn(0f,1f)
                val shine=when(id){
                    2 -> (5f+22f*keyLight+29f*edge*edge)*lift
                    10,11,12 -> 4f+8f*keyLight+21f*((py-.88f)/.51f).coerceIn(0f,1f)+7f*edge
                    0,4,5 -> 4f*keyLight
                    else -> 11f*keyLight
                }
                fun channel(value:Int)=min(255,(value*gain+shine).toInt())
                colors[i]=Color.rgb(channel(Color.red(base)),channel(Color.green(base)),channel(Color.blue(base)))
            }
            val f = mesh.faces
            for (j in f.indices step 3) {
                triangle(f[j].toInt() and 65535, f[j+1].toInt() and 65535, f[j+2].toInt() and 65535,w,h)
            }
        }
        part("base")
        part(pose.model)
        part(if (pose.doors == "5") "five" else "three")
        for (side in intArrayOf(-1,1)) {
            part("wheel",-1.317f,side)
            part("wheel",1.104f,side)
        }
        return Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888)
    }

    private fun triangle(i: Int,j: Int,k: Int,w: Int,h: Int) {
        val ax=x[i]; val ay=y[i]
        val bx=x[j]-ax; val by=y[j]-ay
        val cx=x[k]-ax; val cy=y[k]-ay
        val det=bx*cy-cx*by
        if (abs(det)<.001f) return
        val left=max(0,ceil(minOf(ax,x[j],x[k])).toInt())
        val right=min(w-1,maxOf(ax,x[j],x[k]).toInt())
        val top=max(0,ceil(minOf(ay,y[j],y[k])).toInt())
        val bottom=min(h-1,maxOf(ay,y[j],y[k]).toInt())
        if (left>right || top>bottom) return
        val inv=1f/det
        for (row in top..bottom) for (col in left..right) {
            val u=((col-ax)*cy-(row-ay)*cx)*inv
            val v=((row-ay)*bx-(col-ax)*by)*inv
            if (u<0 || v<0 || u+v>1) continue
            val p=row*w+col
            val distance=z[i]+u*(z[j]-z[i])+v*(z[k]-z[i])
            if (distance<=depth[p]) continue
            depth[p]=distance
            // Gouraud shading keeps highlights continuous across panel triangles.
            val ci = colors[i]
            val cj = colors[j]
            val ck = colors[k]
            if (ci == cj && ci == ck) {
                pixels[p] = ci
            } else {
                val t = 1f-u-v
                fun channel(shift: Int): Int {
                    val value = t*((ci ushr shift) and 255) +
                        u*((cj ushr shift) and 255) + v*((ck ushr shift) and 255)
                    return (value+.5f).toInt() shl shift
                }
                pixels[p] = -0x1000000 or channel(16) or channel(8) or channel(0)
            }
        }
    }
}
