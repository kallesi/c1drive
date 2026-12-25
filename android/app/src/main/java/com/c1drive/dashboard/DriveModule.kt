package com.c1drive.dashboard

import android.app.PendingIntent
import android.content.*
import android.graphics.Bitmap
import android.graphics.Canvas
import android.hardware.usb.*
import android.provider.Settings
import android.util.Base64
import androidx.core.content.ContextCompat
import com.facebook.react.ReactPackage
import com.facebook.react.bridge.*
import com.facebook.react.modules.core.DeviceEventManagerModule.RCTDeviceEventEmitter
import com.facebook.react.uimanager.ViewManager
import com.hoho.android.usbserial.driver.*
import com.hoho.android.usbserial.util.SerialInputOutputManager
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

class DrivePackage : ReactPackage {
  override fun createNativeModules(c: ReactApplicationContext) = listOf<NativeModule>(DriveModule(c))
  override fun createViewManagers(c: ReactApplicationContext) = listOf<ViewManager<*, *>>(CarViewManager())
}

class DriveModule(private val ctx: ReactApplicationContext) : ReactContextBaseJavaModule(ctx) {
  override fun getName() = "Drive"
  private val worker = Executors.newSingleThreadExecutor()
  private val apps = Executors.newSingleThreadExecutor()
  private val usb get() = ctx.getSystemService(Context.USB_SERVICE) as UsbManager
  private val permission = ctx.packageName + ".USB_PERMISSION"
  private var pending: Request? = null
  private data class Request(val device: UsbDevice, val baud: Int, val token: String, val result: Promise)
  private var active: Request? = null
  private var port: UsbSerialPort? = null
  private var reader: SerialInputOutputManager? = null

  private fun emit(event: String, data: Any?) {
    if (ctx.hasActiveReactInstance()) ctx.getJSModule(RCTDeviceEventEmitter::class.java).emit(event, data)
  }

