package com.c1drive.dashboard

import kotlin.math.roundToInt
/** Only totals are persisted. Samples use monotonic time and SI units. */
class Trip(var meters:Double=0.0,var movingMs:Long=0,var peak:Double=0.0){
    var speed=Double.NaN
        private set
    private var last=-1L
    val average get()=if(movingMs>0)meters*1000/movingMs else 0.0

    fun pause(){last=-1;speed=Double.NaN}
    fun reset(){pause();meters=0.0;movingMs=0;peak=0.0}
    fun expire(now:Long){if(now-last>4500)pause()}
    fun sample(ms:Long,now:Long,mps:Double,accuracy:Float){
        if(ms<=last || now-ms !in 0..4000 || !mps.isFinite() || mps !in 0.0..70.0 ||
            accuracy !in 0f..35f)return
        val current=if(mps<.9)0.0 else mps
        val dt=ms-last
        if(last>=0 && dt in 1..4500 && (speed>0 || current>0)){
            meters+=(current+speed)*dt/2000
            movingMs+=dt
        }
        speed=current
        peak=maxOf(peak,current)
        last=ms
    }
}

fun speedKmh(obd:Double,age:Long,gps:Double):Double =
    if(obd.isFinite() && age in 0..3000)obd else gps*3.6

class Motion(val limits:List<Int> = listOf(15,35,60,90)){
    init {
        require(limits.size==4 && limits.first()>=5 && limits.last()<=180 &&
            limits.zipWithNext().all{(a,b)->b-a>=5})
    }
    fun band(kmh:Double)=if(!kmh.isFinite() || kmh<1)0 else 1+limits.count{kmh>=it}
    fun adjust(index:Int,delta:Int):Motion{
        val low=if(index==0)5 else limits[index-1]+5
        val high=if(index==3)180 else limits[index+1]-5
        return Motion(limits.toMutableList().apply{this[index]=(this[index]+delta).coerceIn(low,high)})
    }
    fun preview(level:Int):Double=when(level){
        1 -> limits.first()*.65
        5 -> limits.last()+10.0
        else -> (limits[level-2]+limits[level-1])*.5
    }
}

/** Only the renderer may consume this value. Never feed decorative motion into Trip. */
fun sceneSpeed(measured:Double, manual:Boolean, road:Boolean, level:Int, adaptiveOff:Boolean):Double =
    when {
        manual && road -> listOf(10.0,25.0,45.0,70.0,95.0)[level.coerceIn(1,5)-1]
        manual || adaptiveOff -> 0.0
        else -> measured
    }

enum class FixQuality(val label:String){
    WAITING("Waiting for GPS"), STALE("Stale GPS fix"), WEAK("Low GPS accuracy"),
    POSITION("GPS · No speed"), UNSTABLE("GPS · Poor speed"), READY("GPS")
}

fun fixQuality(age:Long,accuracy:Float?,speed:Float?,speedError:Float?):FixQuality = when {
    age !in 0..4000 -> FixQuality.STALE
    accuracy==null || accuracy !in 0f..35f -> FixQuality.WEAK
    speed==null -> FixQuality.POSITION
    speed !in 0f..70f || (speedError!=null && speedError !in 0f..3f) -> FixQuality.UNSTABLE
    else -> FixQuality.READY
}

/** Compare the same rounded units shown on the dashboard and in preferences. */
internal fun overLimit(kmh:Double,limitKmh:Double,mph:Boolean):Boolean {
    if(!kmh.isFinite() || !limitKmh.isFinite() || limitKmh<=0)return false
    val factor=if(mph).621371 else 1.0
    return (kmh*factor).roundToInt()>(limitKmh*factor).roundToInt()
}
