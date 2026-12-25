package com.c1drive.dashboard

import org.junit.Assert.*
import org.junit.Test

class TripTest {
    @Test fun obdPriorityIncludingZero(){
        assertEquals(31.0,speedKmh(31.0,3000,10.0),0.0)
        assertEquals(0.0,speedKmh(0.0,0,10.0),0.0)
    }
    @Test fun gpsFallback(){
        assertEquals(36.0,speedKmh(Double.NaN,0,10.0),0.0)
        assertEquals(36.0,speedKmh(65.0,3001,10.0),0.0)
        assertTrue(speedKmh(65.0,3001,Double.NaN).isNaN())
    }
    @Test fun fiveBandsAndPark(){
        val m=Motion()
        assertEquals(listOf(0,0,0,1,1,2,2,3,3,4,4,5,5),
            listOf(Double.NaN,0.0,.8,1.0,14.9,15.0,34.9,35.0,59.9,60.0,89.9,90.0,170.0).map(m::band))
    }
    @Test fun limitsCannotCross(){
        var m=Motion()
        repeat(40){ m=m.adjust(0,5).adjust(2,-5).adjust(3,5) }
        assertEquals(listOf(30,35,40,180),m.limits)
        for(i in 1..5)assertEquals(i,m.band(m.preview(i)))
    }
    @Test fun rejectsNoise(){
        val t=Trip()
        t.sample(1,1,0.3,1f)
        t.sample(1001,1001,20.0,90f)
        t.sample(1101,7000,20.0,5f)
        t.sample(7000,7000,Double.NaN,5f)
        assertEquals(0.0,t.peak,0.0)
        assertEquals(0.0,t.meters,0.0)
    }
    @Test fun integratesSpeed(){
        val t=Trip()
        t.sample(1000,1000,5.0,5f)
        t.sample(2000,2000,15.0,5f)
        assertEquals(10.0,t.meters,0.0)
        assertEquals(10.0,t.average,0.0)
        assertEquals(15.0,t.peak,0.0)
        assertEquals(1000L,t.movingMs)
    }
    @Test fun noBridgingGaps(){
        val t=Trip()
        t.sample(1000,1000,10.0,5f)
        t.sample(11000,11000,12.0,5f)
        t.pause()
        t.sample(12000,12000,17.0,5f)
        assertEquals(0.0,t.meters,0.0)
        t.reset()
        assertEquals(0.0,t.peak,0.0)
        assertTrue(t.speed.isNaN())
    }
}
