package com.c1drive.dashboard

import org.junit.Assert.*
import org.junit.Test

class IconMaskTest {
    @Test fun opaqueLogoKeepsContrast(){
        val data=IntArray(100){if(it<30)0xffffffff.toInt() else 0xff1272ab.toInt()}
        assertTrue(iconMask(data))
        assertTrue((data.last() ushr 24)-(data.first() ushr 24)>150)
        assertTrue(data.all{(it and 0xffffff)==0xffffff})
    }
    @Test fun similarBrightnessDifferentColors(){
        val data=IntArray(100){if(it<30)0xffff0000.toInt() else 0xff008200.toInt()}
        assertTrue(iconMask(data))
        assertNotEquals(data.first(),data.last())
    }
    @Test fun preservesAlpha(){
        val data=intArrayOf(0,0x40112233,0xffeeeeee.toInt())
        assertTrue(iconMask(data,true))
        assertEquals(listOf(0,64,255),data.map{it ushr 24})
    }
    @Test fun blankOrSolidIconsUseFallback(){
        assertFalse(iconMask(IntArray(100)))
        assertFalse(iconMask(IntArray(100){-1}))
    }
}
