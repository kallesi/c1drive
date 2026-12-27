@file:Suppress("DEPRECATION","MissingPermission")
package com.c1drive.dashboard

import android.app.*
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.*
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.graphics.*
import android.graphics.drawable.*
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.*
import android.util.TypedValue
import com.hoho.android.usbserial.driver.UsbSerialProber
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executors
import kotlin.math.*

class MainActivity:Activity(){
    private val prefs by lazy { getSharedPreferences("drive2",MODE_PRIVATE) }
    private fun get(k:String,d:String="")=prefs.getString(k,d)?:d
    private fun put(k:String,v:String){prefs.edit().putString(k,v).apply()}
    private fun on(k:String)=get(k)=="true"
    private val paint get()=Color.parseColor(get("paint","#328AFF"))
    private val tone get()=satin(if(get("theme")=="")paint else Color.parseColor(get("theme")))
    private val accent get()=tint(tone,white,.48f)
    private val vehicle get()=get("vehicle","C1")
    private val doors get()=get("doors","5")
    private val handler=Handler(Looper.getMainLooper())
    private lateinit var root:FrameLayout
    private var sx=1f
    private var sy=1f
    private val scale get()=min(sx,sy)
    private val left get()=84
    private var badge:Bitmap?=null
    private var badgeId=0
    private fun emblem(id:Int):Bitmap{
        if(badgeId!=id){
            val original=BitmapFactory.decodeResource(resources,id)
            val bounds=when(id){
                R.drawable.toyota->Rect(74,44,566,382)
                R.drawable.peugeot->Rect(184,40,430,292)
                else->Rect(175,40,466,299)
            }
            val cropped=Bitmap.createBitmap(original,bounds.left,bounds.top,bounds.width(),bounds.height())
            badge=Bitmap.createScaledBitmap(cropped,160,160*bounds.height()/bounds.width(),true)
            badgeId=id
        }
        return badge!!
    }
    private var page="Drive"
    private var mode="Offline"
    private var status="Offline"
    private var hot=false
    private var codes:List<String>?=null
    private var data=DoubleArray(9){Double.NaN}
    private val history=ArrayDeque<DoubleArray>()
    private var lastSample=0L
    @Volatile private var adapter:Adapter?=null
    private val workers=Executors.newCachedThreadPool()
    private val gauge by lazy { FloatingGauge(this){pulse()} }
    private var visible=false
    private var lastData=0L
    private var speedStamp=0L
    private var rpmStamp=0L
    private var suggestion:Int?=null
    private val updates=mutableListOf<()->Unit>()
    private val installedIcons by lazy { InstalledIcons(packageManager) }
    private data class App(val name:String,val id:String,val source:String){
        val glyph=appGlyph(name,id)
        val iconKey=if(glyph.startsWith("Initial") || glyph=="Apps") "$id@$source" else null
    }
    private fun bindApp(view:Glyph,app:App){
        view.bind(app.glyph,app.iconKey)
        app.iconKey?.let { installedIcons.bind(view,it,app.id) }
    }
    private var apps=listOf<App>()
    private val names=listOf("Speed","Engine speed","Coolant","Battery","Load","Throttle","Intake","Short trim","Long trim")
    private val units get()=listOf(if(on("mph"))"mph" else "km/h","rpm","°C","V","%","%","°C","%","%")
    private val diagnostics get()=Diagnostics(prefs.getString("diagnostics",null))
    private val features get()=DashboardFeatures(on("advanced"),on("logoOnly"),on("lockOrbit"),on("hideMedia"))
    private val enabled get()=on("diagnostics")
    private val live get()=enabled && mode!="Offline"

