package com.c1drive.dashboard

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import java.util.concurrent.Future
import java.util.concurrent.Executors
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.*
import android.service.notification.NotificationListenerService
import android.view.KeyEvent

// Android requires notification access to discover other apps' media sessions.
// This service never examines or stores notification contents.
class PlaybackAccess:NotificationListenerService()

class Player(private val context:Context,private val changed:()->Unit){
    private val sessions=context.getSystemService(MediaSessionManager::class.java)
    private val component=ComponentName(context,PlaybackAccess::class.java)
    private var current:MediaController?=null
    var art:Bitmap?=null
        private set
    private val main=Handler(Looper.getMainLooper())
    private var request:Future<*>?=null
    private var revision=0
    private companion object {
        val decoder=Executors.newSingleThreadExecutor()
    }
    // Read only local cover URIs. Sample before allocation on low-memory radios.
    private fun thumbnail(uri:Uri):Bitmap?{
        val options=BitmapFactory.Options().apply{inJustDecodeBounds=true;inSampleSize=1}
        fun decode()=context.contentResolver.openInputStream(uri)?.use{
            BitmapFactory.decodeStream(it,null,options)
        }
        decode()
        val edge=maxOf(options.outWidth,options.outHeight)
        if(edge !in 1..16384)return null
        options.inJustDecodeBounds=false
        while(edge/options.inSampleSize>192)options.inSampleSize*=2
        return decode()
    }
    private fun updateArt(metadata:MediaMetadata?){
        val id=++revision
        request?.cancel(true)
        request=null
        art=metadata?.description?.iconBitmap?.takeUnless{it.isRecycled}
        if(art!=null)return
        val uri=metadata?.description?.iconUri?.takeIf{it.scheme=="content"} ?: return
        request=decoder.submit{
            val bitmap=runCatching{thumbnail(uri)}.getOrNull()
            main.post{
                if(id==revision){
                    art=bitmap
                    changed()
                }
            }
        }
    }
    private val callback=object:MediaController.Callback(){
        override fun onMetadataChanged(metadata:MediaMetadata?){updateArt(metadata);changed()}
        override fun onPlaybackStateChanged(state:PlaybackState?)=changed()
        override fun onSessionDestroyed(){select(emptyList())}
    }
    private fun select(list:List<MediaController>){
        current?.unregisterCallback(callback)
        current=list.firstOrNull{it.playbackState?.state==PlaybackState.STATE_PLAYING} ?: list.firstOrNull()
        current?.registerCallback(callback)
        updateArt(current?.metadata)
        changed()
    }
    private val listener=MediaSessionManager.OnActiveSessionsChangedListener{select(it.orEmpty())}
    fun resume(){
        try{
            sessions.addOnActiveSessionsChangedListener(listener,component)
            select(sessions.getActiveSessions(component))
        }catch(_:SecurityException){select(emptyList())}
    }
    fun pause(){
        runCatching{sessions.removeOnActiveSessionsChangedListener(listener)}
        current?.unregisterCallback(callback)
        current=null
        updateArt(null)
    }
    val title get()=current?.metadata?.description?.title?.toString()?.takeIf{it.isNotBlank()} ?: "Music"
    val artist get()=current?.metadata?.description?.subtitle?.toString()
    val playing get()=current?.playbackState?.state==PlaybackState.STATE_PLAYING
    fun key(code:Int){
        val controls=current?.transportControls
        if(controls!=null){
            when(code){
                KeyEvent.KEYCODE_MEDIA_NEXT->controls.skipToNext()
                KeyEvent.KEYCODE_MEDIA_PREVIOUS->controls.skipToPrevious()
                else->if(playing)controls.pause() else controls.play()
            }
        }else{
            val audio=context.getSystemService(AudioManager::class.java)
            for(action in 0..1)audio.dispatchMediaKeyEvent(KeyEvent(action,code))
        }
    }
}
