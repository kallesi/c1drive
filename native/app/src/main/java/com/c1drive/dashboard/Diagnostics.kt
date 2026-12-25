package com.c1drive.dashboard

/** Only an explicit opt-in can enable diagnostics, even after a legacy migration. */
internal class Diagnostics(saved: String?) {
    val enabled = saved=="true"
    val dock = listOf("Apps","Drive") + (if(enabled) listOf("Graphs","Faults") else emptyList()) +
        listOf("Clock","Files","Calculator","Controls","Settings","Preferences")
    fun allows(page:String) = enabled || (page!="Graphs" && page!="Faults")
    fun reconnect(auto:Boolean,source:String,address:String) = enabled && auto &&
        source in listOf("BLE","USB","Classic") && address.isNotBlank()
}
