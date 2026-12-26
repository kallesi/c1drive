package com.c1drive.dashboard

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.View
import kotlin.math.*

// Separate from CarView so motion never rerasterizes the vehicle.
internal class DriveRoad(context:Context,private val motion:Motion,private val light:Boolean):View(context),SceneInk {
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG)
    private lateinit var canvas:Canvas
    private var scene:DriveScene?=null
    private lateinit var wheels:RollingWheels
    private var requestedSpeed=0.0
    private var displayed:Pose?=null
    fun bind(car:CarView):RollingWheels{
        wheels=RollingWheels(context,car)
        car.onFrameReady={
            displayed=car.displayedPose
            wheels.frameReady()
            syncMotion()
        }
        return wheels
    }
    private var metres=0.0
    private val redraw=Runnable{invalidate()}
    private var speed=0.0
    private var previous=0L
    private var delay=0L
    private var minute=-1L
    private var located=false
    private var sun=Sun(.5f,1f,true)
    private val periods=longArrayOf(0,50,42,36,33,30)
    fun update(kmh:Double,latitude:Double?,longitude:Double?){
        requestedSpeed=kmh
        val now=System.currentTimeMillis()/60000
        if(kmh>=1 && (now!=minute || located!=(latitude!=null))){
            minute=now
            located=latitude!=null
            sun=skyAt(java.util.Calendar.getInstance(),latitude,longitude)
        }
        syncMotion()
    }
    private fun syncMotion(){
        val kmh=alignedRoadSpeed(displayed,requestedSpeed)
        val next=periods[motion.band(kmh)]
        speed=if(next==0L)0.0 else kmh
        if(next!=delay){
            removeCallbacks(redraw)
            previous=SystemClock.uptimeMillis()
            delay=next
            invalidate()
        }
    }
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){scene=DriveScene(w,h,light)}
    override fun onDraw(c:Canvas){
        if(delay==0L || !isShown)return
        val now=SystemClock.uptimeMillis()
        metres=(metres+(now-previous).coerceIn(0,120)*speed/3600)%96
        previous=now
        canvas=c
        scene?.draw(this,metres,sun)
        wheels.update(metres)
        removeCallbacks(redraw)
        postOnAnimationDelayed(redraw,delay-16)
    }
    private val tree=Path()
    override fun triangle(x:Float,base:Float,r:Float,height:Float,color:Int){
        tree.rewind()
        tree.moveTo(x-r,base);tree.lineTo(x,base-height);tree.lineTo(x+r,base);tree.close()
        pen.color=color
        canvas.drawPath(tree,pen)
    }
    override fun disk(x:Float,y:Float,r:Float,color:Int){
        pen.color=color
        canvas.drawCircle(x,y,r,pen)
    }
    override fun box(x:Float,y:Float,w:Float,h:Float,color:Int){
        pen.color=color
        canvas.drawRect(x,y,x+w,y+h,pen)
    }
    override fun line(x:Float,y:Float,u:Float,v:Float,size:Float,color:Int){
        pen.color=color
        pen.strokeWidth=size
        canvas.drawLine(x,y,u,v,pen)
    }
}

// A separate overlay keeps CarView and its shadow cached during motion.
internal class RollingWheels(context:Context,private val car:CarView):View(context){
    companion object{
        private val rim by lazy {
            Bitmap.createBitmap(WheelPlane.pixels,WheelPlane.SIZE,WheelPlane.SIZE,Bitmap.Config.ARGB_8888)
        }
    }
    private val filter=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val projection=Matrix()
    private lateinit var plane:WheelPlane
    private var angle=0f
    fun frameReady(){projectWheels();invalidate()}
    fun update(metres:Double){
        angle=WheelPlane.degrees(metres)
        invalidate()
    }
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){projectWheels()}
    private fun projectWheels(){
        val pose=car.displayedPose ?: return
        plane=WheelPlane(width,height,pose)
        filter.alpha=(plane.opacity*255).roundToInt()
        projection.setValues(floatArrayOf(plane.xx,0f,0f,plane.yx,plane.yy,0f,0f,0f,1f))
    }
    override fun onDraw(canvas:Canvas){
        if(!::plane.isInitialized || filter.alpha==0)return
        drawRim(canvas,plane.frontX,plane.frontY)
        drawRim(canvas,plane.rearX,plane.rearY)
    }
    private fun drawRim(c:Canvas,x:Float,y:Float){
        c.save()
        c.translate(x,y)
        c.concat(projection)
        c.rotate(angle)
        c.drawBitmap(rim,-rim.width*.5f,-rim.height*.5f,filter)
        c.restore()
    }
}
