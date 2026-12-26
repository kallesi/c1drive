package com.c1drive.dashboard

import java.util.Calendar
import kotlin.math.*

// Road projection is valid only for the rendered driving pose, never a pending preset.
internal fun alignedRoadSpeed(displayed:Pose?,requested:Double):Double =
    if(displayed?.driving==true && displayed.yaw==DRIVE_YAW && displayed.pitch==DRIVE_PITCH)requested else 0.0

internal data class Sun(val phase:Float,val height:Float,val day:Boolean)

// Approximate solar time using the equation of time and solar declination.
// A missing fix uses a local 06–18 cycle, without requesting location here.
internal fun skyAt(time:Calendar,lat:Double?,lon:Double?):Sun{
    val minutes=time.get(Calendar.HOUR_OF_DAY)*60.0+time.get(Calendar.MINUTE)
    val located=lat!=null && lon!=null
    val gamma=2*PI/365*(time.get(Calendar.DAY_OF_YEAR)-1+minutes/1440-.5)
    val eq=229.18*(.000075+.001868*cos(gamma)-.032077*sin(gamma)-.014615*cos(2*gamma)-.040849*sin(2*gamma))
    val zone=(time.get(Calendar.ZONE_OFFSET)+time.get(Calendar.DST_OFFSET))/60000.0
    val solar=if(located)(minutes+4*lon!!+eq-zone+2880)%1440 else minutes
    val dec=.006918-.399912*cos(gamma)+.070257*sin(gamma)-.006758*cos(2*gamma)+
        .000907*sin(2*gamma)-.002697*cos(3*gamma)+.00148*sin(3*gamma)
    val phi=Math.toRadians(lat?:0.0)
    val half=if(located)acos((-tan(phi)*tan(dec)).coerceIn(-1.0,1.0))*720/PI else 360.0
    val day=abs(solar-720)<half
    val phase=if(day)(solar-720+half)/(2*half) else ((solar+720)%1440-half)/(1440-2*half)
    val altitude=sin(phi)*sin(dec)+cos(phi)*cos(dec)*cos((solar-720)*PI/720)
    val height=if(located && day)altitude.coerceIn(0.0,1.0) else sin(PI*phase)
    return Sun(phase.toFloat(),height.toFloat(),day)
}

internal interface SceneInk {
    fun box(x:Float,y:Float,w:Float,h:Float,color:Int)
    fun triangle(x:Float,base:Float,r:Float,height:Float,color:Int)
    fun disk(x:Float,y:Float,r:Float,color:Int)
    fun line(x:Float,y:Float,u:Float,v:Float,size:Float,color:Int)
}

