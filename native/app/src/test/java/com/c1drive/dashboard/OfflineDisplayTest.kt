package com.c1drive.dashboard

import org.junit.Assert.*
import org.junit.Test

class OfflineDisplayTest {
    @Test fun warningUsesDisplayedUnits(){
        assertFalse(overLimit(80.4,80.0,false))
        assertTrue(overLimit(80.6,80.0,false))
        assertFalse(overLimit(81.0,80.0,true))
        assertTrue(overLimit(82.0,80.0,true))
    }
    @Test fun missingSpeedAndDisabledLimitStayQuiet(){
        assertFalse(overLimit(Double.NaN,60.0,false))
        assertFalse(overLimit(140.0,0.0,true))
    }
    @Test fun horizontalDragTurnsInBothDirectionsWithoutTilting(){
        val home=drivePose("107","3",123)
        for(dx in listOf(-100f,0f,100f)){
            val pose=orbitPose(home,dx,0f)
            assertEquals(home.yaw+dx*.011f,pose.yaw,.00001f)
            assertEquals(home.pitch,pose.pitch,0f)
        }
        assertEquals(home.yaw,orbitPose(home,0f,50f).yaw,0f)
    }
    @Test fun orbitReturnsToAlignedView(){
        val home=drivePose("107","3",123)
        val drag=orbitPose(home,190f,300f)
        assertEquals(1.565f,drag.pitch,0f)
        assertEquals(.03f,orbitPose(home,0f,-300f).pitch,0f)
        assertEquals(0.0,alignedRoadSpeed(drag,50.0),0.0)
        assertEquals(0.0,alignedRoadSpeed(cameraFrame(drag,home,.9f),50.0),0.0)
        assertEquals(50.0,alignedRoadSpeed(cameraFrame(drag,home,1f),50.0),0.0)
    }
}
