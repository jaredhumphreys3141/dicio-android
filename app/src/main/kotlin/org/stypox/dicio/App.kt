package org.stypox.dicio

import android.Manifest
import android.app.Application
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import dagger.hilt.android.HiltAndroidApp
import org.stypox.dicio.io.input.stt_popup.SttPopupActivity
import org.stypox.dicio.util.checkPermissions

// IMPORTANT NOTE: beware of this nasty bug related to allowBackup=true
// https://medium.com/p/924c91bafcac
@HiltAndroidApp
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            checkPermissions(this, Manifest.permission.POST_NOTIFICATIONS)
        ) {
            initNotificationChannels()
        }
        initShortcuts()
    }

    /**
     * Registered at runtime instead of in res/xml/shortcuts.xml, because a static shortcut must
     * hardcode the target package, which breaks in builds with an applicationIdSuffix (e.g. the
     * debug builds named after the git branch).
     */
    private fun initShortcuts() {
        try {
            val sttPopup = ShortcutInfoCompat.Builder(this, "stt_popup")
                .setShortLabel(getString(R.string.stt_popup))
                .setLongLabel(getString(R.string.stt_popup))
                .setIcon(IconCompat.createWithResource(this, R.mipmap.ic_stt_popup))
                .setIntent(
                    Intent(this, SttPopupActivity::class.java).setAction(Intent.ACTION_VIEW)
                )
                .build()
            ShortcutManagerCompat.setDynamicShortcuts(this, listOf(sttPopup))
        } catch (e: Exception) {
            Log.w("App", "Could not register shortcuts", e)
        }
    }

    private fun initNotificationChannels() {
        NotificationManagerCompat.from(this).createNotificationChannelsCompat(
            listOf(
                NotificationChannelCompat.Builder(
                    getString(R.string.error_report_channel_id),
                    NotificationManagerCompat.IMPORTANCE_LOW
                )
                    .setName(getString(R.string.error_report_channel_name))
                    .setDescription(getString(R.string.error_report_channel_description))
                    .build()
            )
        )
    }
}
