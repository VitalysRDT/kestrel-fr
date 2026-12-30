package fr.altorbe.kestrel

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService

/** The system tile is opt-in. No passive microphone or foreground service. */
class Quick : TileService() {
    override fun onClick() {
        super.onClick()
        if (isLocked) { unlockAndRun { show() } } else show()
    }
    @Suppress("DEPRECATION")
    private fun show() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        else startActivityAndCollapse(intent)
    }
}
