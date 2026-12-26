package com.c1drive.dashboard

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class StudioTest {
    @Test fun everyShowroomModelHasMatchingTransparentFloorView() {
        for(model in listOf("C1","107","Aygo")) for(style in listOf("three","five")){
            for(floor in listOf(false,true)){
                val suffix=if(floor)"Floor" else ""
                val file=File("src/main/assets/showroom/$model$style$suffix.webp")
                val bytes=file.inputStream().use{stream->ByteArray(30).also{java.io.DataInputStream(stream).readFully(it)}}
                assertEquals("WEBPVP8X",String(bytes,8,8))
                assertTrue(bytes[20].toInt() and 16 != 0)
                fun dimension(at:Int)=1+(bytes[at].toInt() and 255)+256*(bytes[at+1].toInt() and 255)
                assertEquals(if(floor)624 else 1248,dimension(24))
                assertEquals(if(floor)384 else 768,dimension(27))
            }
        }
    }

    @Test fun cameraFitsEveryOrientation() {
        for(yaw in 0..360 step 5) for(pitch in 0..90 step 5){
            val pose=Pose(Math.toRadians(yaw.toDouble()).toFloat(),Math.toRadians(pitch.toDouble()).toFloat(),"C1","5",0)
            val k=pose.projection(545,318)
            // All camera angles use the Trip framing, including manual orbit.
            assertTrue(k in (65f*.83f)..(139f*.83f))
            assertEquals(2*k,pose.projection(1090,636),.001f)
        }
    }

    @Test fun artworkFitsAndTiresTouchShadows() {
        for (model in listOf("C1","Aygo","107")) {
            // Android restricts the compile classpath. Read PNG alpha via the test JVM.
            val image = Class.forName("javax.imageio.ImageIO").getMethod("read",File::class.java)
                .invoke(null, File("src/main/assets/$model.png"))
            val width = image.javaClass.getMethod("getWidth").invoke(image) as Int
            val height = image.javaClass.getMethod("getHeight").invoke(image) as Int
            val rgb = image.javaClass.getMethod("getRGB",Integer.TYPE,Integer.TYPE)
            assertEquals(StudioFrame.WIDTH, width)
            for (five in listOf(true,false)) {
                val frame = StudioFrame.forCar(model,five)
                assertTrue(frame.top >= 0 && frame.bottom <= height)
                fun opaque(x:Int, y:Int) = (rgb.invoke(image,x,y) as Int) ushr 24 > 128
                for (x in 0 until width) {
                    val seam = if(model!="C1") 627 else if(x<StudioFrame.SPLIT_X)
                        StudioFrame.LEFT_SEAM else StudioFrame.RIGHT_SEAM
                    assertFalse(opaque(x,seam))
                }
                for ((x,y) in listOf(frame.rearX to frame.rearY,745 to frame.frontY,1054 to frame.farY)) {
                    assertTrue("$model $five $x", opaque(x,frame.top+y-6))
                }
            }
        }
    }
}
