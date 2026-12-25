package com.c1drive.dashboard

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.util.Base64
import android.view.View
import com.facebook.react.uimanager.SimpleViewManager
import com.facebook.react.uimanager.ThemedReactContext
import com.facebook.react.uimanager.annotations.ReactProp
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import kotlin.math.*

class CarViewManager : SimpleViewManager<CarView>() {
    override fun getName() = "C1SoftwareCar"
    override fun createViewInstance(context: ThemedReactContext) = CarView(context)

    @ReactProp(name = "pose")
    fun update(view: CarView, value: String) {
        val fields = value.split(",")
        view.request(Pose(fields[0].toFloat(), fields[1].toFloat(), fields[2],
            fields[3], Color.parseColor(fields[4])))
    }
}

data class Pose(val yaw: Float, val pitch: Float, val model: String, val doors: String, val paint: Int)

// Only the latest drag position is queued. No rendering loop while idle.
class CarView(context: ThemedReactContext) : View(context) {
    companion object {
        private val worker = Executors.newSingleThreadExecutor()
        private var renderer: Rasterizer? = null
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

    private fun render() {
        val state = pose ?: return
        val w = width
        val h = height
        if (busy || w < 1 || h < 1 || !isAttachedToWindow) return
        busy = true
        worker.execute {
            val engine = renderer ?: Rasterizer(JSONObject(context.assets.open("car.json")
                .bufferedReader().use { it.readText() })).also { renderer = it }
            val scale = min(1.5f, 768f / max(w, h))
            val image = engine.draw(state, max(1, (w*scale).toInt()), max(1, (h*scale).toInt()))
            post {
                busy = false
                frame = image
                invalidate()
                if (state != pose || w != width || h != height) render()
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        val bitmap = frame ?: return
        val size = min(width.toFloat(), height*1.65f)
        if ((pose?.pitch ?: 0f) < .45f) {
            val y = height*.5f + size*.17f
            canvas.drawOval(width*.5f-size*.42f, y-size*.055f, width*.5f+size*.42f, y+size*.055f, shadow)
        }
        canvas.drawBitmap(bitmap, null, Rect(0,0,width,height), filter)
    }
}

private class Mesh(json: JSONObject, key: String) {
    private fun bytes(json: JSONObject, key: String, index: Int) =
        ByteBuffer.wrap(Base64.decode(json.getJSONArray(key).getString(index), Base64.DEFAULT))
            .order(ByteOrder.LITTLE_ENDIAN)
    val vertices = bytes(json,key,0)
    val faces = bytes(json,key,1).asShortBuffer().let { ShortArray(it.remaining()).also(it::get) }
}

// Orthographic projection, per-vertex lighting and a software depth buffer.
private class Rasterizer(json: JSONObject) {
    private val parts = json.keys().asSequence().associateWith { Mesh(json, it) }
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
            val mesh = parts.getValue(key)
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
                val light = .63f + .26f*ny + .46f*max(0f,.49f*nx+.74f*ny+.46f*nz)
                val gain = if (id == 2) light*(.64f+.46f*((py-.32f)/.58f).coerceIn(0f,1f)) else light
                val spec = max(0f,ny*.48f+(nx*a+nz*b)*.87f)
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
            pixels[p]=colors[i]
        }
    }
}
