package com.c1drive.dashboard

import android.app.ActivityManager
import android.content.Context
import android.content.res.AssetManager
import android.view.Surface
import android.util.Log

internal fun Context.renderBudget():RenderBudget {
    val manager=getSystemService(ActivityManager::class.java)
    val info=ActivityManager.MemoryInfo()
    manager.getMemoryInfo(info)
    return budget(info.totalMem shr 20,manager.isLowRamDevice)
}

// Accessed only by the serial render worker. Each handle is scoped to one Surface.
internal class NativeCar(private val target:Surface) {
    private var handle=0L
    private external fun open(surface:Surface):Long
    private external fun present(handle:Long,assets:AssetManager,w:Int,h:Int,model:Int,doors:Int,
        paint:Int,yaw:Float,pitch:Float,projection:Float):Boolean
    private external fun release(handle:Long)

    fun submit(assets:AssetManager,pose:Pose,w:Int,h:Int):Boolean {
        if(!target.isValid)return false
        return try {
            if(handle==0L){
                System.loadLibrary("c1render")
                handle=open(target)
            }
            val model=when(pose.model){"Aygo"->2;"107"->3;else->1}
            handle!=0L && present(handle,assets,w,h,model,if(pose.doors=="5")4 else 5,
                satin(pose.paint),pose.yaw,pose.pitch,pose.projection(w,h))
        }catch(e:LinkageError){
            Log.w("C1Render","Native renderer unavailable",e)
            false
        }catch(e:RuntimeException){
            Log.w("C1Render","Window unavailable",e)
            false
        }
    }

    fun close(){
        try {
            if(handle!=0L)release(handle)
        }finally{
            handle=0L
            target.release()
        }
    }
}
