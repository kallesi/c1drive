package com.c1drive.dashboard

import org.junit.Assert.*
import org.junit.Test

class IllustrationTest {
    @Test fun preservesContourAndPaintSelection() {
        val blue=Illustration(0xff328aff.toInt())
        val red=Illustration(0xffe4464b.toInt())
        for(a in 0..255){
            val color=(a shl 24) or 0x2545a6
            assertEquals(a,blue.shade(color,false) ushr 24)
            if(a>0)assertNotEquals(blue.shade(color,false),red.shade(color,false))
        }
    }
    @Test fun glassStaysDarkAcrossPaints() {
        val reflection=0xffa5a9a9.toInt()
        val a=Illustration(0xff328aff.toInt())
        val b=Illustration(0xffe4464b.toInt())
        assertEquals(a.shade(reflection,true),b.shade(reflection,true))
        assertTrue(a.shade(reflection,true) and 255 < 100)
    }
}
