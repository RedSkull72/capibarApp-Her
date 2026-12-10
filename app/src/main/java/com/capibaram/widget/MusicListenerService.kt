package com.capibaram.widget

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.google.firebase.database.FirebaseDatabase

class MusicListenerService : NotificationListenerService() {

    private var lastSentTrack = ""

    private fun isMusicPackage(pkg: String): Boolean {
        return pkg.contains("spotify") ||
            pkg.contains("youtube.music") ||
            pkg.contains("apple.android.music") ||
            pkg.contains("soundcloud") ||
            pkg.contains("deezer")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val extras = sbn.notification.extras ?: return
        val hasMedia = extras.containsKey(Notification.EXTRA_MEDIA_SESSION)
        if (!hasMedia && !isMusicPackage(sbn.packageName)) return

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val artist = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank()) return

        val track = if (artist.isNotBlank()) "$title - $artist" else title
        pushMusic(track)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (isMusicPackage(sbn.packageName)) {
            pushMusic("")
        }
    }

    private fun pushMusic(track: String) {
        if (track == lastSentTrack) return
        val pin = AppConfig.getSavedPin(this)
        if (pin.isBlank()) return
        lastSentTrack = track
        AppConfig.ensureFirebase(this)
        FirebaseDatabase.getInstance().getReference(AppConfig.MY_STATUS_NODE)
            .updateChildren(mapOf("music" to track, "pin" to pin, "updatedAt" to System.currentTimeMillis()))
    }
}