package com.c1drive.dashboard

/** Continuous color transfer from the blue studio base. Retain the original
 * light gradients, highlights and transparency at panel edges. */
internal class Illustration(paint:Int) {
    private val red=paint ushr 16 and 255
    private val green=paint ushr 8 and 255
    private val blue=paint and 255

    fun shade(pixel:Int,upper:Boolean):Int {
        val alpha=pixel and -0x1000000
        if(alpha==0)return 0
        val r=pixel ushr 16 and 255
        val g=pixel ushr 8 and 255
        val b=pixel and 255
        val l=(r+2*g+b)/4
        // Feather the mask across reflections instead of snapping to flat colors.
        val delta=(b-r).coerceAtLeast(0)
        val mask=minOf(delta-8,2*(b-g)-6).coerceIn(0,30)
        val pigment=(delta*5/4).coerceAtMost(255-r)
        val specular=r+(delta*delta/1550)
        fun channel(value:Int,dye:Int,cool:Int):Int{
            val metal=(specular + pigment*dye/255).coerceAtMost(255)
            val neutral=if(upper) (value*3+l*cool)/10 else
                ((value*8+l*3)/10-3).coerceIn(0,255)
            return (neutral*(30-mask)+metal*mask+15)/30
        }
        return alpha or (channel(r,red,2) shl 16) or (channel(g,green,3) shl 8) or channel(b,blue,4)
    }
}
