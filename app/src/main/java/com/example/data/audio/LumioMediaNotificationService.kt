package com.example.data.audio

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.data.delivery.LumioDeliveryCoordinator
import com.example.data.notes.LumioNotesCoordinator
import java.lang.ref.WeakReference

/**
 * Lightweight on-device NotificationListenerService that authorizes:
 * 1. Android's MediaSessionManager to read currently playing track metadata and execute
 *    MediaController transport controls for active music apps.
 * 2. On-device delivery status detection from shopping, courier, and food-delivery apps
 *    to auto-sync Lumio Track Hub and Lumio Delivery widgets.
 * 3. On-device Notes & Tasks reminder/pinned-note sync from productivity apps
 *    (Google Keep, Samsung Notes, Todoist, Tasks, TickTick, Notion, etc.).
 *
 * Strictly local on-device processing — ignores personal chat/messaging notifications
 * and never transmits notification content off the device.
 */
class LumioMediaNotificationService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeInstance = WeakReference(this)
        LumioMediaCoordinator.onNotificationListenerStateChanged(applicationContext, connected = true)
        LumioDeliveryCoordinator.onNotificationListenerStateChanged(applicationContext, connected = true)
        LumioNotesCoordinator.onNotificationListenerStateChanged(applicationContext, connected = true)
        scanActiveNotificationsInternal()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        activeInstance = null
        LumioMediaCoordinator.onNotificationListenerStateChanged(applicationContext, connected = false)
        LumioDeliveryCoordinator.onNotificationListenerStateChanged(applicationContext, connected = false)
        LumioNotesCoordinator.onNotificationListenerStateChanged(applicationContext, connected = false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn != null) {
            LumioDeliveryCoordinator.processNotification(
                context = applicationContext,
                sbn = sbn,
                notifyWidgets = true,
            )
            LumioNotesCoordinator.processNotification(
                context = applicationContext,
                sbn = sbn,
                notifyWidgets = true,
            )
        }
    }

    private fun scanActiveNotificationsInternal(): Int {
        val active = runCatching { activeNotifications }.getOrNull() ?: return 0
        val deliveries = LumioDeliveryCoordinator.processActiveNotifications(applicationContext, active)
        val notes = LumioNotesCoordinator.processActiveNotifications(applicationContext, active)
        return deliveries + notes
    }

    companion object {
        @Volatile
        private var activeInstance: WeakReference<LumioMediaNotificationService>? = null

        fun scanActiveNotificationsNow(): Int {
            val service = activeInstance?.get() ?: return 0
            return service.scanActiveNotificationsInternal()
        }
    }
}
