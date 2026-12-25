package com.c1drive.dashboard

import org.junit.Assert.*
import org.junit.Test

class PrimaryStyleTest {
    @Test fun previousDefaults(){
        assertEquals(PrimaryStyle.CARPLAY,PrimaryStyle.restore("",false))
        assertEquals(PrimaryStyle.APP,PrimaryStyle.restore("",true))
    }
    @Test fun replacementKeepsBrand(){
        for(style in listOf(PrimaryStyle.CARPLAY,PrimaryStyle.ANDROID_AUTO)){
            assertEquals(style.label,PrimaryStyle.restore(style.name,true).title("ZLink"))
        }
    }
    @Test fun unbrandedStyles(){
        for(style in listOf(PrimaryStyle.APP,PrimaryStyle.TEXT)){
            assertEquals("ZLink",style.title("ZLink"))
            assertEquals("Choose app",style.title(null))
        }
    }
    @Test fun receiverOrder(){
        val aa=PrimaryStyle.ANDROID_AUTO
        assertTrue(aa.receiverRank("Android Auto","")<aa.receiverRank("ZLink5",""))
        assertTrue(aa.receiverRank("ZLink5","")<aa.receiverRank("CPLink",""))
        assertEquals(-1,aa.receiverRank("Clock",""))
        assertEquals(0,PrimaryStyle.CARPLAY.receiverRank("CP Link",""))
    }
}
