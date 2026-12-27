package com.c1drive.dashboard

import kotlin.math.*

internal data class RenderBudget(val fps:Int,val preview:Int,val cacheMb:Int)
internal fun budget(mb:Long,lowRam:Boolean)=when {
    lowRam || mb<=1280 -> RenderBudget(24,288,3)
    mb<=2560 -> RenderBudget(30,384,5)
    else -> RenderBudget(60,480,8)
}

// Shortest rotation across the +/- pi boundary. Only a settled frame may show lanes.
internal fun cameraFrame(start:Pose,end:Pose,t:Float):Pose {
    if(t>=1f)return end
    val diff=end.yaw-start.yaw
    return end.copy(yaw=start.yaw+atan2(sin(diff),cos(diff))*t,
        pitch=start.pitch+(end.pitch-start.pitch)*t,driving=false)
}

internal class FramePacer(private val limit:Int) {
    private var next=0L
    fun reset(){next=0L}
    fun due(now:Long,fps:Int):Boolean {
        if(now<next)return false
        val interval=1_000_000_000L/min(limit,fps)
        next=if(next==0L || now-next>=interval)now+interval else next+interval
        return true
    }
}

// A surface update and the return from eglSwapBuffers can arrive in either order.
// Hold at most one submitted frame. A resized/replaced surface owns a new gate.
internal class Presentation<T:Any>{
    var pending:T?=null
        private set
    private var swapped=false
    private var latched=false
    fun begin(value:T){
        check(pending==null)
        pending=value
        swapped=false
        latched=false
    }
    fun swapComplete():T?{swapped=true;return takeReady()}
    fun textureUpdated():T?{latched=true;return takeReady()}
    private fun takeReady():T?{
        if(!swapped || !latched)return null
        return pending.also{pending=null}
    }
}

internal fun orbitPose(start:Pose,dx:Float,dy:Float)=start.copy(
    yaw=start.yaw+dx*.011f,
    pitch=(start.pitch+dy*.008f).coerceIn(.03f,1.565f),
    driving=false
)
