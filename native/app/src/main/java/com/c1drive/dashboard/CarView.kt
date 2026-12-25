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


data class Pose(val yaw: Float, val pitch: Float, val model: String, val doors: String, val paint: Int)

// Only the latest drag position is queued. No rendering loop while idle.
class CarView(context: android.content.Context) : View(context) {
    companion object {
        private val worker = Executors.newSingleThreadExecutor()
        private var renderer: Rasterizer? = null
        private var cached: Pair<Triple<Pose,Int,Int>,Bitmap>? = null
    }
    private var pose: Pose? = null
    private var frame: Bitmap? = null
    private var busy = false
    private val filter = Paint(Paint.FILTER_BITMAP_FLAG)
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 }

    fun request(next: Pose) {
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

    private fun render() {
        val state = pose ?: return
        val w = width
        val h = height
        if (busy || w < 1 || h < 1 || !isAttachedToWindow) return
        val key=Triple(state,w,h)
        cached?.takeIf{it.first==key}?.let{frame=it.second;invalidate();return}
        busy = true
        worker.execute {
            val image=if(state.yaw==.535f && state.pitch==.165f)studio(state,w,h) else {
                val engine = renderer ?: Rasterizer(context.assets).also { renderer = it }
                val scale = min(1.5f, 768f / max(w, h))
                engine.draw(state,max(1,(w*scale).toInt()),max(1,(h*scale).toInt()))
            }
            post {
                busy = false
                cached = key to image
                frame = image
                invalidate()
                if (state != pose || w != width || h != height) render()
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        val bitmap = frame ?: return
        val size = min(width.toFloat(), height*1.65f)
        val factor=min(width.toFloat()/bitmap.width,height.toFloat()/bitmap.height)
        val dx=((width-bitmap.width*factor)/2).roundToInt()
        val dy=((height-bitmap.height*factor)/2).roundToInt()
        if ((pose?.pitch ?: 0f) < .45f) {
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
            if(pose?.yaw==.535f && pose?.pitch==.165f){
                val current = pose ?: return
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
            }else pool(width*.5f,height*.5f+size*.17f,size*.49f,.2f)
        }
        canvas.drawBitmap(bitmap, null, Rect(dx,dy,width-dx,height-dy), filter)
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

    fun draw(pose: Pose, w: Int, h: Int): Bitmap {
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
        val scale = min(w/4.15f,h/(2.35f + c*(1.9f*abs(a)+.32f)))
        palette[2] = pose.paint
        fun part(key: String, tx: Float = 0f, side: Int = 0) {
            val mesh = parts.getOrPut(key){Mesh(assets,key)}
            val v = mesh.vertices
            v.rewind()
            val k = if (side == 0) 1f else 1.065f
            for (i in 0 until v.capacity()/10) {
                val px = v.short*.0001f*k + tx
                val py = v.short*.0001f*k + (if (side == 0) 0f else .293f)
                val pz = v.short*.0001f*(if (side == 0) 1 else side) + .697f*side
                val distance = a*px + b*pz
                x[i] = w*.5f + scale*(b*px-a*pz)
                y[i] = h*.5f - scale*(d*(py-.69f)-c*distance)
                z[i] = c*(py-.69f) + d*distance
                val nx = v.get()/126f
                val ny = v.get()/126f
                val nz = v.get()/126f*(if (side == 0) 1 else side)
                val id = v.get().toInt()
                val base = palette[id]
                val normal = if (nx*a+ny*c+nz*b<0) -1f else 1f
                val light = .68f + .19f*ny*normal + .37f*max(0f,normal*(.49f*nx+.74f*ny+.46f*nz))
                val gain = if (id == 2) light*(.64f+.46f*((py-.32f)/.58f).coerceIn(0f,1f)) else light
                val spec = max(0f,normal*(ny*.66f+(nx*a+nz*b)*.75f))
                val shine = (spec*spec*spec*spec*spec*spec*90).toInt()
                colors[i] = Color.rgb(min(255,(Color.red(base)*gain).toInt()+shine),
                    min(255,(Color.green(base)*gain).toInt()+shine),
                    min(255,(Color.blue(base)*gain).toInt()+shine))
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
