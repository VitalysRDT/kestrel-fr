package fr.altorbe.kestrel

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.view.WindowManager
import androidx.core.app.NotificationCompat

/** Une seule image, uniquement après la sélection dans la boîte système. Rien sur disque. */
class OneShot : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var images: ImageReader? = null
    private var complete = false
    private val callback = object : MediaProjection.Callback() {
        override fun onStop() = finish(null)
    }
    override fun onBind(intent: Intent?) = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop" || intent == null) { finish(null); return START_NOT_STICKY }
        if (projection != null || complete) return START_NOT_STICKY
        try {
            val stop = PendingIntent.getService(this, 21, Intent(this, OneShot::class.java).setAction("stop"),
                PendingIntent.FLAG_IMMUTABLE)
            val note = NotificationCompat.Builder(this,"control").setSmallIcon(R.drawable.ic_mic)
                .setContentTitle("Capture unique pour Kestrel FR").setContentText("Aperçu local avant envoi")
                .setOngoing(true).addAction(0,"Annuler",stop).build()
            startForeground(21,note,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            @Suppress("DEPRECATION")
            val token = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra("grant",Intent::class.java)
                else intent.getParcelableExtra<Intent>("grant")
            val capture = requireNotNull(getSystemService(MediaProjectionManager::class.java)
                .getMediaProjection(Activity.RESULT_OK, requireNotNull(token)))
            projection = capture
            capture.registerCallback(callback,handler)
            val bounds = getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
            val factor = minOf(1f, 1200f / maxOf(bounds.width(),bounds.height()))
            val w = (bounds.width()*factor).toInt()
            val h = (bounds.height()*factor).toInt()
            val reader = ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,2)
            images = reader
            val start = SystemClock.elapsedRealtime()
            reader.setOnImageAvailableListener({ source ->
                if (complete) return@setOnImageAvailableListener
                try {
                    val image = source.acquireLatestImage() ?: return@setOnImageAvailableListener
                    val bitmap = image.use {
                        val plane = it.planes.first()
                        val padded = Bitmap.createBitmap(plane.rowStride / plane.pixelStride, h, Bitmap.Config.ARGB_8888)
                        padded.copyPixelsFromBuffer(plane.buffer)
                        Bitmap.createBitmap(padded,0,0,w,h)
                    }
                    // Ne pas proposer une image vide des fenêtres protégées.
                    val visible = (1..9).any { x -> (1..9).any { y ->
                        bitmap.getPixel(w*x/10,h*y/10) and 0xffffff != 0
                    } }
                    if (visible && !getSystemService(KeyguardManager::class.java).isDeviceLocked) finish(bitmap)
                    else if (SystemClock.elapsedRealtime()-start > 1500) finish(null)
                } catch (_:Exception) { finish(null) }
            }, handler)
            display = capture.createVirtualDisplay("Kestrel FR • Aperçu",w,h, resources.displayMetrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.surface,null,handler)
            handler.postDelayed({ finish(null) }, 8000)
        } catch (_:Exception) { finish(null) }
        return START_NOT_STICKY
    }
    private fun finish(bitmap: Bitmap?) {
        if (complete) return
        complete = true
        closeCapture()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        MainActivity.current?.captureReady(bitmap)
    }
    private fun closeCapture() {
        handler.removeCallbacksAndMessages(null)
        display?.release(); display=null
        images?.close(); images=null
        projection?.unregisterCallback(callback)
        projection?.stop(); projection=null
    }
    override fun onDestroy() { complete=true; closeCapture(); super.onDestroy() }
}
