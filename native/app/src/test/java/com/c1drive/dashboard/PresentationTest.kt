package com.c1drive.dashboard

import org.junit.Assert.*
import org.junit.Test

class PresentationTest {
    @Test fun waitForTextureBeforeShowingRoad(){
        val gate=Presentation<Pose>()
        val pose=drivePose("C1","5",0)
        gate.begin(pose)
        assertNull(gate.swapComplete())
        assertSame(pose,gate.textureUpdated())
        assertNull(gate.pending)
        assertNull(gate.textureUpdated())
    }
    @Test fun earlyLatchWaitsForSwapAndIsNotReused(){
        val gate=Presentation<Int>()
        gate.begin(1)
        assertNull(gate.textureUpdated())
        assertEquals(1,gate.swapComplete())
        gate.begin(2)
        assertNull(gate.swapComplete())
        assertEquals(2,gate.textureUpdated())
    }
    @Test(expected=IllegalStateException::class)
    fun noSecondFrameInFlight(){
        val gate=Presentation<Int>()
        gate.begin(0)
        gate.begin(1)
    }
}
