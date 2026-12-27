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
