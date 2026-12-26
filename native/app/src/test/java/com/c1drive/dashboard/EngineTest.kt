package com.c1drive.dashboard

import org.junit.Test
import org.junit.Assert.*

class EngineTest {
    @Test fun gpsOffersCruisingGearsButNeverInfersEngagedGear(){
        for((i,kmh) in listOf(10.0,30.0,42.0,54.0,75.0).withIndex()){
            assertEquals(i+1,Engine.suggestedGear(kmh))
            assertNull(Engine.obdGear(false,kmh,2000.0,0,0,1.0))
        }
        for(v in listOf(Double.NaN,Double.POSITIVE_INFINITY,-1.0,0.0,4.9))assertNull(Engine.suggestedGear(v))
    }
    @Test fun gpsSuggestionResistsBoundaryJitter(){
        val edge=1.7*Engine.ratios[3]
        assertEquals(3,Engine.suggestedGear(edge+1,previous=3))
        assertEquals(4,Engine.suggestedGear(edge-1,previous=4))
        assertEquals(3,Engine.suggestedGear(edge-2,previous=4))
        assertEquals(4,Engine.suggestedGear(edge+2,previous=3))
    }
    @Test fun shiftSwitchRequiresBothFreshObdReadings(){
        val gear=Engine.obdGear(true,59.0,2631.0,0,3000,1.0)
        assertEquals("3",gear)
        assertTrue(Engine.hintsEnabled(gear))
        assertFalse(Engine.hintsEnabled(gear,true))
        for(stale in listOf(Engine.obdGear(true,59.0,2631.0,3001,0,1.0),
                Engine.obdGear(true,59.0,2631.0,0,3001,1.0),
                Engine.obdGear(true,59.0,Double.NaN,0,0,1.0),
                Engine.obdGear(true,Double.NaN,2631.0,0,0,1.0))){
            assertNull(stale)
            assertFalse(Engine.hintsEnabled(stale))
        }
    }

    @Test fun rpm(){assertEquals(2000.0,Engine.decode(1,"010C\r41 0C 1F 40>"))}
    @Test fun speed(){assertEquals(100.0,Engine.decode(0,"SEARCHING...\r410D64"))}
    @Test fun temperature(){assertEquals(90.0,Engine.decode(2,"410582"))}
    @Test fun intake(){assertEquals(-10.0,Engine.decode(6,"410F1E"))}
    @Test fun throttle(){assertEquals(100.0,Engine.decode(5,"4111FF"))}
    @Test fun load(){assertEquals(0.0,Engine.decode(4,"410400"))}
    @Test fun voltage(){assertEquals(14.2,Engine.decode(3,"ATRV\r14.2V\r>"))}
    @Test fun trims(){
        assertEquals(-12.5,Engine.decode(7,"410670"))
        assertEquals(12.5,Engine.decode(8,"410790"))
    }
    @Test fun malformed(){
        for(s in listOf("","NO DATA","STOPPED","?","410CFF","410CYY00","41 0C 1F0","7E8100A410C00"))
            assertNull(Engine.decode(1,s))
        assertNull(Engine.decode(3,"13.1"))
        assertNull(Engine.codes("NO DATA"))
    }
    @Test fun can(){assertEquals(80.0,Engine.decode(0,"7E8 03 41 0D 50 00 00 00 00"))}
    @Test fun trouble(){assertEquals(listOf("P0300","P0171"),Engine.codes("43 02 03 00 01 71"))}
    @Test fun multiFrame(){
        val expected=listOf("P0301","P0171","P0217","P0420")
        assertEquals(expected,Engine.codes("7E8100A430403010171\r7E82102170420000000"))
        assertEquals(expected,Engine.codes("0:430403010171\r1:02170420"))
        assertNull(Engine.codes("7E8100A430403010171\r7E82202170420"))
    }
    @Test fun noFault(){assertEquals(emptyList<String>(),Engine.codes("4300"))}
    @Test fun neutral(){
        assertEquals("N",Engine.gear(0.0,850.0))
        assertEquals("N",Engine.gear(62.0,700.0))
        assertEquals("N",Engine.gear(Double.NaN,2000.0))
    }
    @Test fun gears(){
        listOf(16.7,30.9,45.2,57.6,69.6).forEachIndexed{i,v->
            assertEquals((i+1).toString(),Engine.gear(v,2000.0))
            assertEquals((i+1).toString(),Engine.gear(v*1.1,2000.0,1.1))
        }
    }
    @Test fun shiftLabels(){
        assertEquals("↑ Shift up",Engine.shiftHint("3",2600.0))
        assertEquals("↓ Shift down",Engine.shiftHint("4",1399.0))
        for((gear,rpm) in listOf("N" to 3300.0,"5" to 2800.0,"1" to 990.0,"3" to 1400.0))
            assertEquals("",Engine.shiftHint(gear,rpm))
    }
    @Test fun shift(){
        assertEquals(" ↑",Engine.shift("3",2600.0))
        assertEquals("",Engine.shift("5",2900.0))
        assertEquals(" ↓",Engine.shift("3",1399.0))
        assertEquals("",Engine.shift("1",900.0))
        assertEquals("",Engine.shift("N",3000.0))
    }
    @Test fun simulation(){
        val gears=(0..63).map{Engine.simulate(it.toDouble(),false)}.map{Engine.gear(it[0],it[1])}.toSet()
        assertEquals(setOf("N","1","2","3","4","5"),gears)
        assertTrue(Engine.simulate(0.0,true)[2]>100)
    }
}
