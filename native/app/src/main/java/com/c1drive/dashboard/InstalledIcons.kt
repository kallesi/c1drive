package com.c1drive.dashboard

import android.content.ComponentName
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import java.util.concurrent.Executors

/** One background decoder. 48 theme-independent masks occupy at most 768 KiB. */
internal class InstalledIcons(private val pm:PackageManager) {
    private val worker=Executors.newSingleThreadExecutor()
    private val main=Handler(Looper.getMainLooper())
    private val masks=LruCache<String,Bitmap>(48)
    private val loading=mutableMapOf<String,MutableList<Glyph>>()

    fun bind(view:Glyph,key:String,component:String){
        masks.get(key)?.let { view.showMask(key,it);return }
        loading[key]?.let { it.add(view);return }
        loading[key]=mutableListOf(view)
        worker.execute {
            val mask=try {
                val id=ComponentName.unflattenFromString(component)!!
                val drawable=pm.getActivityIcon(id)
                if(Build.VERSION.SDK_INT>=33 && drawable is AdaptiveIconDrawable)
                    drawable.monochrome?.let { render(it,true) } ?: render(drawable,false)
                else render(drawable,false)
            } catch(_:Exception){ null } // App removed, disabled or malformed.
            main.post {
                val views=loading.remove(key) ?: return@post
                if(mask!=null){
                    masks.put(key,mask)
                    views.forEach { it.showMask(key,mask) }
                }
            }
        }
    }

    private fun render(icon:Drawable,mono:Boolean):Bitmap? {
        val size=64
        val image=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888)
        val aspect=icon.intrinsicWidth.coerceAtLeast(1).toFloat()/icon.intrinsicHeight.coerceAtLeast(1)
        val x=((size-size*minOf(1f,aspect))/2).toInt()
        val y=((size-size*minOf(1f,1/aspect))/2).toInt()
        icon.setBounds(x,y,size-x,size-y)
        icon.draw(Canvas(image))
        val data=IntArray(size*size)
        image.getPixels(data,0,size,0,0,size,size)
        if(!iconMask(data,mono))return null
        image.setPixels(data,0,size,0,0,size,size)
        return image
    }

    fun close(){
        loading.clear()
        worker.shutdownNow()
        masks.evictAll()
    }
}
