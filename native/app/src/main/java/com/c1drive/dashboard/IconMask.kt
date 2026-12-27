package com.c1drive.dashboard

import kotlin.math.abs

/** Keep silhouette transparency and translate internal colour differences into ink density. */
internal fun iconMask(pixels:IntArray,mono:Boolean=false):Boolean {
    val counts=HashMap<Int,Int>()
    for(p in pixels) if(p ushr 24 >= 128){
        val bin=p and 0xf0f0f0
        counts[bin]=(counts[bin]?:0)+1
    }
    val base=counts.maxByOrNull{it.value}?.key ?: return false
    val solid=counts.values.sum()>pixels.size*0.94
    var detail=0
    for(i in pixels.indices){
        val p=pixels[i]
        val alpha=p ushr 24
        val bin=p and 0xf0f0f0
        val delta=maxOf(abs((bin shr 16)-(base shr 16)),abs((bin shr 8 and 255)-(base shr 8 and 255)),abs((bin and 255)-(base and 255)))
        if(delta>=32 && alpha>=128)detail++
        val density=if(mono)255 else 255-(delta*2).coerceAtMost(220)
        pixels[i]=((alpha*density/255) shl 24) or 0xffffff
    }
    // Never present a solid, featureless square as a logo.
    return !solid || (!mono && detail>pixels.size/100)
}
