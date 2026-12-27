package com.c1drive.dashboard

import org.junit.Assert.*
import org.junit.Test

class DashboardFeaturesTest {
    @Test fun standardModeIgnoresSavedOverrides(){
        val f=DashboardFeatures(false,true,true,true)
        assertTrue(f.model && f.orbit && f.media)
    }
    @Test fun logoModeSkipsRenderingAndCanKeepMedia(){
        val f=DashboardFeatures(true,true,false,false)
        assertFalse(f.model || f.orbit)
        assertTrue(f.media)
    }
    @Test fun rotationAndMediaAreIndependent(){
        val f=DashboardFeatures(true,false,true,false)
        assertTrue(f.model && f.media && !f.orbit)
        val g=DashboardFeatures(true,false,false,true)
        assertTrue(g.model && g.orbit && !g.media)
    }
}
