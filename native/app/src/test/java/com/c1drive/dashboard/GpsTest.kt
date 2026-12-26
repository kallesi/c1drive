package com.c1drive.dashboard

import org.junit.Assert.*
import org.junit.Test

class GpsTest {
    @Test fun noSpeedDoesNotMeanNoPosition(){
        assertEquals(FixQuality.POSITION,fixQuality(100,5f,null,null))
        assertEquals(FixQuality.READY,fixQuality(100,5f,0f,null))
    }
    @Test fun unreliableFixesCannotSupplySpeed(){
        assertEquals(FixQuality.STALE,fixQuality(4001,5f,10f,null))
        assertEquals(FixQuality.WEAK,fixQuality(1,null,10f,null))
        assertEquals(FixQuality.WEAK,fixQuality(1,36f,10f,null))
        assertEquals(FixQuality.UNSTABLE,fixQuality(1,10f,10f,3.5f))
        assertEquals(FixQuality.UNSTABLE,fixQuality(1,10f,Float.NaN,null))
    }
    @Test fun manualPacesDoNotRequireSpeed(){
        for(i in 1..5)assertEquals(i,Motion().band(sceneSpeed(Double.NaN,true,true,i,true)))
        assertEquals(0.0,sceneSpeed(50.0,true,false,3,false),0.0)
    }
    @Test fun liveObdOverridesOfflineScene(){
        for(road in listOf(true,false)){
            assertEquals(0.0,sceneSpeed(0.0,false,road,5,false),0.0)
            assertEquals(48.0,sceneSpeed(48.0,false,road,5,false),0.0)
            assertEquals(0.0,sceneSpeed(48.0,false,road,5,true),0.0)
            assertTrue(sceneSpeed(Double.NaN,false,road,5,false).isNaN())
        }
    }
}
