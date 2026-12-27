package com.c1drive.dashboard

import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.RadialGradientPaint
import java.awt.RenderingHints
import java.awt.geom.*
import java.awt.image.BufferedImage
import java.io.File
import java.util.Calendar
import javax.imageio.ImageIO
import kotlin.math.*

// Desktop export. Reuse Android's projection, materials, software rasterizer
// and scenery. The dashboard plates are Android screenshots without the car.
private class DesktopInk(val g:Graphics2D):SceneInk {
    override fun triangle(x:Float,base:Float,r:Float,height:Float,color:Int){
        g.color=Color(color,true)
        g.fill(Path2D.Float().apply{
            moveTo(x-r,base);lineTo(x,base-height);lineTo(x+r,base);closePath()
        })
    }
    override fun disk(x:Float,y:Float,r:Float,color:Int){
        g.color=Color(color,true);g.fill(Ellipse2D.Float(x-r,y-r,2*r,2*r))
    }
    override fun box(x:Float,y:Float,w:Float,h:Float,color:Int){
        g.color=Color(color,true);g.fill(Rectangle2D.Float(x,y,w,h))
    }
    override fun line(x:Float,y:Float,u:Float,v:Float,size:Float,color:Int){
        g.color=Color(color,true);g.stroke=BasicStroke(size,BasicStroke.CAP_BUTT,BasicStroke.JOIN_ROUND)
        g.draw(Line2D.Float(x,y,u,v))
    }
}

private fun drawCar(g:Graphics2D,model:BufferedImage,pose:Pose){
    g.translate(545,0);g.scale(-1.0,1.0)
    val ground=g.create() as Graphics2D
    val k=pose.projection(545,365).toDouble()
    ground.translate(272.5,182.5+k*.69*cos(pose.pitch))
    ground.scale(k,k*max(.075f,sin(pose.pitch)))
    ground.rotate(pose.yaw.toDouble())
    fun contact(x:Double,z:Double,w:Double,h:Double,alpha:Int){
        val pen=ground.create() as Graphics2D
        pen.translate(x,z);pen.scale(w,h)
        pen.paint=RadialGradientPaint(0f,0f,1f,floatArrayOf(0f,.59f,1f),
            arrayOf(Color(7,11,18,alpha),Color(7,11,18,alpha*3/5),Color(7,11,18,0)))
        pen.fill(Ellipse2D.Double(-1.0,-1.0,2.0,2.0))
        pen.dispose()
    }
    contact(0.0,0.0,2.1,1.14,126)
    contact(-.1,0.0,1.82,.9,160)
    for(side in intArrayOf(-1,1)){
        contact(-1.317,.697*side,.36,.25,205)
        contact(1.104,.697*side,.36,.25,205)
    }
    ground.dispose()
    g.drawImage(model,0,0,545,365,null)
}

fun main(args:Array<String>){
    val dir=File(args[0])
    val renderer=Rasterizer{File("native/app/src/main/assets",it).inputStream()}
    val wheel=BufferedImage(WheelPlane.SIZE,WheelPlane.SIZE,BufferedImage.TYPE_INT_ARGB)
    wheel.setRGB(0,0,wheel.width,wheel.height,WheelPlane.pixels,0,wheel.width)
    val road=DriveScene(545,365,"light" in args.drop(3))
    val now=Calendar.getInstance().apply{set(Calendar.HOUR_OF_DAY,args[1].toInt());set(Calendar.MINUTE,args[2].toInt())}
    val sun=skyAt(now,null,null)
    for(orbit in if("drive" in args.drop(3))listOf(false) else listOf(false,true)){
        val tag=if(orbit)"orbit" else "drive"
        val plate=ImageIO.read(File(dir,if(orbit)"sceneplate1.png" else "sceneplate0.png"))
        val count=if(orbit)125 else 160
        val car=BufferedImage(1090,730,BufferedImage.TYPE_INT_ARGB)
        for(i in 0 until count){
            val angle=2*PI*i/count
            val pose=Pose(if(orbit)(DRIVE_YAW+.58*sin(angle)).toFloat() else DRIVE_YAW,
                if(orbit)(DRIVE_PITCH+.09*sin(angle*2)).toFloat() else DRIVE_PITCH,
                "C1","5",0xff328aff.toInt(),driving=!orbit)
            if(i==0 || orbit)car.setRGB(0,0,1090,730,renderer.draw(pose,1090,730),0,1090)
            val image=BufferedImage(1024,600,BufferedImage.TYPE_INT_RGB)
            val g=image.createGraphics()
            g.drawImage(plate,0,0,null)
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,RenderingHints.VALUE_STROKE_PURE)
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            g.translate(227,49)
            g.clipRect(0,0,545,365)
            if(!orbit)road.draw(DesktopInk(g),96.0*i/count,sun)
            val view=g.transform
            drawCar(g,car,pose)
            val plane=WheelPlane(545,365,pose)
            if(plane.opacity>0f){
                g.composite=java.awt.AlphaComposite.SrcOver.derive(plane.opacity)
                fun rim(x:Float,y:Float){
                    g.transform=view
                    g.translate(x.toDouble(),y.toDouble())
                    g.transform(AffineTransform(plane.xx,plane.yx,0f,plane.yy,0f,0f))
                    g.rotate(Math.toRadians(WheelPlane.degrees(if(orbit)0.0 else 96.0*i/count).toDouble()))
                    g.drawImage(wheel,-wheel.width/2,-wheel.height/2,null)
                }
                rim(plane.frontX,plane.frontY)
                rim(plane.rearX,plane.rearY)
            }
            g.dispose()
            ImageIO.write(image,"png",File(dir,"$tag$i.png"))
        }
    }
}
