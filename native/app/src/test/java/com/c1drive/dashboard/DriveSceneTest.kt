package com.c1drive.dashboard

import java.io.File
import java.util.*
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class DriveSceneTest {
    private fun time(hour:Int,month:Int=5) = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply{
        clear()
        set(2026,month,21,hour,0)
    }
    @Test fun offlineClock(){
        assertFalse(skyAt(time(1),null,null).day)
        assertTrue(skyAt(time(10),null,null).day)
        assertEquals(1f,skyAt(time(12),null,null).height,.001f)
        assertTrue(skyAt(time(9),null,null).phase<skyAt(time(15),null,null).phase)
    }
    @Test fun solarSeasonAndTimezone(){
        val helsinki=skyAt(time(12),60.17,24.94)
        assertTrue(helsinki.height>skyAt(time(12,11),60.17,24.94).height)
        val same=time(12).apply{timeInMillis;timeZone=TimeZone.getTimeZone("Europe/Helsinki")}
        assertEquals(helsinki.phase,skyAt(same,60.17,24.94).phase,.002f)
        assertTrue(skyAt(time(0),69.0,24.0).day)
        assertFalse(skyAt(time(12,11),69.0,24.0).day)
    }
    @Test fun roadAlignedToCamera(){
        for((w,h) in listOf(545 to 318,366 to 195,720 to 320,1280 to 480)){
            val scene=DriveScene(w,h,false)
            val car=drivePose("C1","5",0)
            val scale=car.projection(w,h)
            for(z in listOf(-1.2f,.697f,1.2f)){
                val dx=scene.x(1.104f,z)-scene.x(-1.317f,z)
                val dy=scene.y(1.104f,z)-scene.y(-1.317f,z)
                assertEquals(-2.421f*scale*cos(car.yaw),dx,.001f)
                assertEquals(2.421f*scale*sin(car.pitch)*sin(car.yaw),dy,.001f)
                assertTrue(dx<0 && dy>0)
            }
        }
    }
    @Test fun orbitAndDriveUseSameMesh(){
        val renderer=Rasterizer{File("src/main/assets",it).inputStream()}
        for(profile in listOf("C1","107","Aygo"))for(doors in listOf("3","5")){
            val car=drivePose(profile,doors,0xff328aff.toInt())
            val moving=renderer.draw(car,320,192,true).count{it!=0}
            val orbit=renderer.draw(car.copy(driving=false),320,192,true).count{it!=0}
            assertEquals(.83*.83,moving.toDouble()/orbit,.018)
        }
    }
    @Test fun reducedChroma(){
        val tone=satin(0xff328aff.toInt())
        assertTrue((tone and 255)-(tone ushr 16 and 255) in 90..140)
    }

    @Test fun rollingDistanceWrapsSeamlessly(){
        assertEquals(0f,WheelPlane.degrees(0.0),.001f)
        assertEquals(-48.75f,WheelPlane.degrees(1.0),.001f)
        assertEquals(WheelPlane.degrees(.25),WheelPlane.degrees(96.25),.001f)
    }
    @Test fun wheelsFollowBothAxles(){
        for((w,h) in listOf(545 to 318,366 to 195,720 to 320)){
            val plane=WheelPlane(w,h)
            val scene=DriveScene(w,h,false)
            val radius=.293f*drivePose("C1","5",0).projection(w,h)*cos(DRIVE_PITCH)
            assertEquals(scene.y(1.104f,.783f),plane.frontY+radius,.001f)
            assertEquals(scene.y(-1.317f,.783f),plane.rearY+radius,.001f)
            assertEquals(plane.yx/plane.xx,(plane.frontY-plane.rearY)/(plane.frontX-plane.rearX),.001f)
        }
    }
    @Test fun wheelFaceHasTransparentCorners(){
        val side=WheelPlane.SIZE
        val face=WheelPlane.pixels
        assertEquals(0,face.first())
        assertEquals(255,face[side/2] ushr 24)
        assertEquals(255,face[side*side/2+side/2] ushr 24)
    }
}
