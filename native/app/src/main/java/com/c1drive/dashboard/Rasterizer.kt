package com.c1drive.dashboard

import java.io.DataInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

private fun argb(r:Int,g:Int,b:Int) = -0x1000000 or (r shl 16) or (g shl 8) or b

// Preserve brightness, reduce chroma and add a subtle cool tint to the metal.
internal fun satin(color:Int):Int {
    val r=color ushr 16 and 255
    val g=color ushr 8 and 255
    val b=color and 255
    val grey=(r*3+g*6+b)/10
    fun mix(v:Int,lift:Int)=(v*56+grey*36+lift*8)/100
    return argb(mix(r,115),mix(g,126),mix(b,142))
}

internal const val DRIVE_YAW=.62f
internal const val DRIVE_PITCH=.29f
internal const val HOME_YAW=.81f
internal const val HOME_PITCH=.335f

data class Pose(val yaw: Float, val pitch: Float, val model: String, val doors: String, val paint: Int, val driving:Boolean=false)

internal fun drivePose(model:String,doors:String,paint:Int)=Pose(DRIVE_YAW,DRIVE_PITCH,model,doors,paint,true)

internal fun Pose.projection(w:Int,h:Int):Float {
    val span=abs(sin(yaw))*1.94f+abs(cos(yaw))*.95f
    // The roof is shorter than the wheelbase. Fit both it and the lower body.
    val body=1.43f*cos(pitch)+2f*span*sin(pitch)
    val roof=1.99f*cos(pitch)+1.4f*sin(pitch)
    return min(w/3.95f,h/(max(body,roof)+.07f)) * (if(driving).83f else 1f)
}

private class Mesh(assets:(String)->InputStream,key:String) {
    val vertices:ByteBuffer
    val faces:ShortArray
    init {
        DataInputStream(assets("$key.mesh")).use { stream ->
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
internal class Rasterizer(private val assets:(String)->InputStream) {
    private val parts = mutableMapOf<String,Mesh>()
    private val palette = intArrayOf(0x191c21,0xc0c9d6,0,0xeb2632,0x15181c,0x12161a,
        0xe2f3ff,0xd02231,0xc5d5e0,0x536375,0x080f1c,0x172b40,0x20344a)
    private val x = FloatArray(65536)
    private val y = FloatArray(65536)
    private val z = FloatArray(65536)
    private val colors = IntArray(65536)
    private var pixels = IntArray(0)
    private var depth = FloatArray(0)

    fun draw(pose: Pose, w: Int, h: Int, showroom:Boolean): IntArray {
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
        palette[2] = satin(pose.paint)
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
                colors[i]=argb(channel(base ushr 16 and 255),channel(base ushr 8 and 255),channel(base and 255))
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
        return pixels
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
