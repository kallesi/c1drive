package com.c1drive.dashboard

import org.junit.Assert.*
import org.junit.Test

class PerformanceTest {
    @Test fun smallDevicesUseBoundedCaches(){
        assertEquals(24,budget(4096,true).fps)
        assertEquals(3,budget(1024,false).cacheMb)
        assertEquals(RenderBudget(30,384,5),budget(2048,false))
        assertEquals(60,budget(3900,false).fps)
    }
    @Test fun pacingRespectsRefreshAndBudget(){
        for(rate in listOf(20,24,30,45,60)){
            val clock=FramePacer(30)
            val frames=(0L until 60L).count{clock.due(1000000000L+it*1000000000L/60L,rate)}
            assertEquals(minOf(rate,30),frames)
        }
    }
    @Test fun noCatchUpAfterPause(){
        val clock=FramePacer(24)
        assertTrue(clock.due(100L,60))
        assertTrue(clock.due(60000000000L,60))
        assertFalse(clock.due(60000000001L,60))
        clock.reset()
        assertTrue(clock.due(60000000002L,60))
    }
    @Test fun shortestTurnAndNoRoadBeforeArrival(){
        val end=drivePose("C1","5",0)
        val start=end.copy(yaw=end.yaw+6.1f,driving=false)
        val half=cameraFrame(start,end,.5f)
        assertTrue(half.yaw>start.yaw && half.yaw-start.yaw<.1f)
        assertEquals(0.0,alignedRoadSpeed(half,50.0),0.0)
        assertEquals(end,cameraFrame(start,end,1f))
    }
}
