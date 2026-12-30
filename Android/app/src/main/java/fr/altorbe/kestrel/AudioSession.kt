package fr.altorbe.kestrel

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo

class AudioSession : Service() {
    companion object {
        var running: AudioSession? = null
            private set
    }
    override fun onDestroy() {
        if (running === this) running = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?) = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val mic = intent?.getBooleanExtra("mic",false)==true
        val owner = MainActivity.current
        val stop = PendingIntent.getBroadcast(this,1,Intent(this,Stop::class.java),PendingIntent.FLAG_IMMUTABLE)
        val note = Notification.Builder(this,"control")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(if (mic) "Kestrel · Mains libres" else "Kestrel · Lecture audio")
            .setContentText(if (mic && owner?.screenEnabled==true && owner.engine==Engine.CHATGPT) "Micro · Écran complet envoyé à ChatGPT à la demande" else if (mic) "Micro actif entre les réponses" else "Réponse vocale en cours")
            .setOngoing(true).setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(null,"Arrêter",stop).build()).build()
        try {
            startForeground(23,note,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK or
                (if (mic) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0))
            running = this
            if (owner == null || !owner.audioNeeded(mic)) stopSelf(startId)
            else if (mic) owner.onMicReady()
        } catch (_: RuntimeException) {
            stopSelf(startId)
            if (mic) owner?.audioFailed()
        }
        return START_NOT_STICKY
    }
    override fun onTaskRemoved(rootIntent: Intent?) {
        MainActivity.current?.stopAll()
        stopSelf()
    }
}
