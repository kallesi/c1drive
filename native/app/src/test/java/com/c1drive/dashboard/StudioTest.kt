package com.c1drive.dashboard

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class StudioTest {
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