    private fun setDiagnostics(active:Boolean){
        if(active==enabled)return
        put("diagnostics",active.toString())
        if(active){
            render()
            return
        }
        pendingMode=""
        scanStop?.invoke()
        scanStop=null
        usbReceiver?.let{unregisterReceiver(it)}
        usbReceiver=null
        speedStamp=0
        lastData=0
        graphIndex=0
        connect("Offline","")
    }
    private fun value(i:Int):String{
        val n=if(i==0)roadSpeed() else data[i]
        if(!n.isFinite())return "—"
        if(i==3)return "%.1f".format(Locale.US,n)
        return (if(i==0 && on("mph"))n*.621371 else n).roundToInt().toString()
    }
    private fun migrate(){
        if(prefs.contains("migrated"))return
        runCatching {
            val f=getDatabasePath("RKStorage")
            if(f.exists())SQLiteDatabase.openDatabase(f.path,null,SQLiteDatabase.OPEN_READONLY).use { db ->
                db.rawQuery("SELECT value FROM catalystLocalStorage WHERE key=?",arrayOf("c1-drive")).use {
                    if(it.moveToFirst()){
                        val j=JSONObject(it.getString(0))
                        for(k in listOf("paint","vehicle","doors","hours12","scale","overlay","baud","mph","auto","address","mode"))
                            if(j.has(k))put(k,j.getString(k))
                        if(!j.optBoolean("eco",true))put("noEco","true")
                        val old=j.optJSONArray("shortcuts")
                        for(i in 0..3)old?.optString(i)?.takeIf{it.contains('/')}?.let{v->put("app$i",v)}
                    }
                }
            }
        }
        put("migrated","true")
    }
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        migrate()
        appearance=Appearance.restore(get("layout"),prefs.getString("appearance",null),prefs.getString("format",null))
        refreshDaylight()
        brightness()
        root=FrameLayout(this)
        setContentView(root)
        root.addOnLayoutChangeListener { _,l,t,r,b,ol,ot,or,ob ->
            if(r-l!=or-ol || b-t!=ob-ot){
                sx=(r-l)/1024f;sy=(b-t)/600f
                // Add children after the initial layout pass so a static dashboard draws immediately.
                root.post { render() }
            }
        }
        if(diagnostics.reconnect(on("auto"),get("mode"),get("address")))
            connect(get("mode"),get("address"))
    }
    override fun onWindowFocusChanged(focus:Boolean){
        super.onWindowFocusChanged(focus)
        if(focus)window.decorView.systemUiVisibility=5894
    }
    override fun onResume(){
        super.onResume()
        visible=true;gauge.hide()
        player.resume()
        if(!on("gpsAsked") && !precise && !on("noGPS"))askGPS() else gpsStart()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        handler.post(tick)
        workers.execute{
            val list=packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)
                .filter{it.activityInfo.packageName!=packageName}.map{
                    App(it.loadLabel(packageManager).toString(),ComponentName(it.activityInfo.packageName,it.activityInfo.name).flattenToString(),it.activityInfo.applicationInfo.sourceDir.orEmpty())
                }.sortedBy{it.name.lowercase()}
            runOnUiThread{if(!isDestroyed && apps!=list){apps=list;if(page!="Drive" || primaryStyle in listOf(PrimaryStyle.APP,PrimaryStyle.TEXT) || (0..3).any{get("app$it")!=""})render()}}
        }
    }
    override fun onPause(){
        visible=false
        cleaning?.dismiss()
        player.pause();gpsStop();trip.pause();saveTrip()
        updates.forEach{it()}
        handler.removeCallbacks(tick)
        super.onPause()
    }
    override fun onTrimMemory(level:Int){
        super.onTrimMemory(level)
        if(level>=android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)CarView.trim()
    }
    override fun onDestroy(){
        scanStop?.invoke();usbReceiver?.let{unregisterReceiver(it)}
        adapter?.let{a->workers.execute{a.close()}}
        adapter=null
        gauge.hide()
        handler.removeCallbacksAndMessages(null)
        installedIcons.close()
        workers.shutdown()
        super.onDestroy()
    }
    override fun onNewIntent(intent:Intent){super.onNewIntent(intent);go("Drive")}
    override fun onBackPressed(){if(page!="Drive")go("Drive") else if(!intent.hasCategory(Intent.CATEGORY_HOME))moveTaskToBack(true)}
    private fun go(next:String){page=if(diagnostics.allows(next))next else "Drive";render()}
    private fun toast(msg:String)=Toast.makeText(this,msg,Toast.LENGTH_SHORT).show()
    private fun dp(n:Int)=(n*scale).roundToInt()
    private fun box(fill:Int,r:Int=20,border:Int=0)=GradientDrawable().apply{
        cornerRadius=r*scale;setColor(fill)
        if(border!=0)setStroke(max(1,dp(1)),border)
    }
    private fun place(v:View,x:Int,y:Int,w:Int,h:Int){
        root.addView(v,FrameLayout.LayoutParams((w*sx).roundToInt(),(h*sy).roundToInt()).apply{
            leftMargin=(x*sx).roundToInt();topMargin=(y*sy).roundToInt()
        })
    }
    private fun label(str:String,size:Int=16,col:Int=ink,medium:Boolean=false)=TextView(this).apply{
        text=str;setTextColor(col);gravity=Gravity.CENTER;includeFontPadding=false
        setTextSize(TypedValue.COMPLEX_UNIT_PX,scale*size)
        typeface=Typeface.create(if(medium)"sans-serif-medium" else "sans-serif",0)
        isSingleLine=true;ellipsize=android.text.TextUtils.TruncateAt.END
    }
    private fun txt(str:String,x:Int,y:Int,w:Int,h:Int,size:Int,col:Int=ink,medium:Boolean=false,align:Int=Gravity.LEFT):TextView{
        val v=label(str,size,col,medium)
        v.gravity=align or Gravity.CENTER_VERTICAL
        place(v,x,y,w,h)
        return v
    }
    private fun panel(x:Int,y:Int,w:Int,h:Int,c:Int=if(day)surface else 0xb0101c2a.toInt(),r:Int=22){
        place(View(this).apply{background=box(c,r,if(day)0x1016243a else 0x24ffffff)},x,y,w,h)
    }
    private fun button(v:View,fill:Int=0,r:Int=18,act:()->Unit){
        v.background=RippleDrawable(android.content.res.ColorStateList.valueOf(if(day)0x261455cb else 0x40ffffff),box(fill,r),box(white,r))
        v.setOnClickListener{act()}
    }
    private val primaryStyle get()=PrimaryStyle.restore(get("primaryStyle"),get("app0").isNotBlank())
    private fun appIcon(i:Int,default:String,fg:Int)=Glyph(this,default,fg).also { view ->
        shortcut(i)?.let { bindApp(view,it) }
    }
    private fun shortcut(i:Int):App?{
        val id=get("app$i")
        if(id!="")return apps.find{it.id==id || ComponentName.unflattenFromString(it.id)==ComponentName.unflattenFromString(id)}
        if(i==0){
            val style=primaryStyle
            return apps.mapNotNull{app ->
                val rank=style.receiverRank(app.name,app.id)
                if(rank<0)null else rank to app
            }.minByOrNull{it.first}?.second
        }
        if(i==3)return null // Android resolves the default Maps app when tapped.
        val match=listOf("","clock","files")[i]
        return apps.firstOrNull{
            val name=it.name.lowercase().replace(" ","")
            name==match || it.id.substringBefore('/').substringAfterLast('.').lowercase().let{p->
                p.endsWith(match) || (i==2 && p=="documentsui")
            }
        }
    }
    private fun open(intent:Intent):Boolean=try{startActivity(intent);true}catch(e:Exception){toast("App unavailable");false}
    private fun startApp(a:App):Boolean{
        val component=ComponentName.unflattenFromString(a.id)?:return false
        return open(Intent.makeMainActivity(component))
    }
    private fun launch(i:Int){
        if(i==3 && get("app3").isBlank()){
            val maps=Intent.makeMainSelectorActivity(Intent.ACTION_MAIN,Intent.CATEGORY_APP_MAPS)
            if(!open(maps))pick(i)
            return
        }
        val app=shortcut(i)?:return pick(i)
        if(startApp(app) && i==0 && on("overlay"))gauge.show(highlight,on("hours12"),enabled,appearance)
    }
    private fun choose(title:String,choices:List<String>,action:(Int)->Unit){
        dialogBuilder().setTitle(title).setItems(choices.toTypedArray()){_,n->action(n)}.setNegativeButton("Cancel",null).show()
    }
    private fun pick(i:Int){
        require(i in 0..3)
        val choices=apps
        choose(if(i==0)"Primary app" else "Shortcut $i",listOf(if(i==0)"Detect receiver automatically" else "Restore default")+choices.map{it.name}){
            if(i==0)put("primaryStyle",primaryStyle.name)
            put("app$i",choices.getOrNull(it-1)?.id?:"");render()
        }
    }
    private lateinit var appearance:Appearance
    private val split get()=page=="Drive" && !appearance.wide
    private val day get()=appearance.light
    private val ink get()=appearance.text
    private val secondary get()=appearance.secondary
    private val highlight get()=appearance.highlight(accent)
    private val onHighlight get()=appearance.selectedText
    private val surface get()=appearance.surface
    private val mutedButton get()=if(day)0x10132445 else 0x21ffffff
    private val card get()=if(day)surface else 0x12ffffff
    private val widgetContext:Context get()=if(day)ContextThemeWrapper(this,android.R.style.Theme_Material_Light) else this
    private fun dialogBuilder()=AlertDialog.Builder(this,if(day)android.R.style.Theme_Material_Light_Dialog_Alert else android.R.style.Theme_Material_Dialog_Alert)

    private var daylightMinute=-1L
    private fun refreshDaylight():Boolean{
        if(get("appearance")!="Auto")return false
        val minute=System.currentTimeMillis()/60000
        if(minute==daylightMinute)return false
        daylightMinute=minute
        val light=skyAt(Calendar.getInstance(),solarLat,solarLon).day
        if(day==light)return false
        appearance=appearance.copy(light=light)
        return true
    }

    private val warningLimit get()=get("warningKmh").toDoubleOrNull() ?: 0.0
    private fun updateSpeed(view:TextView){
        view.text=value(0)
        val color=if(overLimit(roadSpeed(),warningLimit,on("mph")))appearance.danger else ink
        if(view.currentTextColor!=color)view.setTextColor(color)
    }

    private val manualScene get()=on("noGPS") && !live
    private val roadLevel get()=get("roadLevel","3").toIntOrNull()?.coerceIn(1,5)?:3
    private fun chooseScene(road:Boolean){
        put("manualRoad",road.toString())
        if(page=="Drive")updates.forEach{it()} else render()
    }
    private fun sceneButtons(wide:Boolean){
        if(!features.model)return
        val road=on("manualRoad")
        val x=if(wide)44 else 808
        txt("SCENE",x,if(wide)242 else 126,160,29,14,secondary,true).letterSpacing=.15f
        listOf("Static","Road").forEachIndexed{i,name->
            val selected=road==(i==1)
            val fill=if(selected)highlight else if(day)0x13000000 else 0x19ffffff
            val v=txt(name,x+if(wide)i*175 else 0,if(wide)281 else 169+i*69,166,56,18,
                if(!selected)ink else if(day)white else night,true,Gravity.CENTER)
            v.isSelected=selected
            button(v,fill,18){chooseScene(i==1)}
            updates.add{
                val active=on("manualRoad")== (i==1)
                if(v.isSelected!=active){
                    v.isSelected=active
                    v.background=box(if(active)highlight else if(day)0x13000000 else 0x19ffffff,18)
                    v.setTextColor(if(!active)ink else if(day)white else night)
                    v.scaleX=.94f;v.scaleY=.94f
                    v.animate().scaleX(1f).scaleY(1f).setDuration(220)
                        .setInterpolator(android.view.animation.OvershootInterpolator(1.3f)).start()
                }
            }
        }
    }
    private fun sceneClock(){
        val time=txt("",12,137,231,96,72,ink,false,Gravity.CENTER)
        time.typeface=Typeface.create("sans-serif-light",0)
        time.letterSpacing=-.045f
        val date=txt("",5,234,244,36,17,secondary,false,Gravity.CENTER)
        val formatter=SimpleDateFormat("EEEE, d MMMM",Locale.US)
        updates.add{
            val now=clock()
            if(now!=time.text.toString()){
                val suffix=now.indexOf(' ')
                time.text=if(suffix<0)now else android.text.SpannableString(now).apply{
                    setSpan(android.text.style.RelativeSizeSpan(.34f),suffix,length,33)
                }
                date.text=formatter.format(Date())
            }
        }
        sceneButtons(false)
        if(enabled)txt("OBD  ·  "+status,693,4,299,49,16,secondary,true,Gravity.RIGHT)
    }

    private fun showroom(){
        place(Showroom(this,tone,day),0,0,1024,600)
        vehicleView(0,false,hero=true)
        val divider=if(day)0x20121c34 else 0x20ffffff
        if(manualScene)sceneClock() else showroomReadings(divider)
        if(features.media){
        place(View(this).apply{setBackgroundColor(if(day)0xeef9fafc.toInt() else 0xef14171c.toInt())},0,418,1024,87)
        place(View(this).apply{setBackgroundColor(divider)},0,418,1024,1)
        music(57,420,944,true,integrated=true)
        }
        dock()
    }

    private fun showroomReadings(divider:Int){
        val speed=txt("",5,89,230,149,122,ink,false,Gravity.CENTER)
        speed.typeface=Typeface.create("sans-serif-light",0)
        speed.letterSpacing=-.055f
        txt(units[0],23,226,193,35,19,secondary,true,Gravity.CENTER)
        val source=txt("",15,284,210,46,16,secondary,true,Gravity.CENTER)
        val meter=SpeedLine(this,highlight,day)
        place(meter,48,269,144,10)
        button(View(this).also{place(it,14,92,209,243)}){
            if(!precise && !on("noGPS"))askGPS() else go("Trip")
        }
        val time=txt("",693,4,299,49,26,ink,true,Gravity.RIGHT)
        val date=txt("",298,6,428,45,17,secondary,false,Gravity.CENTER)
        val formatter=SimpleDateFormat("EEEE, d MMMM",Locale.US)
        place(View(this).apply{setBackgroundColor(divider)},785,94,1,242)
        txt("TRIP",810,79,132,34,14,secondary,true).letterSpacing=.15f
        place(Glyph(this,"Expand",secondary),957,85,21,21)
        val stats=listOf("Distance","Moving time","Top speed").mapIndexed{i,name->
            val y=122+i*75
            txt(name,809,y,178,22,15,secondary)
            txt("",808,y+20,191,40,27,ink,true).apply{letterSpacing=-.025f}
        }
        button(View(this).also{it.contentDescription="Trip computer";place(it,785,86,216,272)},0,26){go("Trip")}
        var shown=""
        updates.add{
            updateSpeed(speed)
            showGuidance(source,speedLabel())
            meter.update(roadSpeed())
            val now=clock()
            if(now!=shown){
                shown=now
                time.text=now
                date.text=formatter.format(Date())
            }
            val sec=trip.movingMs/1000
            stats[0].text=distanceLabel()
            stats[1].text="%02d:%02d:%02d".format(sec/3600,sec/60%60,sec%60)
            stats[2].text=(trip.peak*(if(on("mph"))2.23694 else 3.6)).roundToInt().toString()+" "+units[0]
        }
    }

    private fun splitDashboard(brand:String,logo:Int){
        root.setBackgroundColor(if(day)0xffe1e6f0.toInt() else 0xff080d15.toInt())
        val useShowroom=!live && (!enabled || manualScene)
        if(useShowroom)showroom()
        if(features.model)place(ImageView(this).apply{setImageBitmap(emblem(logo));contentDescription=brand},26,9,47,38)
        if(features.model)txt(brand,85,0,254,56,17,ink,true).letterSpacing=.09f
        if(useShowroom)return
        // Read-only header leaves the system shade gesture unobstructed.
        val link=txt("",523,0,462,56,15,secondary,true,Gravity.RIGHT)
        val backdrop=GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(surface,tint(surface,tone,if(day).105f else .24f),surface))
        backdrop.cornerRadius=18*scale
        place(View(this).apply{background=backdrop},12,56,436,354)
        // Leave clearance for the RPM arc above all three speed digits.
        val speed=if(live)txt("",121,82,218,54,51,ink,false,Gravity.CENTER)
            else txt("",121,59,218,76,62,ink,false,Gravity.CENTER)
        speed.typeface=Typeface.create("sans-serif-light",0)
        val source=txt("",95,130,270,30,15,secondary,true,Gravity.CENTER)
        button(View(this).also{place(it,96,86,268,72)}){if(!precise && !on("noGPS") && !live)askGPS() else go("Trip")}
        vehicleView(0,true)
        if(features.media)music(12,420,436,true)
        panel(458,56,554,438,surface,18)
        val time=txt("",490,75,480,if(live)47 else 87,if(live)30 else 76,ink)
        time.typeface=Typeface.create("sans-serif-light",0)
        time.letterSpacing=-.04f
        val date=txt("",if(live)680 else 494,if(live)75 else 165,299,if(live)47 else 34,18,secondary,false,if(live)Gravity.RIGHT else Gravity.LEFT)
        val formatter=SimpleDateFormat("EEEE, d MMMM",Locale.US)
        var shown=""
        updates.add {
            val alert=when{
                data[2]>100 -> "High coolant"
                !codes.isNullOrEmpty() -> "Fault detected"
                else -> ""
            }
            link.text=if(!enabled)"" else listOf(if(live)mode else "OBD",alert.ifEmpty{status}).filter{it.isNotBlank()}.joinToString("   ·   ")
            link.setTextColor(if(alert!="")appearance.danger else if(live)highlight else secondary)
            updateSpeed(speed)
            if(!live)showGuidance(source,units[0]+"  ·  "+speedLabel())
            val now=clock()
            if(now!=shown){
                shown=now
                time.text=now
                date.text=formatter.format(Date())
            }
        }
        val tile=if(day)0xffe9eef8.toInt() else 0xff202a3a.toInt()
        if(!live){
            panel(492,223,486,1,if(day)0x2016243a else 0x24ffffff,0)
            button(txt("Trip computer   ›",493,232,245,52,18,ink,true)){go("Trip")}
            val stats=listOf("Distance","Moving time","Top speed").mapIndexed{i,name->
                val x=493+i*166
                txt(name,x,367,157,31,15,secondary)
                txt("",x,309,159,55,30,ink,true)
            }
            button(View(this).also{place(it,483,299,510,114)}){go("Trip")}
            updates.add{
                val sec=trip.movingMs/1000
                stats[0].text=distanceLabel()
                stats[1].text="%02d:%02d:%02d".format(sec/3600,sec/60%60,sec%60)
                stats[2].text=(trip.peak*(if(on("mph"))2.23694 else 3.6)).roundToInt().toString()+" "+units[0]
            }
        }else{
            val arc=Chart(this,highlight).apply{rpm=true;light=day}
            placeArc(arc,230,61,220,86)
            val arrow=shiftArrow(230,110,56,25)
            for(i in 1..8){
                val x=482+(i-1)%2*259
                val y=134+(i-1)/2*86
                panel(x,y,246,76,tile,12)
                txt(names[i],x+16,y+5,213,26,14,secondary)
                val v=txt("",x+16,y+29,218,40,22,ink,true)
                button(View(this).also{place(it,x,y,246,76)}){guide(i)}
                updates.add{
                    var tail=""
                    if(i==1){
                        arc.values=listOf(if(data[1].isFinite())data[1] else 0.0)
                        arc.invalidate()
                        val gear=currentGear()
                        if(gear!=null)tail="  ·  "+gear
                        val hint=shiftLabel(gear,arrow,speed)
                        showGuidance(source,units[0]+"  ·  "+hint.ifEmpty{speedLabel()},hint.isNotEmpty())
                    }
                    v.text=value(i)+" "+units[i]+tail
                    v.setTextColor(if(i==2 && data[i]>100)appearance.danger else ink)
                }
            }
        }
        dock()
    }

    private fun shiftArrow(centerX:Int,centerY:Int,offset:Int,size:Int):View{
        val arrow=Glyph(this,"Shift",highlight)
        val side=dp(size)
        root.addView(arrow,FrameLayout.LayoutParams(side,side).apply{
            leftMargin=(centerX*sx).roundToInt()+dp(offset)-side/2
            topMargin=(centerY*sy).roundToInt()-side/2
        })
        return arrow
    }

    private fun placeArc(arc:Chart,centerX:Int,y:Int,width:Int,height:Int){
        // Use the same uniform scale as the digits on ultrawide head units.
        val half=(width*.5f*scale/sx).roundToInt()
        place(arc,centerX-half,y,half*2,height)
    }

    private fun dock(){
        // Keep the divider, touch targets and labels fixed across page changes.
        val dockTop=502
        val y=dockTop+10
        val h=70
        place(View(this).apply{setBackgroundColor(if(day)white else 0xff0c0e11.toInt())},0,dockTop,1024,600-dockTop)
        place(View(this).apply{setBackgroundColor(if(day)0x18000000 else 0x18ffffff)},0,dockTop,1024,1)
        val right=on("right")
        val showPrimary=on("showPrimary")
        if(showPrimary){
            val key=LinearLayout(this).apply{gravity=Gravity.CENTER}
            val style=primaryStyle
            val title=style.title(shortcut(0)?.name)
            val icon=when(style){
                PrimaryStyle.CARPLAY -> Glyph(this,"CarPlay",night)
                PrimaryStyle.ANDROID_AUTO -> ImageView(this).apply{setImageResource(R.drawable.android_auto)}
                PrimaryStyle.APP -> appIcon(0,"Apps",night)
                PrimaryStyle.TEXT -> null
            }
            if(icon!=null)key.addView(icon,dp(38),dp(38))
            val caption=label(title,if(style==PrimaryStyle.ANDROID_AUTO)18 else 20,night,true)
            caption.maxWidth=dp(if(icon==null)182 else 142)
            if(icon!=null)caption.setPadding(dp(9),0,0,0)
            key.addView(caption)
            button(key,accent,22){launch(0)}
            key.background=RippleDrawable(android.content.res.ColorStateList.valueOf(0x66ffffff),
                GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(tint(accent,white,.49f),accent)).apply{cornerRadius=22*scale},box(white,22))
            key.setOnLongClickListener{pick(0);true}
            place(key,if(right)800 else 22,y,202,h)
        }
        val origin=if(showPrimary && !right)232 else 22
        val buttons=diagnostics.dock
        val available=if(showPrimary)770 else 980
        val step=available/buttons.size
        val inset=origin+(available%buttons.size)/2
        buttons.forEachIndexed{i,name->
            val slot=i-buttons.indexOf("Clock")+1
            val isShortcut=slot in 1..3
            val selected=page==name
            val col=when{
                selected -> highlight
                name=="Faults" && !codes.isNullOrEmpty() -> appearance.danger
                else -> ink
            }
            val row=LinearLayout(this).apply{
                orientation=LinearLayout.VERTICAL
                gravity=Gravity.CENTER
                contentDescription=if(isShortcut)shortcut(slot)?.name?:name else name
            }
            row.addView(if(isShortcut)appIcon(slot,name,col) else Glyph(this,name,col),dp(27),dp(27))
            val title=when {
                isShortcut -> shortcut(slot)?.name ?: name
                name=="Preferences" -> "Prefs"
                else -> name
            }
            row.addView(label(title,13,col,true).apply{setPadding(0,dp(6),0,0)})
            button(row,0,16){
                when {
                    isShortcut -> launch(slot)
                    name=="Settings" -> open(Intent(Settings.ACTION_SETTINGS))
                    else -> go(if(selected)"Drive" else name)
                }
            }
            if(isShortcut)row.setOnLongClickListener{pick(slot);true}
            place(row,inset+i*step,y,step-2,h)
            if(selected)place(View(this).apply{background=box(highlight,2)},inset+i*step+step/2-14,dockTop,28,3)
        }
    }
    private fun render(){
        if(root.width==0 || isDestroyed)return
        updates.clear();refreshMusic=null
        root.removeAllViews()
        val brand=when(vehicle){"107"->"PEUGEOT 107";"Aygo"->"TOYOTA AYGO";else->"CITROËN C1"}
        val logo=when(vehicle){"107"->R.drawable.peugeot;"Aygo"->R.drawable.toyota;else->R.drawable.citroen}
        if(split){
            splitDashboard(brand,logo)
            updates.forEach{it()}
            return
        }
        root.setBackgroundColor(if(day)surface else night)
        if(page=="Drive"){
            place(Showroom(this,tone,day,wide=true),0,0,1024,600)
        }
        else root.background=GradientDrawable(GradientDrawable.Orientation.TL_BR,if(day)
            intArrayOf(tint(0xffe6eefb.toInt(),tone,.08f),0xffe6e9ef.toInt())
            else intArrayOf(tint(tone,night,.78f),night))
        dock()
        if(page!="Drive" || features.model)place(ImageView(this).apply{setImageBitmap(emblem(logo));contentDescription=brand},28,17,71,60)
        if(page!="Drive" || features.model)txt(if(page=="Drive")brand else page,115,17,285,60,22,ink,true).letterSpacing=.07f
        val statusBar=txt("",444,22,540,50,15,secondary,true,Gravity.RIGHT)
        updates.add{
            val alert=when{
                data[2]>100 -> "High coolant"
                !codes.isNullOrEmpty() -> "Fault detected"
                else -> ""
            }
            statusBar.text=if(!enabled){if(page=="Drive")"" else clock()}else listOfNotNull(if((page!="Drive" || live) && alert=="")clock() else null,if(live)mode else "OBD",if(alert!="" || live && status=="Demo")"" else status,alert).filter{it.isNotBlank()}.joinToString("   ·   ")
            statusBar.setTextColor(if(alert!="")appearance.danger else if(live)highlight else secondary)
        }
        when(page){
            "Drive"->dashboard()
            "Controls"->controls()
            "Trip"->tripPage()
            "Road motion"->motionPage()
            "Graphs"->graphs()
            "Faults"->faults()
            "Preferences"->preferences()
            "Apps"->drawer()
        }
        updates.forEach{it()}
    }
    private fun clock()=SimpleDateFormat(if(on("hours12"))"h:mm a" else "HH:mm",Locale.US).format(Date())
    private fun dashboard(){
        val x=left
        if(!live){
            val time=txt("",48,98,340,82,72)
            time.typeface=Typeface.create("sans-serif-light",0)
            time.letterSpacing=-.045f
            val date=txt("",51,181,345,35,19,secondary)
            val formatter=SimpleDateFormat("EEEE, d MMMM",Locale.US)
            if(manualScene)sceneButtons(true) else {
                panel(44,231,342,99,if(day)surface else 0x880e1a29.toInt())
                val speed=txt("",57,234,143,61,37,ink,true,Gravity.CENTER)
                val source=txt("",50,288,157,31,14,highlight,true,Gravity.CENTER)
                panel(211,250,1,61,if(day)0x2416243a else 0x55ffffff,0)
                val distance=txt("",221,243,156,48,23,ink,true,Gravity.CENTER)
                txt("Trip  ›",221,289,156,29,15,secondary,false,Gravity.CENTER)
                val suggestionLabel=txt("",90,332,250,32,16,highlight,true,Gravity.CENTER)
                button(View(this).also{place(it,44,231,342,99)}){go("Trip")}
                updates.add{
                    updateSpeed(speed)
                    source.text=if(roadSpeed().isFinite())speedSource()+"  ·  "+units[0] else speedSource()
                    showGuidance(suggestionLabel,speedLabel(suggestionOnly=true))
                    distance.text=distanceLabel()
                }
            }
            if(features.media)music(44,369,342)
            var shown=""
            updates.add{
                val now=clock()
                if(shown!=now){
                    shown=now
                    date.text=formatter.format(Date())
                    val suffix=now.indexOf(' ')
                    time.text=if(suffix<0)now else android.text.SpannableString(now).apply{
                        setSpan(android.text.style.RelativeSizeSpan(.34f),suffix,length,33)
                        setSpan(android.text.style.ForegroundColorSpan(highlight),suffix,length,33)
                    }
                }
            }
        }else{
            val arc=Chart(this,highlight).apply{rpm=true;light=day}
            placeArc(arc,x+141,116,238,133)
            val arrow=shiftArrow(x+141,205,78,30)
            val speed=txt("",x,157,282,96,78,ink,false,Gravity.CENTER)
            val detail=txt("",x,256,282,41,20,secondary,true,Gravity.CENTER)
            val rpm=txt("",x,298,282,40,18,highlight,true,Gravity.CENTER)
            speed.setOnClickListener{guide(0)};rpm.setOnClickListener{guide(1)}
            updates.add{
                val gear=currentGear()
                updateSpeed(speed)
                val hint=shiftLabel(gear,arrow,speed)
                val label=hint.ifEmpty{speedLabel()}
                showGuidance(detail,units[0]+"  ·  "+label,hint.isNotEmpty())
                rpm.text=value(1)+" rpm"+(gear?.let{"  ·  $it"} ?: "")
                arc.values=listOf(if(data[1].isFinite())data[1] else 0.0);arc.invalidate()
            }
            panel(x,389,856,94)
            for(i in 2..8){
                val col=x+3+(i-2)*122
                txt(names[i],col,396,120,31,15,secondary,false,Gravity.CENTER)
                val v=txt("",col,425,120,50,21,ink,true,Gravity.CENTER)
                button(v){guide(i)}
                updates.add{
                    v.text=value(i)+" "+units[i]
                    v.setTextColor(if(i==2 && data[i]>100)appearance.danger else ink)
                }
            }
        }
        vehicleView(x,false)
    }
    private fun vehicleView(x:Int,compact:Boolean,hero:Boolean=false){
        val offset=if(live)307 else 326
        val display=features
        if(!display.model){
            // No renderer, GL surface, motion loop or gesture recognizer in logo mode.
            val centerX=when { compact->230; hero && manualScene->633; hero->507; else->x+offset+281 }
            val centerY=when { compact->274; hero && !display.media->260; hero->223; live->229; else->267 }
            val size=if(compact)114 else 163
            val (resource,title)=when(vehicle){
                "107" -> R.drawable.peugeot to "PEUGEOT 107"
                "Aygo" -> R.drawable.toyota to "TOYOTA AYGO"
                else -> R.drawable.citroen to "CITROËN C1"
            }
            place(ImageView(this).apply{setImageBitmap(emblem(resource))},
                centerX-size/2,centerY-size/2-22,size,size)
            txt(title,centerX-170,centerY+size/2-12,340,43,if(compact)19 else 25,ink,true,Gravity.CENTER).letterSpacing=.15f
            return
        }
        val manual=manualScene
        val road=DriveRoad(this,if(manual)Motion() else motion,day)
        val model=CarView(this)
        fun position(v:View){
            when{
                hero->place(v,227,49,545,365)
                compact->place(v,47,158,366,244)
                else->place(v,x+offset,if(live)85 else 94,if(live)560 else 589,if(live)294 else 378)
            }
        }
        position(road)
        position(model)
        position(road.bind(model))
        val home=drivePose(vehicle,doors,paint)
        model.request(home)
        // DriveRoad gates motion on the frame actually visible, including during return.
        updates.add {
            val speed=if(visible)sceneSpeed(roadSpeed(),manual,on("manualRoad"),roadLevel,on("still")) else 0.0
            road.update(speed,solarLat,solarLon)
        }
        if(!display.orbit)return
        val slop=ViewConfiguration.get(this).scaledTouchSlop
        var start=home
        var x0=0f
        var y0=0f
        var dragging=false
        model.contentDescription="Drag to rotate the car. Release to return to the driving view."
        model.setOnTouchListener { _,event ->
            when(event.actionMasked){
                MotionEvent.ACTION_DOWN -> {
                    x0=event.x
                    y0=event.y
                    dragging=false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx=event.x-x0
                    val dy=event.y-y0
                    if(!dragging && dx*dx+dy*dy>slop*slop){
                        start=model.displayedPose ?: home
                        dragging=true
                    }
                    if(dragging)model.request(orbitPose(start,dx/scale,dy/scale),moving=true)
                }
                MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL -> {
                    if(dragging)model.transition(home)
                    dragging=false
                }
            }
            true
        }
    }
    private val player by lazy {Player(this){refreshMusic?.invoke()}}
    private var refreshMusic:(()->Unit)?=null
    private val trip by lazy{Trip(get("distance","0").toDouble(),get("moving","0").toLong(),get("peak","0").toDouble())}
    private var gpsSpeed=Double.NaN
    private var solarLat:Double?=null
    private var solarLon:Double?=null
    private var gpsTime=-1L
    private var gpsRegistered=false
    private val gpsManager by lazy {getSystemService(android.location.LocationManager::class.java)}
    private val precise get()=checkSelfPermission("android.permission.ACCESS_FINE_LOCATION")==PackageManager.PERMISSION_GRANTED
    private var quality=FixQuality.WAITING
    private var lastFix=-1L
    private var accuracyMetres:Float?=null
    private var providerIssue:String?=null
    private fun gpsStatus():String{
        if(!precise)return "Enable GPS"
        providerIssue?.let{return it}
        if(lastFix<0)return FixQuality.WAITING.label
        if(SystemClock.elapsedRealtime()-lastFix>4500)return "GPS signal lost"
        return quality.label
    }
    private fun checkGps(){
        val dialog=dialogBuilder().setTitle("GPS check")
            .setMessage("")
            .setPositiveButton("Done",null)
            .setNeutralButton("Retry",null)
            .setNegativeButton("Settings"){_,_->
                if(!precise)open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$packageName")))
                else open(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }.show()
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener{
            gpsStop()
            if(!precise)askGPS() else gpsStart()
            handler.removeCallbacks(tick);handler.post(tick)
        }
        val refresh=object:Runnable{
            override fun run(){
                if(!dialog.isShowing || isDestroyed)return
                val receiver=runCatching{
                    when{
                        "gps" !in gpsManager.allProviders -> "Unavailable"
                        !gpsManager.isProviderEnabled("gps") -> "Disabled"
                        else -> "Enabled"
                    }
                }.getOrDefault("Unknown")
                val age=if(lastFix<0)"None" else "${(SystemClock.elapsedRealtime()-lastFix)/1000} s ago"
                val accuracy=accuracyMetres?.takeIf{it.isFinite() && it in 0f..9999f}?.let{"  ·  ±${it.roundToInt()} m"}.orEmpty()
                val status=if(gpsTime>=0 && SystemClock.elapsedRealtime()-gpsTime<=4500)"Speed available" else gpsStatus()
                val tip=when{
                    !precise -> "Allow precise location for C1 Drive in Settings."
                    receiver=="Unavailable" -> "Android does not expose a GPS provider to this app."
                    receiver=="Disabled" -> "Turn on Location in Android settings."
                    lastFix<0 || SystemClock.elapsedRealtime()-lastFix>4500 -> "Park outside with a clear view of the sky. Check the GPS antenna and allow several minutes for the first fix."
                    quality!=FixQuality.READY -> "Position received. Speed requires a fresh, accurate fix with speed data."
                    else -> "GPS is working. OBD speed takes priority when connected."
                }
                dialog.setMessage("Android GPS provider    $receiver\nPrecise location    ${if(precise)"Allowed" else "Not allowed"}\nLast fix    $age$accuracy\nStatus    $status\n\n$tip")
                handler.postDelayed(this,1000)
            }
        }
        dialog.setOnDismissListener{handler.removeCallbacks(refresh)}
        refresh.run()
    }
    private val gps=object:android.location.LocationListener{
        override fun onLocationChanged(fix:android.location.Location){
            val stamp=fix.elapsedRealtimeNanos/1000000
            val now=SystemClock.elapsedRealtime()
            if(!visible || !gpsRegistered || on("noGPS") || stamp<=gpsTime)return
            accuracyMetres=fix.accuracy.takeIf{fix.hasAccuracy()}
            lastFix=stamp
            providerIssue=null
            quality=fixQuality(now-stamp,accuracyMetres,fix.speed.takeIf{fix.hasSpeed()},
                if(Build.VERSION.SDK_INT>=26 && fix.hasSpeedAccuracy())fix.speedAccuracyMetersPerSecond else null)
            if(quality!=FixQuality.READY || (gpsTime>=0 && stamp-gpsTime<400))return
            if(solarLat==null)daylightMinute=-1
            solarLat=fix.latitude;solarLon=fix.longitude
            gpsTime=stamp
            gpsSpeed=if(fix.speed<.9f)0.0 else fix.speed.toDouble()
            if(!hasObdSpeed() && mode!="Simulator"){
                trip.sample(stamp,now,gpsSpeed,fix.accuracy)
                if(enabled && !live)recordHistory(now)
            }
            updates.forEach{it()}
        }
        override fun onStatusChanged(provider:String,status:Int,extras:Bundle?){}
        override fun onProviderEnabled(provider:String){providerIssue=null}
        override fun onProviderDisabled(provider:String){
            gpsTime=-1;gpsSpeed=Double.NaN;lastFix=-1;providerIssue="Location disabled"
        }
    }
    private fun saveTrip(){
        prefs.edit().putString("distance",trip.meters.toString()).putString("moving",trip.movingMs.toString())
            .putString("peak",trip.peak.toString()).apply()
    }
    private fun gpsStart(){
        if(!visible || gpsRegistered || on("noGPS") || !precise)return
        runCatching{
            if("gps" !in gpsManager.allProviders){
                providerIssue="No GPS provider"
                return
            }
            providerIssue=if(gpsManager.isProviderEnabled("gps"))null else "Location disabled"
            gpsManager.requestLocationUpdates("gps",0L,0f,gps)
            gpsRegistered=true
        }.onFailure{providerIssue="GPS unavailable"}
    }
    private fun gpsStop(){
        if(gpsRegistered)runCatching{gpsManager.removeUpdates(gps)}
        quality=FixQuality.WAITING;lastFix=-1;accuracyMetres=null;providerIssue=null
        gpsRegistered=false;gpsSpeed=Double.NaN;gpsTime=-1L;solarLat=null;solarLon=null
    }
    private fun askGPS(){
        put("gpsAsked","true")
        requestPermissions(arrayOf("android.permission.ACCESS_COARSE_LOCATION","android.permission.ACCESS_FINE_LOCATION"),43)
    }
    private fun currentGear():String?{
        val now=SystemClock.elapsedRealtime()
        return Engine.obdGear(live,data[0],data[1],now-speedStamp,now-rpmStamp,get("scale","1").toDouble())
    }
    private fun showGuidance(view:TextView,text:String,shifting:Boolean=false){
        if(view.text.toString()==text)return
        val start=text.indexOf("Recommended gear")
        view.setTextColor(if(shifting)highlight else secondary)
        view.contentDescription=if(start<0)null else text
        view.text=if(start<0)text else android.text.SpannableString(text).apply{
            val height=min(dp(40),view.layoutParams.height-dp(2))
            setSpan(GearTipSpan(height.toFloat()),start,length,33)
        }
    }
    private fun speedLabel(suggestionOnly:Boolean=false):String{
        val source=speedSource()
        suggestion=if(source=="GPS" && !on("hideSuggestion"))
            Engine.suggestedGear(roadSpeed(),get("scale","1").toDouble(),suggestion) else null
        return suggestion?.let{"Recommended gear $it"} ?: if(suggestionOnly)"" else source
    }
    private fun shiftLabel(gear:String?,arrow:View,speed:TextView):String{
        val hint=if(gear!=null && Engine.hintsEnabled(gear,on("noEco")))Engine.shiftHint(gear,data[1]) else ""
        // Keep a gap beside the actual digits without moving the speed readout.
        val inset=when(speed.text.length){1->.50f;2->.23f;else->0f}
        arrow.translationX=-speed.textSize*inset
        arrow.visibility=if(hint.isEmpty())View.INVISIBLE else View.VISIBLE
        arrow.rotation=if(hint.startsWith("↓"))180f else 0f
        return hint.drop(2)
    }
    private fun hasObdSpeed()=live && data[0].isFinite() && SystemClock.elapsedRealtime()-speedStamp<=3000
    private fun roadSpeed():Double{
        val now=SystemClock.elapsedRealtime()
        val fallback=if(!on("noGPS") && now-gpsTime in 0..4500 && mode!="Simulator")gpsSpeed else Double.NaN
        return speedKmh(data[0],now-speedStamp,fallback)
    }
    private fun speedSource()=when{
        mode=="Simulator"->"Demo"
        hasObdSpeed()->"OBD"
        roadSpeed().isFinite()->"GPS"
        on("noGPS")->"OBD"
        else->gpsStatus()
    }
    private fun distanceLabel()="%.1f %s".format(Locale.US,trip.meters*(if(on("mph")).000621371 else .001),if(on("mph"))"mi" else "km")
    private var previewLevel=1
    private val motion get()=Motion(get("bands","15,35,60,90").split(",").map{it.toInt()})
    private fun motionPage(){
        val spec=motion
        fun save(m:Motion){put("bands",m.limits.joinToString(","));render()}
        val controls=left
        txt("Start speed",controls,100,250,42,18,secondary,true)
        spec.limits.forEachIndexed{i,limit->
            val y=150+i*64
            txt("Level ${i+2}",controls,y,98,56,17,secondary)
            button(txt("−",controls+100,y,54,54,24,ink,true,Gravity.CENTER),mutedButton){save(spec.adjust(i,-5))}
            val boundary=if(on("mph"))(limit*.621371).roundToInt() else limit
            txt("$boundary "+units[0],controls+154,y,112,54,17,highlight,true,Gravity.CENTER)
            button(txt("+",controls+266,y,54,54,24,ink,true,Gravity.CENTER),mutedButton){save(spec.adjust(i,5))}
        }
        button(txt("Restore defaults",controls,421,230,54,16,ink,true,Gravity.CENTER),mutedButton){save(Motion())}
        val road=DriveRoad(this,spec,day)
        val stage=FrameLayout(this)
        stage.addView(Showroom(this,tone,day),-1,-1)
        stage.addView(road,-1,-1)
        val car=CarView(this)
        stage.addView(car,-1,-1)
        stage.addView(road.bind(car),-1,-1)
        place(stage,431,108,523,260)
        car.request(drivePose(vehicle,doors,paint))
        road.update(spec.preview(previewLevel),solarLat,solarLon)
        txt("Preview only    ·    1 starts when moving",440,369,510,42,16,secondary)
        for(i in 1..5){
            val active=i==previewLevel
            button(txt("$i",440+(i-1)*101,417,91,57,20,if(active)onHighlight else ink,true,Gravity.CENTER),
                if(active)highlight else mutedButton){previewLevel=i;render()}
        }
    }
    private fun tripPage(){
        val fields=listOf("Speed","Trip distance","Moving time","Moving average","Maximum","Source")
        val views=fields.mapIndexed{i,k->
            val x=left+(i%3)*289
            val y=95+(i/3)*145
            panel(x,y,276,130)
            txt(k,x+18,y+12,240,30,16,secondary)
            txt("",x+18,y+44,240,72,if(i==5)23 else 32,highlight,true)
        }
        updates.add{
            fun formatted(ms:Double)=(ms*(if(on("mph"))2.23694 else 3.6)).roundToInt().toString()+" "+units[0]
            val sec=trip.movingMs/1000
            val values=listOf(value(0)+" "+units[0],distanceLabel(),"%02d:%02d:%02d".format(sec/3600,sec/60%60,sec%60),
                formatted(trip.average),formatted(trip.peak),speedSource())
            views.forEachIndexed{i,v->v.text=values[i]}
        }
        txt("Counts while C1 Drive is visible. Demo excluded.",left,388,540,38,16,secondary)
        if(!on("noGPS"))button(txt("GPS settings",left,430,185,52,16,ink,true,Gravity.CENTER),mutedButton){
            if(!precise)askGPS() else {gpsStart();open(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))}
        }
        button(txt("Reset trip",left+658,416,198,62,18,onHighlight,true,Gravity.CENTER),highlight){
            dialogBuilder().setTitle("Reset trip totals?").setNegativeButton("Cancel",null)
                .setPositiveButton("Reset"){_,_->trip.reset();saveTrip();render()}.show()
        }
    }
    private fun music(x:Int,y:Int,w:Int,compact:Boolean=false,integrated:Boolean=false,controlsCard:Boolean=false){
        if(!integrated && !controlsCard){
        if(compact) panel(x,y,w,74,surface,18) else
        panel(x,y,w,124,if(day)surface else 0xb5101c29.toInt(),24)
        }
        val keySpace=if(integrated)84 else 59
        val track=if(compact)txt("",x+22,y+6,w-3*keySpace-42,62,18,ink,true) else txt("",x+18,y+7,w-36,43,17,ink,true)
        val fallback=if(controlsCard)Glyph(this,"Media",highlight).also{place(it,x+14,y+11,34,34)} else if(integrated)Glyph(this,"Media",highlight).also{place(it,37,442,30,30)} else null
        val cover=ImageView(this).apply{
            scaleType=ImageView.ScaleType.CENTER_CROP
            background=box(0xff17191d.toInt(),8)
            clipToOutline=true
        }
        val size=dp(if(compact)48 else 40)
        root.addView(cover,FrameLayout.LayoutParams(size,size).apply{
            leftMargin=if(integrated)(52*sx).roundToInt()-size/2 else ((x+12)*sx).roundToInt()
            topMargin=((y+if(compact)37f else 28.5f)*sy).roundToInt()-size/2
        })
        val keys=listOf(KeyEvent.KEYCODE_MEDIA_PREVIOUS,KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,KeyEvent.KEYCODE_MEDIA_NEXT)
        val icons=keys.mapIndexed{i,k->
            val holder=FrameLayout(this)
            holder.contentDescription=listOf("Previous","Play or pause","Next")[i]
            button(holder,if(integrated)0 else if(i==1)highlight else if(compact)0 else mutedButton,32){player.key(k)}
            if(controlsCard){
                val edge=dp(62)
                root.addView(holder,FrameLayout.LayoutParams(edge,edge).apply{
                    leftMargin=((x+w*(2*i+1)/6)*sx).roundToInt()-edge/2
                    topMargin=((y+90)*sy).roundToInt()-edge/2
                })
            }else if(compact)place(holder,x+w-keySpace*(3-i)-10,y+10,keySpace-5,54) else place(holder,x+w*(2*i+1)/6-35,y+53,70,58)
            holder
        }
        var state:Boolean?=null
        refreshMusic={
            val art=player.art
            cover.setImageBitmap(art)
            cover.visibility=if(art==null)View.GONE else View.VISIBLE
            fallback?.visibility=if(art==null)View.VISIBLE else View.GONE
            track.setPadding(if(art==null && controlsCard)dp(45) else if(art==null)0 else if(integrated)dp(8) else size+dp(6),0,0,0)
            track.text=listOfNotNull(player.title,player.artist).joinToString("   ·   ")
            if(state!=player.playing){
                state=player.playing
                icons.forEachIndexed{i,holder->
                    val glyph=listOf("Previous",if(player.playing)"Pause" else "Play","Next")[i]
                    holder.removeAllViews()
                    val iconSize=dp(if(integrated && i==1)32 else 26)
                    holder.addView(Glyph(this,glyph,if(i==1 && !integrated)onHighlight else ink),FrameLayout.LayoutParams(iconSize,iconSize,Gravity.CENTER))
                }
            }
        }
        refreshMusic?.invoke()
    }
    private fun brightness(){
        val attrs=window.attributes
        attrs.screenBrightness=if(on("dim")) .08f else get("light","-1").toFloat()
        window.attributes=attrs
    }
    private var cleaning:Dialog?=null
    private fun cleanScreen(){
        if(roadSpeed()>=1.0){toast("Park before cleaning the screen");return}
        val dialog=Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen)
        val layer=FrameLayout(this).apply{
            setBackgroundColor(Color.BLACK)
            isClickable=true
        }
        val exit=label("Hold to exit cleaning mode",18,Color.WHITE,true)
        layer.addView(exit,FrameLayout.LayoutParams(dp(340),dp(86),Gravity.CENTER))
        val done=Runnable{dialog.dismiss()}
        exit.setOnTouchListener{v,event->
            when(event.actionMasked){
                MotionEvent.ACTION_DOWN -> {
                    exit.text="Keep holding…"
                    v.postDelayed(done,2000)
                }
                MotionEvent.ACTION_MOVE -> if(event.x !in 0f..v.width.toFloat() || event.y !in 0f..v.height.toFloat()){
                    v.removeCallbacks(done)
                    exit.text="Hold to exit cleaning mode"
                }
                else -> {
                    v.removeCallbacks(done)
                    exit.text="Hold to exit cleaning mode"
                }
            }
            true
        }
        dialog.setContentView(layer)
        dialog.setOnDismissListener{exit.removeCallbacks(done);cleaning=null}
        cleaning=dialog
        dialog.show()
        dialog.window?.decorView?.systemUiVisibility=5894
    }
    private fun controls(){
        val audio=getSystemService(android.media.AudioManager::class.java)
        val stream=android.media.AudioManager.STREAM_MUSIC
        panel(32,94,365,220,surface)
        music(42,106,345,controlsCard=true)
        val details=LinearLayout(this).apply{
            gravity=Gravity.CENTER
            addView(Glyph(context,"Info",secondary),dp(21),dp(21))
            addView(label("Track info",16,ink,true).apply{setPadding(dp(9),0,dp(9),0)})
            addView(Glyph(context,"Chevron",secondary),dp(18),dp(18))
        }
        button(details,mutedButton,16){
            dialogBuilder().setTitle("Show track information?")
                .setMessage("Android requires notification access for media sessions. This optional permission is broad. C1 Drive uses only media session information, including album art when shared by your Bluetooth player. Playback keys work without it.")
                .setNegativeButton("Cancel",null).setPositiveButton("Open settings"){_,_->open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}.show()
        }
        place(details,49,245,331,53)
        fun slider(y:Int,title:String,icon:String,maximum:Int,n:Int,format:(Int)->String,set:(Int)->Unit):SeekBar{
            panel(411,y,581,104,surface)
            place(Glyph(this,icon,highlight),435,y+17,28,28)
            txt(title,475,y+10,320,42,19,ink,true)
            val readout=txt(format(n),800,y+10,162,42,18,highlight,true,Gravity.END)
            val bar=SeekBar(widgetContext).apply{
                contentDescription=title
                max=maximum
                progress=n
                progressTintList=android.content.res.ColorStateList.valueOf(highlight)
                thumbTintList=progressTintList
                progressBackgroundTintList=android.content.res.ColorStateList.valueOf(tint(surface,secondary,.27f))
                setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                    override fun onProgressChanged(view:SeekBar,v:Int,user:Boolean){
                        readout.text=format(v)
                        if(user)set(v)
                    }
                    override fun onStartTrackingTouch(view:SeekBar){}
                    override fun onStopTrackingTouch(view:SeekBar){}
                })
            }
            place(bar,421,y+44,558,54)
            return bar
        }
        val maximum=audio.getStreamMaxVolume(stream)
        val volume=slider(94,"Media volume","Volume",maximum,audio.getStreamVolume(stream),{"$it / $maximum"}){
            runCatching{audio.setStreamVolume(stream,it,0)}.onFailure{toast("Use the unit's volume control")}
        }
        var lastVolumeCheck=0L
        updates.add{
            val now=SystemClock.elapsedRealtime()
            if(!volume.isPressed && now-lastVolumeCheck>=750){
                lastVolumeCheck=now
                volume.progress=audio.getStreamVolume(stream)
            }
        }
        val current=window.attributes.screenBrightness
        val initial=if(current<0)runCatching{Settings.System.getInt(contentResolver,Settings.System.SCREEN_BRIGHTNESS)*100/255}.getOrDefault(60)
            else (current*100).roundToInt()
        var dimTile:LinearLayout?=null
        slider(210,"App brightness","Sun",100,initial,{"${it.coerceAtLeast(5)}%"}){
            val wasDim=on("dim")
            put("light",(it.coerceAtLeast(5)/100f).toString())
            put("dim","false")
            brightness()
            if(wasDim)dimTile?.let{tile->
                (tile.getChildAt(0) as Glyph).bind("Moon",null)
                (tile.getChildAt(1) as TextView).text="Dim screen"
                tile.contentDescription="Dim screen"
            }
        }
        val actions=QuickAction.visible(!manualScene,enabled)
        val step=972/actions.size
        actions.forEachIndexed{i,action->
            val restore=action==QuickAction.DIM && on("dim")
            val title=if(restore)"Restore" else action.title
            val tile=LinearLayout(this).apply{
                orientation=LinearLayout.VERTICAL
                gravity=Gravity.CENTER
                contentDescription=title
                addView(Glyph(context,if(restore)"Sun" else action.icon,highlight),dp(35),dp(35))
                addView(label(title,17,ink,true).apply{setPadding(0,dp(11),0,0)})
                if(action==QuickAction.CLEAN)addView(label("Parked only",13,secondary))
            }
            if(action==QuickAction.DIM)dimTile=tile
            button(tile,surface,22){
                when(action){
                    QuickAction.WIFI->open(Intent(Settings.ACTION_WIFI_SETTINGS))
                    QuickAction.BLUETOOTH->open(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                    QuickAction.TRIP->go("Trip")
                    QuickAction.OBD->sources()
                    QuickAction.DIM->{put("dim",(!on("dim")).toString());brightness();render()}
                    QuickAction.CLEAN->cleanScreen()
                }
            }
            place(tile,32+i*step,329,step-12,149)
        }
    }

    private fun drawer(){
        val grid=GridView(widgetContext).apply{
            numColumns=6;verticalSpacing=dp(8);horizontalSpacing=dp(7)
            adapter=object:BaseAdapter(){
                override fun getCount()=apps.size
                override fun getItem(i:Int)=apps[i]
                override fun getItemId(i:Int)=i.toLong()
                override fun getView(i:Int,old:View?,parent:ViewGroup):View{
                    val a=apps[i]
                    val row=(old as? LinearLayout)?:LinearLayout(this@MainActivity).apply{
                        orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER
                        layoutParams=AbsListView.LayoutParams(-1,(118*sy).toInt())
                        background=box(if(day)surface else 0x15ffffff)
                        addView(Glyph(context,a.glyph,ink),dp(40),dp(40))
                        addView(label("",15).apply{setPadding(dp(6),dp(8),dp(6),0)},-1,-2)
                    }
                    bindApp(row.getChildAt(0) as Glyph,a)
                    (row.getChildAt(1) as TextView).text=a.name
                    return row
                }
            }
            setOnItemClickListener{_,_,i,_->startApp(apps[i])}
        }
        place(grid,left,88,856,395)
    }
    private var group=PreferenceGroup.DISPLAY
    private var scrollY=0
    private fun preferences(){
        panel(32,87,224,398,surface)
        PreferenceGroup.values().forEachIndexed{i,section->
            val selected=section==group
            val rail=LinearLayout(this).apply{
                gravity=Gravity.CENTER_VERTICAL
                setPadding(dp(15),0,dp(6),0)
                isSelected=selected
            }
            val color=if(selected)onHighlight else ink
            rail.addView(Glyph(this,section.icon,color),dp(26),dp(26))
            rail.addView(label(section.title,18,color,true).apply{
                gravity=Gravity.CENTER_VERTICAL
                setPadding(dp(13),0,0,0)
            },-1,-1)
            button(rail,if(selected)highlight else Color.TRANSPARENT,16){
                group=section
                scrollY=0
                render()
            }
            place(rail,41,97+i*64,206,58)
        }
        txt(group.hint,289,89,600,42,16,secondary)
        val more=txt("",890,89,90,42,15,highlight,true,Gravity.END)
        val scroll=ScrollView(widgetContext).apply{isScrollbarFadingEnabled=false}
        val stack=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        scroll.addView(stack)
        place(scroll,276,138,716,347)
        fun updateCue(){
            more.text=when{
                scroll.canScrollVertically(1)->"More  ↓"
                scroll.canScrollVertically(-1)->"Top  ↑"
                else->""
            }
        }
        more.setOnClickListener{scroll.fullScroll(if(scroll.canScrollVertically(1))View.FOCUS_DOWN else View.FOCUS_UP)}
        scroll.setOnScrollChangeListener{_,_,y,_,_->if(scroll.isAttachedToWindow){scrollY=y;updateCue()}}
        val saved=scrollY
        scroll.post{scroll.scrollTo(0,saved);updateCue()}
        val rowHeight=(63*sy).roundToInt()
        val gap=(7*sy).roundToInt()
        fun row(title:String,options:List<String>,selected:Int=-1,colors:List<String>?=null,act:(Int)->Unit){
            val bar=LinearLayout(this).apply{
                gravity=Gravity.CENTER_VERTICAL
                setPadding(dp(15),dp(6),dp(7),dp(6))
                background=box(surface,17)
            }
            stack.addView(bar,LinearLayout.LayoutParams(-1,rowHeight).apply{bottomMargin=gap})
            val icon=when(title){
                "Appearance"->"Sun"
                "Home layout","Dashboard visual","Button style","Shortcut position"->"Layout"
                "Time format","Floating clock"->"Clock"
                "GPS"->"Maps"
                "Body style","Vehicle"->"Car"
                "Paint","Theme color","Background"->"Paint"
                "OBD2 diagnostics","OBD connection"->"Graphs"
                "Offline scene","Road pace","Live road motion"->"Road"
                "Speed warning","Overheat simulation"->"Faults"
                "Speed units","Floating gauge"->"Drive"
                "GPS suggested gear","Gear calibration"->"Shift"
                "Dashboard media"->"Media"
                "Primary app","Dock apps"->"Apps"
                "Default launcher","CarPlay / Auto button"->"Projection"
                else->if(title.startsWith("C1 Drive"))"Info" else "Preferences"
            }
            bar.addView(Glyph(this,icon,highlight),dp(23),dp(23))
            bar.addView(label(title,16,ink,true).apply{
                gravity=Gravity.CENTER_VERTICAL
                setPadding(dp(11),0,0,0)
            },dp(202),-1)
            val binary=options==listOf("Off","On") || options==listOf("On","Off")
            if(binary){
                val state=options[selected]=="On"
                val switch=Switch(widgetContext).apply{
                    isChecked=state
                    isClickable=false
                    isFocusable=false
                    importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    thumbTintList=android.content.res.ColorStateList.valueOf(if(state)highlight else secondary)
                    trackTintList=android.content.res.ColorStateList.valueOf(tint(surface,if(state)highlight else secondary,.38f))
                }
                bar.addView(label(options[selected],15,if(state)highlight else secondary,true).apply{
                    gravity=Gravity.END or Gravity.CENTER_VERTICAL
                    setPadding(0,0,dp(12),0)
                },LinearLayout.LayoutParams(0,-1,1f))
                bar.addView(switch,dp(63),-1)
                bar.contentDescription=title+", "+options[selected]
                button(bar,surface,17){act(1-selected)}
                return
            }
            options.forEachIndexed{i,name->
                val active=i==selected
                val fill=colors?.get(i)?.let{Color.parseColor(it)} ?: if(active)highlight else mutedButton
                val foreground=when{
                    colors!=null -> if(Color.red(fill)*3+Color.green(fill)*6+Color.blue(fill)>1450)night else white
                    active -> onHighlight
                    else -> ink
                }
                val v=label(if(colors!=null && active)"✓" else name,if(colors==null)15 else 23,foreground,true)
                v.isSelected=active
                if(colors!=null)v.contentDescription=listOf("Blue","Teal","Green","Purple","Red","Orange","White","Slate","Black")[i]
                button(v,fill,13){act(i)}
                bar.addView(v,LinearLayout.LayoutParams(0,-1,1f).apply{leftMargin=dp(5)})
            }
        }
        fun toggle(title:String,key:String,choices:List<String> = listOf("Off","On")){
            row(title,choices,if(on(key))1 else 0){put(key,(it==1).toString());render()}
        }
        val palette=listOf("#328AFF","#12B9BD","#29A56B","#B388FF","#E4464B","#F49B38","#EBEFF5","#555F73","#1D232D")
        when(group){
            PreferenceGroup.DISPLAY -> {
                val themes=listOf("Dark","Light","Auto")
                row("Appearance",themes,if(get("appearance")=="Auto")2 else if(day)1 else 0){
                    put("appearance",themes[it])
                    daylightMinute=-1
                    if(it==2)refreshDaylight() else appearance=appearance.copy(light=it==1)
                    render()
                }
                row("Home layout",listOf("Standard","Wide"),if(appearance.wide)1 else 0){
                    appearance=appearance.copy(wide=it==1)
                    put("format",if(appearance.wide)"Wide" else "Standard")
                    render()
                }
                toggle("Time format","hours12",listOf("24-hour","12-hour · AM/PM"))
                row(if(enabled)"Floating gauge" else "Floating clock",listOf("Off","On"),if(on("overlay"))1 else 0){
                    put("overlay",(it==1).toString());render()
                    if(it==1 && !Settings.canDrawOverlays(this))open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")))
                }
            }
            PreferenceGroup.VEHICLE -> {
                row("Vehicle",listOf("Citroën C1","Toyota Aygo","Peugeot 107"),listOf("C1","Aygo","107").indexOf(vehicle)){
                    put("vehicle",listOf("C1","Aygo","107")[it]);render()
                }
                if(features.model)row("Body style",listOf("3 doors","5 doors"),if(doors=="5")1 else 0){put("doors",if(it==1)"5" else "3");render()}
                row("Paint",palette.map{""},palette.indexOf(get("paint","#328AFF")),palette){put("paint",palette[it]);render()}
                row("Background",listOf("Match car","Independent"),if(get("theme")=="")0 else 1){
                    put("theme",if(it==0)"" else get("paint","#328AFF"));render()
                }
                row("Theme color",palette.map{""},palette.indexOf(get("theme")),palette){put("theme",palette[it]);render()}
            }
            PreferenceGroup.DRIVING -> {
                row("GPS",listOf("Off","Automatic","Check GPS"),if(on("noGPS"))0 else 1){
                    if(it==2){
                        if(on("noGPS"))toast("Select Automatic to check GPS") else checkGps()
                    }else{
                        put("noGPS",(it==0).toString())
                        if(it==0){
                            gpsStop()
                            daylightMinute=-1
                            refreshDaylight()
                            suggestion=null
                            if(!hasObdSpeed())trip.pause()
                            history.forEach{sample->sample[0]=Double.NaN}
                        }else if(precise)gpsStart() else askGPS()
                        handler.removeCallbacks(tick);handler.post(tick)
                        render()
                    }
                }
                if(on("noGPS") && features.model){
                    row("Offline scene",listOf("Static","Road"),if(on("manualRoad"))1 else 0){chooseScene(it==1)}
                    if(on("manualRoad"))row("Road pace",(1..5).map{it.toString()},roadLevel-1){
                        put("roadLevel",(it+1).toString());render()
                    }
                }else if(!on("noGPS"))toggle("GPS suggested gear","hideSuggestion",listOf("On","Off"))
                if(!on("noGPS") || enabled){
                    val unit=if(on("mph")).621371 else 1.0
                    val limit=(warningLimit*unit).roundToInt()
                    row("Speed warning",listOf("Off","− 5",if(limit==0)"Set limit" else "$limit "+units[0],"+ 5"),if(limit==0)0 else 2){
                        if(it==2){
                            val picker=NumberPicker(widgetContext).apply{
                                minValue=5
                                maxValue=if(on("mph"))125 else 200
                                value=if(limit>0)limit else if(on("mph"))50 else 80
                                wrapSelectorWheel=false
                                descendantFocusability=ViewGroup.FOCUS_BLOCK_DESCENDANTS
                            }
                            dialogBuilder().setTitle("Red speed warning above ("+units[0]+")")
                                .setView(picker).setNegativeButton("Cancel",null)
                                .setPositiveButton("Save"){_,_->put("warningKmh",(picker.value/unit).toString());render()}.show()
                        }else{
                            val next=if(it==0)0 else ((if(limit==0)if(on("mph"))50 else 80 else limit)+(it-2)*5)
                                .coerceIn(5,if(on("mph"))125 else 200)
                            put("warningKmh",(next/unit).toString())
                            render()
                        }
                    }
                    if(features.model)row("Live road motion",listOf("Adaptive","Off","5 speeds"),if(on("still"))1 else 0){
                        if(it==2)go("Road motion") else {put("still",(it==1).toString());render()}
                    }
                }
                if(!manualScene || enabled)toggle("Speed units","mph",listOf("km/h","mph"))
            }
            PreferenceGroup.APPS -> {
                toggle("CarPlay / Auto button","showPrimary")
                if(on("showPrimary")){
                    row("Shortcut position",listOf("Left","Right"),if(on("right"))1 else 0){put("right",(it==1).toString());render()}
                    val styles=PrimaryStyle.values()
                    row("Button style",styles.map{it.label},primaryStyle.ordinal){
                        put("primaryStyle",styles[it].name)
                        render()
                    }
                    val selected=shortcut(0)?.name ?: if(get("app0").isBlank())"Auto · no receiver" else "App unavailable"
                    row("Primary app",listOf(selected,"Choose app")){pick(0)}
                }
                row("Dock apps",(1..3).map{shortcut(it)?.name?:if(it==3)"Maps" else "Slot $it"}){pick(it+1)}
                row("Default launcher",listOf("Android Home settings")){open(Intent(Settings.ACTION_HOME_SETTINGS))}
            }
            PreferenceGroup.OBD -> {
                row("OBD2 diagnostics",listOf("Off","On"),if(enabled)1 else 0){setDiagnostics(it==1)}
                if(enabled){
                    row("OBD connection",listOf(mode,"Choose source")){sources()}
                    val gearRow=LinearLayout(this).apply{
                        gravity=Gravity.CENTER_VERTICAL
                        setPadding(dp(15),0,dp(16),0)
                        background=box(surface,17)
                        addView(Glyph(context,"Shift",highlight),dp(23),dp(23))
                    }
                    val hints=Switch(widgetContext).apply{
                        setTextSize(TypedValue.COMPLEX_UNIT_PX,16*scale)
                        setTextColor(ink)
                        setPadding(dp(11),0,0,0)
                        setOnCheckedChangeListener { _,checked ->
                            if(isEnabled && checked==on("noEco"))put("noEco",(!checked).toString())
                        }
                    }
                    gearRow.addView(hints,-1,-1)
                    stack.addView(gearRow,LinearLayout.LayoutParams(-1,rowHeight).apply{bottomMargin=gap})
                    updates.add{
                        val gear=currentGear()
                        hints.isEnabled=gear!=null
                        hints.isChecked=Engine.hintsEnabled(gear,on("noEco"))
                        hints.text=if(gear==null)"Shift arrows  ·  Waiting for OBD speed and RPM" else "Shift arrows"
                    }
                    if(mode=="Simulator")run{
                        row("Overheat simulation",listOf("Off","On"),if(hot)1 else 0){hot=it==1;codes=if(hot)listOf("P0217") else emptyList();render()}
                    }
                    toggle("Auto-connect","auto")
                    val rates=listOf("9600","38400","57600","115200")
                    row("USB baud",rates,rates.indexOf(get("baud","38400"))){put("baud",rates[it]);render()}
                    val ratio=get("scale","1").toDouble()
                    row("Gear calibration",listOf("− 1%","Reset · ${(ratio*100).roundToInt()}%","+ 1%")){
                        put("scale",(if(it==1)1.0 else (ratio+(it-1)*.01).coerceIn(.75,1.25)).toString());render()
                    }
                }
            }
            PreferenceGroup.ADVANCED -> {
                toggle("Advanced mode","advanced")
                if(features.advanced){
                    row("Dashboard visual",listOf("Brand logo","3D car"),if(features.model)1 else 0){
                        put("logoOnly",(it==0).toString())
                        if(it==0)CarView.trim()
                        render()
                    }
                    if(features.model)toggle("Drag to rotate","lockOrbit",listOf("On","Off"))
                    toggle("Dashboard media","hideMedia",listOf("On","Off"))
                }
                if(features.model)row("3D renderer",listOf("Auto · GPU","Software"),if(on("software"))1 else 0){
                    put("software",(it==1).toString())
                    CarView.trim()
                    render()
                }
                row("C1 Drive   ${packageManager.getPackageInfo(packageName,0).versionName}",listOf("About & credits")){info("C1 Drive","Independent launcher for C1, Aygo and 107. No manufacturer affiliation or endorsement. Vehicle trademarks belong to their owners. Historic marque artwork via Carlogos.org.\n\nC1 mesh by 3DDomino, Sketchfab, CC BY 4.0. Adapted geometry, materials and profiles.\n\nUse the factory instruments. Configure only when parked.")}
            }
        }
    }
    private fun info(title:String,message:String){
        dialogBuilder().setTitle(title).setMessage(message).setPositiveButton("OK",null).show()
    }
    private val guides by lazy{JSONObject(assets.open("guides.json").bufferedReader().use{it.readText()})}
    private fun guide(i:Int){
        val g=guides.getJSONObject(Engine.keys[i])
        val bands=g.getJSONArray("bands")
        val reading=(0 until bands.length()).map{bands.getJSONArray(it)}.firstOrNull{(if(i==0)roadSpeed() else data[i])<it.getDouble(0)}
        val advice=reading?.let{it.getString(1)+"\n"+it.getString(2)}?:"No current reading"
        info(g.getString("title")+"   "+value(i)+" "+units[i],advice+"\n\n"+g.getString("note")+"\n\n2010 C1 handbook · pp. "+g.getString("pages")+"\n"+g.getString("book"))
    }
    private var graphIndex=0
    private fun graphs(){
        val x=left
        val i=graphIndex
        panel(x,87,856,395)
        val chooser=txt(names[i]+"  ▾",x+16,100,228,55,18,ink,true,Gravity.CENTER)
        button(chooser,mutedButton){choose("Reading",names){graphIndex=it;render()}}
        val v=txt("",x+262,100,300,55,24,highlight,true)
        button(txt("Reading guide",x+633,100,204,55,16,ink,true,Gravity.CENTER),mutedButton){guide(i)}
        val chart=Chart(this,highlight).apply{light=day}
        place(chart,x+28,164,800,250)
        val foot=txt("",x+25,419,800,51,16,secondary)
        updates.add{
            v.text=value(i)+" "+units[i]
            chart.values=history.map{if(i==0 && on("mph"))it[i]*.621371 else it[i]}
            chart.signed=i>=7 || i==6 || i==2
            chart.limit=listOf(150.0,7000.0,125.0,16.0,100.0,100.0,90.0,40.0,40.0)[i]
            chart.invalidate()
            foot.text=if(!live && (i!=0 || !roadSpeed().isFinite()))"Choose a source to see live readings" else "Rolling history    ·    ${history.size} / 120 samples"
        }
        foot.setOnClickListener{sources()}
    }
    private fun faults(){
        val x=left
        panel(x,88,856,392)
        val heading=txt("Stored diagnostic codes",x+22,103,480,53,22,ink,true)
        val output=label("",18,secondary).apply{isSingleLine=false;gravity=Gravity.LEFT}
        place(ScrollView(widgetContext).apply{addView(output)},x+22,174,807,212)
        val dictionary=JSONObject(assets.open("dictionary.json").bufferedReader().use{it.readText()})
        updates.add{
            heading.text=if(mode=="Simulator")"Simulated codes" else "Stored diagnostic codes"
            val message=codes?.joinToString("\n\n"){it+"     "+dictionary.optString(it,"See workshop documentation")}
            output.text=when(message){null->"Run a scan with the ignition on.";""->"No stored codes reported.";else->message}
        }
        button(txt("Read codes",x+22,399,192,60,17,onHighlight,true,Gravity.CENTER),highlight){
            if(!live)sources() else if(mode=="Simulator"){codes=if(hot)listOf("P0217") else emptyList();render()}else adapter?.request="03"
        }
        button(txt("Clear codes",x+230,399,192,60,17,appearance.danger,true,Gravity.CENTER),if(day)0x1af34224 else 0x24ff8266){
            if(!live)return@button sources()
            dialogBuilder().setTitle("Clear stored codes?").setMessage("Park with ignition on and engine off. Clearing also resets freeze frames and emissions readiness. It does not repair faults.")
                .setNegativeButton("Cancel",null).setPositiveButton("Clear"){_,_->
                    if(mode=="Simulator"){codes=emptyList();hot=false;render()}else adapter?.request="04"
                }.show()
        }
    }
    private var scanStop:(()->Unit)?=null
    private var pendingMode=""
    private var usbReceiver:BroadcastReceiver?=null
    private fun sources(){
        if(!enabled)return
        val choices=listOf("Offline","Simulator","USB","Classic","BLE")
        choose("OBD source",choices){index->
            val source=choices[index]
            if(index<2)connect(source,"") else if(index==2)usbList() else radio(source)
        }
    }
    private fun usbList(){
        if(!enabled)return
        val manager=getSystemService(UsbManager::class.java)
        val devices=UsbSerialProber.getDefaultProber().findAllDrivers(manager).map{it.device}
        if(devices.isEmpty())return toast("No supported USB serial adapter")
        fun key(d:android.hardware.usb.UsbDevice)="%04x:%04x".format(d.vendorId,d.productId)
        choose("USB serial",devices.map{key(it)+"  "+it.deviceName}){i->
            val d=devices[i]
            val id=if(devices.count{key(it)==key(d)}>1)d.deviceName else key(d)
            if(manager.hasPermission(d))connect("USB",id) else {
                val action="$packageName.USB_ACCESS"
                usbReceiver?.let{unregisterReceiver(it)}
                val receiver=object:BroadcastReceiver(){
                    override fun onReceive(c:Context,intent:Intent){
                        unregisterReceiver(this);usbReceiver=null
                        if(manager.hasPermission(d))connect("USB",id)else toast("USB permission denied")
                    }
                }
                usbReceiver=receiver
                if(Build.VERSION.SDK_INT>=33)registerReceiver(receiver,IntentFilter(action),RECEIVER_NOT_EXPORTED)
                else registerReceiver(receiver,IntentFilter(action))
                manager.requestPermission(d,PendingIntent.getBroadcast(this,d.deviceId,Intent(action).setPackage(packageName),PendingIntent.FLAG_IMMUTABLE))
            }
        }
    }
    private fun radio(source:String){
        if(!enabled)return
        val required=if(Build.VERSION.SDK_INT>=31)arrayOf("android.permission.BLUETOOTH_CONNECT","android.permission.BLUETOOTH_SCAN")
            else arrayOf("android.permission.ACCESS_FINE_LOCATION")
        if(required.any{checkSelfPermission(it)!=PackageManager.PERMISSION_GRANTED}){
            pendingMode=source;requestPermissions(required,42);return
        }
        val bt=BluetoothAdapter.getDefaultAdapter()
        if(bt==null || !bt.isEnabled)return toast("Enable Bluetooth in Settings")
        val found=linkedMapOf<String,String>()
        fun show(){
            if(found.isEmpty())toast("No devices found")
            else choose("Choose adapter",found.map{it.value+"  "+it.key}){connect(source,found.keys.elementAt(it))}
        }
        if(source=="Classic"){
            bt.bondedDevices.forEach{found[it.address]=it.name?:"Paired device"}
            show()
        }else{
            val scanner=bt.bluetoothLeScanner?:return toast("BLE unavailable")
            val cb=object:ScanCallback(){
                override fun onScanResult(type:Int,result:ScanResult){found[result.device.address]=result.device.name?:"BLE"}
            }
            scanStop?.invoke()
            val stop={runCatching{scanner.stopScan(cb)};Unit}
            scanStop=stop;toast("Searching for BLE adapters…")
            scanner.startScan(cb)
            handler.postDelayed({if(scanStop===stop){stop();scanStop=null;if(visible)show()}},6000)
        }
    }
    override fun onRequestPermissionsResult(code:Int,permissions:Array<out String>,results:IntArray){
        super.onRequestPermissionsResult(code,permissions,results)
        if(code==43){
            if(precise)gpsStart() else toast("Precise location is needed for GPS speed")
            if(visible){handler.removeCallbacks(tick);handler.post(tick)}
            return
        }
        if(!enabled || pendingMode.isEmpty())return
        if(code==42 && results.isNotEmpty() && results.all{it==0})radio(pendingMode) else toast("Bluetooth permission needed")
    }
    private fun connect(source:String,id:String){
        if(!enabled && source!="Offline")return
        trip.pause()
        val previous=adapter
        adapter=null
        data.fill(Double.NaN);history.clear();codes=null;hot=false
        mode=source
        status=when(source){"Simulator"->"Demo";"Offline"->"Offline";else->"Connecting"}
        if(!live)put("mode","Offline")
        val next=if(source=="Offline" || source=="Simulator")null else Adapter(applicationContext)
        adapter=next
        if(visible){handler.removeCallbacks(tick);handler.post(tick)}
        render()
        workers.execute{
            previous?.close()
            if(next!=null && enabled && adapter===next)try{
                next.run(source,id,get("baud","38400").toInt()){sample,trouble,note,sampledAt,rpmAt->
                    runOnUiThread{
                        if(enabled && adapter===next){
                            if(status=="Connecting"){put("mode",source);put("address",id)}
                            status=note.ifBlank{if(sample.all{it.isNaN()})"No ECU data" else "Live"}
                            codes=trouble;publish(sample,sampledAt,rpmAt)
                        }
                    }
                }
            }catch(e:Exception){
                runOnUiThread{
                    if(enabled && adapter===next){
                        adapter=null;mode="Offline";status="Disconnected"
                        data.fill(Double.NaN);codes=null;render()
                        toast(e.message?:"Connection lost")
                    }
                }
            }finally{next.close()}
        }
    }
    private fun publish(sample:DoubleArray,sampledAt:Long=SystemClock.elapsedRealtime(),rpmAt:Long=sampledAt){
        rpmStamp=rpmAt
        speedStamp=sampledAt
        data=sample
        lastData=SystemClock.elapsedRealtime()
        if(visible && mode!="Simulator" && sample[0].isFinite())trip.sample(sampledAt,lastData,sample[0]/3.6,0f)
        recordHistory(lastData)
        if(visible)updates.forEach{it()}
    }
    private fun recordHistory(now:Long){
        if(now-lastSample>=500){
            if(history.size>=120)history.removeFirst()
            history.addLast(data.copyOf().apply{this[0]=roadSpeed()});lastSample=now
        }
    }
    private fun pulse(){
        if(!enabled)return
        if(mode=="Simulator")publish(Engine.simulate(SystemClock.elapsedRealtime()/1000.0,hot))
        if(live && SystemClock.elapsedRealtime()-lastData<3000)
            gauge.update(value(0)+" "+units[0],(if(mode=="Simulator")"Demo · " else "")+value(1)+" rpm   "+value(2)+" °C")
    }
    private val tick=object:Runnable{
        override fun run(){
            if(!visible)return
            if(refreshDaylight())render()
            if(cleaning!=null && roadSpeed()>=1.0)cleaning?.dismiss()
            if(mode=="Simulator")pulse()
            else if(!live)updates.forEach{it()}
            else if(lastData>0 && SystemClock.elapsedRealtime()-lastData>3500 && data.any{it.isFinite()}){
                data.fill(Double.NaN)
                updates.forEach{it()}
            }
            if(live && mode!="Simulator" && (!hasObdSpeed() || SystemClock.elapsedRealtime()-rpmStamp>3000))updates.forEach{it()}
            if(gpsRegistered && !on("noGPS") && !live && !roadSpeed().isFinite())trip.expire(SystemClock.elapsedRealtime())
            val pause=when{
                mode=="Simulator" -> 200L
                live || gpsRegistered -> 1000L
                else -> 60020L-System.currentTimeMillis()%60000L
            }
            handler.postDelayed(this,pause)
        }
    }
}
