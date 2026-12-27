package com.c1drive.dashboard

import android.content.Context
import android.graphics.*
import android.view.Choreographer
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
    private val pacer=FramePacer(context.renderBudget().fps)
    private var pending=false
    private val frame=object:Choreographer.FrameCallback {
        override fun doFrame(time:Long){
            pending=false
            if(!isShown || fps==0 || windowVisibility!=VISIBLE)return
            if(pacer.due(time,fps)){
                if(previous!=0L)metres=(metres+(time-previous).coerceIn(0,120000000)*speed/3.6e9)%96
                previous=time
                wheels.update(metres)
                invalidate()
            }
            schedule()
        }
    }
    private fun schedule(){
        if(!pending && fps!=0 && isShown && windowVisibility==VISIBLE){
            pending=true
            Choreographer.getInstance().postFrameCallback(frame)
        }
    }
    private fun stop(){
        if(pending)Choreographer.getInstance().removeFrameCallback(frame)
        pending=false
        previous=0L
        pacer.reset()
    }
    override fun onDetachedFromWindow(){stop();super.onDetachedFromWindow()}
    override fun onWindowVisibilityChanged(visibility:Int){
        super.onWindowVisibilityChanged(visibility)
        if(visibility==VISIBLE)schedule() else stop()
    }
    override fun onAttachedToWindow(){super.onAttachedToWindow();schedule()}
    private var speed=0.0
    private var previous=0L
    private var fps=0
    private var minute=-1L
    private var located=false
    private var sun=Sun(.5f,1f,true)
    private val rates=intArrayOf(0,20,24,30,45,60)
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
        val next=rates[motion.band(kmh)]
        speed=if(next==0)0.0 else kmh
        if(next!=fps){
            stop()
            fps=next
            invalidate()
        }
        schedule()
    }
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){scene=DriveScene(w,h,light)}
    override fun onDraw(c:Canvas){
        if(fps==0 || !isShown)return
        canvas=c
        scene?.draw(this,metres,sun)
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
