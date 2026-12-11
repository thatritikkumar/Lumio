package com.example.data.audio

import android.service.notification.NotificationListenerService

/**
 * Lightweight NotificationListenerService whose sole purpose is authorizing
 * Android's MediaSessionManager to read currently playing track metadata
 * (title, artist, album art, playback state) and execute MediaController
 * transport controls for active media apps on the device.
 *
 * Does not inspect, store, or transmit personal notifications.
 */
class LumioMediaNotificationService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        LumioMediaCoordinator.onNotificationListenerStateChanged(applicationContext, connected = true)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        LumioMediaCoordinator.onNotificationListenerStateChanged(applicationContext, connected = false)
    }
}