  private val receiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
      worker.execute {
        if (intent.action == permission) {
          val req = pending ?: return@execute
          pending = null
          if (usb.hasPermission(req.device)) connect(req)
          else req.result.reject("USB_PERMISSION", "USB access denied")
        } else {
          val connected = usb.deviceList.values
          active?.let { if (it.device !in connected) {
            closePort()
            emit("usbLost", it.token)
          }}
          pending?.let { if (it.device !in connected) {
            pending = null
            it.result.reject("USB_DETACHED", "USB unplugged")
          }}
          emit("usbChanged", null)
        }
      }
    }
  }

  private val gauge = FloatingGauge(ctx) { emit("overlayPulse", null) }
  private val lifecycle = object : LifecycleEventListener {
    override fun onHostResume() = gauge.hide()
    override fun onHostPause() {}
    override fun onHostDestroy() = gauge.hide()
  }

  @ReactMethod fun canFloat(p: Promise) = p.resolve(Settings.canDrawOverlays(ctx))
  @ReactMethod fun updateGauge(value: String, detail: String) {
    ctx.runOnUiQueueThread { gauge.update(value, detail) }
  }
  init {
    ctx.addLifecycleEventListener(lifecycle)
    ContextCompat.registerReceiver(ctx, receiver, IntentFilter(permission).apply {
      addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
      addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
    }, ContextCompat.RECEIVER_NOT_EXPORTED)
  }

  private fun drivers() = UsbSerialProber.getDefaultProber().findAllDrivers(usb)
  private fun id(d: UsbDevice) = "%04x:%04x".format(d.vendorId,d.productId)

  @ReactMethod fun usbList(p: Promise) {
    worker.execute {
      try {
        val list = drivers()
        val result = Arguments.createArray()
        list.forEach { driver ->
          val d = driver.device
          val key = id(d)
          val duplicate = list.count { id(it.device) == key } > 1
          result.pushMap(Arguments.createMap().apply {
            putString("name", driver.javaClass.simpleName.removeSuffix("SerialDriver") + " USB")
            putString("id", if (duplicate) "$key#${d.deviceId}" else key)
          })
        }
        p.resolve(result)
      } catch (e: Exception) { p.reject("USB_LIST", e) }
    }
  }

  @ReactMethod fun usbOpen(key: String, baud: Int, token: String, p: Promise) {
    worker.execute {
      try {
        val d = drivers().map { it.device }.singleOrNull {
          id(it) == key || id(it) + "#" + it.deviceId == key
        } ?: error("Select a connected USB adapter")
        pending?.result?.reject("USB_CANCEL", "Connection replaced")
        pending = null
        closePort()
        val req = Request(d, baud, token, p)
        if (usb.hasPermission(d)) connect(req) else {
          pending = req
          val intent = PendingIntent.getBroadcast(ctx, d.deviceId, Intent(permission).setPackage(ctx.packageName),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
          usb.requestPermission(d, intent)
        }
      } catch (e: Exception) { pending = null; p.reject("USB_OPEN", e) }
    }
  }

  private fun connect(req: Request) {
    try {
      val serial = drivers().first { it.device == req.device }.ports.first()
      val connection = usb.openDevice(req.device) ?: error("Cannot open USB adapter")
      port = serial
      serial.open(connection)
      serial.setParameters(req.baud, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
      runCatching { serial.dtr = true }
      runCatching { serial.rts = true }
      active = req
      reader = SerialInputOutputManager(serial, object : SerialInputOutputManager.Listener {
        override fun onNewData(bytes: ByteArray) {
          emit("usbChunk", Arguments.createMap().apply {
            putString("token", req.token)
            putString("data", String(bytes, Charsets.US_ASCII))
          })
        }
        override fun onRunError(error: Exception) {
          worker.execute { if (active == req) { closePort(); emit("usbLost", req.token) } }
        }
      })
      reader?.start()
      req.result.resolve(true)
    } catch (e: Exception) { closePort(); req.result.reject("USB_CONNECT", e) }
  }

  @ReactMethod fun usbWrite(token: String, text: String, p: Promise) {
    worker.execute {
      try {
        check(active?.token == token)
        checkNotNull(port).write(text.toByteArray(Charsets.US_ASCII), 1500)
        p.resolve(true)
      } catch (e: Exception) { p.reject("USB_WRITE", e) }
    }
  }

  private fun closePort() {
    active = null
    runCatching { reader?.stop() }
    runCatching { port?.close() }
    reader = null
    port = null
  }

  @ReactMethod fun usbClose(token: String) {
    worker.execute {
      if (active?.token == token) closePort()
      if (pending?.token == token) {
        pending?.result?.reject("USB_CANCEL", "Connection cancelled")
        pending = null
      }
    }
  }

  override fun invalidate() {
    ctx.removeLifecycleEventListener(lifecycle)
    ctx.runOnUiQueueThread { gauge.hide() }
    ctx.unregisterReceiver(receiver)
    worker.execute { closePort() }
    apps.shutdown()
    worker.shutdown()
    super.invalidate()
  }

  private fun launchers() = ctx.packageManager.queryIntentActivities(
    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
  ).filter { it.activityInfo.exported && it.activityInfo.packageName != ctx.packageName }

  @ReactMethod fun listApps(p: Promise) {
    apps.execute {
      try {
        val list = Arguments.createArray()
        val pm = ctx.packageManager
        launchers().forEach { info ->
          val entry = Arguments.createMap()
          entry.putString("id", ComponentName(info.activityInfo.packageName, info.activityInfo.name).flattenToString())
          entry.putString("name", info.loadLabel(pm).toString())
          runCatching {
            val icon = info.loadIcon(pm)
            val image = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888)
            icon.setBounds(0,0,72,72)
            icon.draw(Canvas(image))
            val bytes = ByteArrayOutputStream()
            image.compress(Bitmap.CompressFormat.PNG, 100, bytes)
            entry.putString("icon","data:image/png;base64," + Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP))
          }
          list.pushMap(entry)
        }
        p.resolve(list)
      } catch (e: Exception) { p.reject("APPS", e) }
    }
  }

  @ReactMethod fun launch(key: String, floating: Boolean, accent: String, hours12: Boolean, p: Promise) {
    try {
      val intent = when(key) {
        "overlay" -> Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + ctx.packageName))
        "home" -> Intent(Settings.ACTION_HOME_SETTINGS)
        "settings" -> Intent(Settings.ACTION_SETTINGS)
        else -> {
          val component = requireNotNull(ComponentName.unflattenFromString(key))
          check(launchers().any { it.activityInfo.name == component.className && it.activityInfo.packageName == component.packageName })
          Intent.makeMainActivity(component).addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
      }
      ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
      if (floating) ctx.runOnUiQueueThread { gauge.show(accent, hours12) }
      p.resolve(true)
    } catch (e: Exception) { p.reject("LAUNCH", e) }
  }
}
