package com.c1drive.dashboard

/** A short ramp of cool neutrals and satin paint tones for the home view.
 * Keep the original alpha at the silhouette, including antialiased edges.
 * The tables are built once per paint change on the rendering worker.
 */
internal class Illustration(paint: Int) {
    private val body = IntArray(256)
    private val glass = IntArray(256)
    private val trim = IntArray(256)

    init {
        for (i in 0..255) {
            val brightness = (i * 6 + ((i + 14) / 28 * 28) * 4) / 10
            body[i] = when {
                brightness < 34 -> mix(0x0b121e, paint, brightness)
                brightness < 150 -> mix(0x0b121e, paint, 34 + (brightness - 34) * 192 / 116)
                else -> mix(mix(0x0b121e,paint,226),0xf3f8ff,(brightness-150)*2)
            }
            glass[i] = mix(0x0a101b,0x596d86,brightness*3/4)
            trim[i] = mix(0x0a0e17,0xeaf0fa,brightness)
        }
    }

    private fun mix(a: Int,b: Int,t: Int): Int {
        fun channel(s: Int) = ((((a ushr s) and 255)*(255-t) + ((b ushr s) and 255)*t)/255) shl s
        return channel(16) or channel(8) or channel(0)
    }

    fun shade(pixel:Int, upper:Boolean):Int {
        val alpha=pixel and -0x1000000
        if(alpha==0)return 0
        val r=pixel ushr 16 and 255
        val g=pixel ushr 8 and 255
        val b=pixel and 255
        val l=(r+2*g+b)/4
        val color=when {
            b-r>18 && b-g>8 -> body[(b*3+l)/4]
            upper && r-g<28 -> glass[l]
            r-g>48 && r-b>48 -> mix(0x420f20,0xff5564,r)
            else -> trim[l]
        }
        return alpha or color
    }
}
