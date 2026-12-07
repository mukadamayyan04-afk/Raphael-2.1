package com.example.android

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CapturedNotification(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String,
    val timestampMillis: Long,
)

class RaphaelNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _listenerConnected.value = true
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _listenerConnected.value = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn ?: return
        val pkg = notification.packageName ?: return
        if (pkg == applicationContext.packageName) return

        val extras = notification.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val isSensitiveCategory = notification.notification?.visibility == Notification.VISIBILITY_PRIVATE ||
            notification.notification?.visibility == Notification.VISIBILITY_SECRET

        val item = CapturedNotification(
            key = notification.key ?: "${pkg}_${notification.postTime}",
            packageName = pkg,
            title = title.ifBlank { pkg },
            text = if (isSensitiveCategory) "[Redacted private notification]" else text,
            timestampMillis = notification.postTime,
        )
        val updated = (listOf(item) + _capturedNotifications.value).take(26)
        _capturedNotifications.value = updated
    }

    companion object {
        private val _listenerConnected = MutableStateFlow(false)
        val listenerConnected: StateFlow<Boolean> = _listenerConnected.asStateFlow()

        private val _capturedNotifications = MutableStateFlow<List<CapturedNotification>>(emptyList())
        val capturedNotifications: StateFlow<List<CapturedNotification>> = _capturedNotifications.asStateFlow()

        fun clearCaptured() {
            _capturedNotifications.value = emptyList()
        }
    }
}
