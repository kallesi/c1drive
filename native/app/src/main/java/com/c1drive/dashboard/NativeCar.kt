package com.c1drive.dashboard

import android.app.ActivityManager
import android.content.Context
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.util.Log

internal fun Context.renderBudget():RenderBudget {
    val manager=getSystemService(ActivityManager::class.java)
    val info=ActivityManager.MemoryInfo()
    manager.getMemoryInfo(info)
    return budget(info.totalMem shr 20,manager.isLowRamDevice)
}

// All EGL operations, including teardown, run on the same worker.
internal object NativeCar {
    private var loaded=false
    private var disabled=false
    private external fun draw(assets:AssetManager,bitmap:Bitmap,model:Int,doors:Int,
        paint:Int,yaw:Float,pitch:Float,projection:Float):Boolean
    private external fun release()

    fun clear(){if(loaded)runCatching{release()}}
    fun image(assets:AssetManager,pose:Pose,w:Int,h:Int):Bitmap? {
        if(disabled)return null
        try {
            if(!loaded){
                System.loadLibrary("c1render")
                loaded=true
            }
            val model=when(pose.model){"Aygo"->2;"107"->3;else->1}
            val target=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
            if(draw(assets,target,model,if(pose.doors=="5")4 else 5,satin(pose.paint),
                    pose.yaw,pose.pitch,pose.projection(w,h)))return target
            target.recycle()
        }catch(e:LinkageError){
            Log.w("C1Render","Native renderer unavailable",e)
        }
        disabled=true
        clear()
        Log.w("C1Render","Switching to software rendering")
        return null
    }
}