internal class DriveScene(val w:Int,val h:Int,private val light:Boolean){
    private val k=drivePose("","",0).projection(w,h)
    private val a=sin(DRIVE_YAW)
    private val b=cos(DRIVE_YAW)
    private val c=sin(DRIVE_PITCH)
    private val ground=h*.5f+.69f*k*cos(DRIVE_PITCH)
    // Same mirrored X axis, origin and metres-to-pixels ratio as CarView.
    fun x(long:Float,side:Float)=w*.5f+k*(side*a-long*b)
    fun y(long:Float,side:Float)=ground+k*c*(long*a+side*b)
    private fun fade(x:Float)=min(x,w-x).div(w*.125f).coerceIn(0f,1f)
    private fun wash(alpha:Float)=((alpha.toInt().coerceIn(0,255)) shl 24) or (if(light)0x354e6b else 0xc3d6e7)
    private val towers=intArrayOf(26,41,57,38,19,32,49,35,27,42,23,30)
    fun draw(ink:SceneInk,metres:Double,sun:Sun){
        val s=min(w/545f,h/318f)
        val horizon=h*.48f
        val sx=w*(.16f+.68f*sun.phase)
        val sy=h*(.31f-.20f*sun.height)
        val glow=if(sun.day)0xffcf8d else 0xb9cfee
        for(i in 1..12)ink.disk(sx,sy,(12+3.6f*i)*s,0x03_000000 or glow)
        ink.disk(sx,sy,13*s,if(sun.day)0x9fffe0aa.toInt() else 0x80e2ecff.toInt())
        // Distant buildings take twice as long to cross the display as trees.
        for(i in 0..11){
            val u=(i+metres/96*12).toFloat()
            val x=(u%12)*w/12
            val height=towers[i]*s*1.17f
            val col=wash(31*min(fade(x),fade(x+w*.07f)))
            ink.box(x,horizon-height,w*.07f,height,col)
            if(i%3==2)ink.box(x+w*.013f,horizon-height-6*s,w*.033f,6*s,col)
            for(j in 1..3){
                val tx=x+w*.013f*j
                ink.box(tx,horizon-height*.72f,2*s,3*s,if(sun.day)wash(24*fade(tx)) else ((fade(tx)*65).toInt() shl 24) or 0xffdfad)
            }
            if(i%2==1)ink.line(x+4*s,horizon-height+5*s,x+4*s,horizon-4*s,s,wash(26*fade(x)))
        }
        for(i in 0..8){
            val x=((i/9.0+metres/48)%1).toFloat()*w
            val r=(8+i*7%8)*s
            val col=wash(51*min(fade(x-r),fade(x+r)))
            ink.box(x-s,horizon-r,2*s,r+4*s,col)
            if(i%3==0){
                ink.disk(x,horizon-1.6f*r,r,col)
            }else{
                ink.triangle(x,horizon-3*s,r,3.2f*r,col)
                ink.triangle(x,horizon-r*.95f,r*.82f,2.7f*r,col)
            }
        }
        val offset=(metres*.25%4).toFloat()
        for(sideIndex in 0..1){
            val side=if(sideIndex==0)-1.20f else 1.20f
            val alpha=if(sideIndex==0)60f else 108f
            for(i in -2..2){
                val start=i*4f-offset
                val end=start+1.52f
                val mid=(start+end)*.5f
                val f=fade(x(mid,side))*((h-y(mid,side))/(h*.15f)).coerceIn(0f,1f)
                if(f>0)ink.line(x(start,side),y(start,side),x(end,side),y(end,side),3.6f*s,wash(alpha*f))
            }
        }
    }
}

// Both visible wheels use one small wheel-face texture. Project its local
// horizontal and vertical axes through the same camera as the car mesh.
internal class WheelPlane(private val w:Int,private val h:Int,pose:Pose=drivePose("","",0)){
    private val k=pose.projection(w,h)
    private val a=sin(pose.yaw)
    private val b=cos(pose.yaw)
    private val c=sin(pose.pitch)
    private val d=cos(pose.pitch)
    private val side=if(b>=0).783f else -.783f
    private fun x(axle:Float)=w*.5f+k*(side*a-axle*b)
    private fun y(axle:Float)=h*.5f+k*((.69f-.293f)*d+c*(axle*a+side*b))
    val frontX=x(1.104f)
    val rearX=x(-1.317f)
    val frontY=y(1.104f)
    val rearY=y(-1.317f)
    private val size=.226f*k/(SIZE*.5f)
    val xx=size*b
    val yx=-size*a*c
    val yy=size*d
    // At grazing angles the wheel arch occludes the face.
    val opacity=((abs(b)*d-.24f)/.22f).coerceIn(0f,1f)

    companion object {
        const val SIZE=128
        // At the road's quarter-scale pace, 96 m is 13 complete turns
        // of a 294 mm radius tire. This keeps the distance wrap seamless.
        fun degrees(metres:Double)=(-metres*13*360/96%360).toFloat()
        val pixels by lazy {
            IntArray(SIZE*SIZE){index->
                val x=(index%SIZE+.5)/SIZE*2-1
                val y=(index/SIZE+.5)/SIZE*2-1
                val radius=hypot(x,y)
                val theta=atan2(y,x)
                val half=PI/3
                val wedge=abs((theta+7*half)%(2*half)-half)
                val spoke=abs(wedge-(.17+.18*radius))
                val metal=(155+30*cos(theta*2)+20*radius).toInt()
                val grey=when {
                    radius>1 -> return@IntArray 0
                    radius>.965 -> 73
                    radius>.88 -> metal+15
                    radius<.13 -> 48
                    radius<.19 -> 199
                    radius<.32 -> metal-18
                    spoke < .085/radius -> metal
                    spoke < .11/radius -> 89
                    radius>.77 -> 36
                    else -> 58
                }
                (0xff shl 24) or (grey shl 16) or ((grey+5) shl 8) or (grey+13)
            }
        }
    }
}
