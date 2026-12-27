package com.c1drive.dashboard

internal enum class PreferenceGroup(val title:String,val icon:String,val hint:String) {
    DISPLAY("Display","Sun","Choose how your home screen looks and when it changes."),
    VEHICLE("My car","Car","Match the car and background to your vehicle."),
    DRIVING("Driving","Road","Set the speed source, driving cues and road animation."),
    APPS("Shortcuts","Apps","Choose your apps and where to reach them."),
    OBD("Diagnostics","Graphs","Connect an OBD2 adapter or try the simulator."),
    ADVANCED("Advanced","Preferences","Fine-tune the dashboard or check the app version.")
}

internal enum class QuickAction(val title:String,val icon:String) {
    WIFI("Wi-Fi","Wifi"),
    BLUETOOTH("Bluetooth","Bluetooth"),
    TRIP("Trip","Road"),
    OBD("OBD","Graphs"),
    DIM("Dim screen","Moon"),
    CLEAN("Clean screen","Clean");

    companion object {
        fun visible(trip:Boolean,diagnostics:Boolean)=values().filter{
            (it!=TRIP || trip) && (it!=OBD || diagnostics)
        }
    }
}
