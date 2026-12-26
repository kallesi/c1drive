@file:Suppress("DEPRECATION","MissingPermission")
package com.c1drive.dashboard

import android.bluetooth.*
import android.content.Context
import android.hardware.usb.UsbManager
import android.os.SystemClock
import com.hoho.android.usbserial.driver.*
import java.util.UUID
import java.util.concurrent.*
import java.io.Closeable

class Adapter(private val context:Context) : Closeable {
    private val incoming=LinkedBlockingQueue<String>(64)
    private var send: (ByteArray)->Unit = {}
    @Volatile private var closed=false
    private var socket:BluetoothSocket?=null
    private var gatt:BluetoothGatt?=null
    private var port:UsbSerialPort?=null
    private val ready=CountDownLatch(1)
    private val callback=object:BluetoothGattCallback(){
        override fun onConnectionStateChange(g:BluetoothGatt,status:Int,state:Int){
            if(state==BluetoothProfile.STATE_CONNECTED && status==0)g.discoverServices()
            else if(state==BluetoothProfile.STATE_DISCONNECTED){closed=true;ready.countDown()}
        }
        override fun onServicesDiscovered(g:BluetoothGatt,status:Int){
            if(status!=0)return
            for(s in g.services.sortedBy{if(it.uuid.toString().take(8) in listOf("0000fff0","0000ffe0","000018f0","6e400001"))0 else 1}){
                val rx=s.characteristics.firstOrNull{it.properties and 48 !=0} ?:continue
                val tx=s.characteristics.filter{it.properties and 12 !=0}.minByOrNull{if(it===rx)1 else 0} ?:continue
                val d=rx.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")) ?:continue
                if(!g.setCharacteristicNotification(rx,true))continue
                d.value=if(rx.properties and 16!=0) BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE else BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                send={bytes ->
                    tx.writeType=if(tx.properties and 8!=0)2 else 1
                    tx.value=bytes
                    check(g.writeCharacteristic(tx)){"BLE write failed"}
                }
                if(g.writeDescriptor(d))return
            }
        }
        override fun onDescriptorWrite(g:BluetoothGatt,d:BluetoothGattDescriptor,status:Int){
            if(status!=0)closed=true
            ready.countDown()
        }
        override fun onCharacteristicChanged(g:BluetoothGatt,c:BluetoothGattCharacteristic){
            incoming.offer(String(c.value,Charsets.US_ASCII))
        }
    }

    private fun open(mode:String,id:String,baud:Int){
        if(mode=="USB"){
            val manager=context.getSystemService(UsbManager::class.java)
            val driver=UsbSerialProber.getDefaultProber().findAllDrivers(manager).singleOrNull{
                val d=it.device
                id=="%04x:%04x".format(d.vendorId,d.productId) || id==d.deviceName
            } ?:error("Choose a connected USB adapter")
            val p=driver.ports.first()
            port=p
            p.open(manager.openDevice(driver.device) ?:error("Allow USB access first"))
            p.setParameters(baud,8,1,0)
            runCatching { p.dtr=true;p.rts=true }
            send={p.write(it,1500)}
        } else {
            val device=BluetoothAdapter.getDefaultAdapter().getRemoteDevice(id)
            if(mode=="BLE"){
                gatt=device.connectGatt(context,false,callback,BluetoothDevice.TRANSPORT_LE)
                check(ready.await(12,TimeUnit.SECONDS) && !closed){"BLE connection failed"}
            } else {
                val s=device.createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805f9b34fb"))
                socket=s
                s.connect()
                send={s.outputStream.write(it)}
            }
        }
    }

    private val buffer=ByteArray(512)
    private fun ask(command:String):String{
        check(!closed){"Disconnected"}
        send((command+"\r").toByteArray())
        val deadline=SystemClock.elapsedRealtime()+if(command=="ATZ" || command=="0100")12000 else 4000
        val result=StringBuilder()
        while(!closed && result.length<4096 && SystemClock.elapsedRealtime()<deadline){
            val p=port
            val stream=socket?.inputStream
            if(p!=null){
                val n=p.read(buffer,150)
                if(n>0)result.append(String(buffer,0,n))
            }else if(stream!=null){
                if(stream.available()>0){
                    val n=stream.read(buffer)
                    if(n>0)result.append(String(buffer,0,n))
                }else Thread.sleep(12)
            }else incoming.poll(150,TimeUnit.MILLISECONDS)?.let{result.append(it)}
            if(result.contains(">"))return result.toString()
        }
        error("No response to $command")
    }

    @Volatile var request=""
    fun run(mode:String,id:String,baud:Int,update:(DoubleArray,List<String>?,String,Long,Long)->Unit){
        open(mode,id,baud)
        for(cmd in listOf("ATZ","ATE0","ATL0","ATS0","ATH0","ATSP0","0100"))ask(cmd)
        val data=DoubleArray(9){Double.NaN}
        val slow=intArrayOf(2,3,4,6,7,8)
        var cycle=0
        var codes:List<String>?=null
        var message=""
        var last=0L
        var speedStamp=0L
        var rpmStamp=0L
        while(!closed){
            val action=request
            if(action.isNotEmpty()){
                request=""
                message=if(action=="04" && !(data[0]==0.0 && data[1]==0.0)) "Stop and switch engine off"
                    else if(action=="04" && Engine.packets(ask("04")).none{it.startsWith("44")}) "Clear not confirmed"
                    else {
                        codes=Engine.codes(ask("03"))
                        if(codes==null)"Scan failed" else "Scan complete"
                    }
            }
            for(i in intArrayOf(1,0,5,slow[cycle++%6])){
                data[i]=Engine.decode(i,ask(Engine.commands[i])) ?:Double.NaN
                val now=SystemClock.elapsedRealtime()
                if(i==0)speedStamp=now
                if(i==1)rpmStamp=now
                if(now-last>120 || i==0){ update(data.copyOf(),codes,message,speedStamp,rpmStamp);last=now }
            }
        }
    }
    override fun close(){
        closed=true
        ready.countDown()
        runCatching{socket?.close()}
        runCatching{port?.close()}
        runCatching{gatt?.close()}
    }
}
