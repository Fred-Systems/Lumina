package com.lumina.launcher.ui.widgets

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NotificationItem(
    val pkg: String,
    val title: String,
    val text: String,
    val time: Long,
    val key: String
)

object NotificationStore {
    private val _items = MutableStateFlow<List<NotificationItem>>(emptyList())
    val items: StateFlow<List<NotificationItem>> = _items.asStateFlow()

    fun update(list: List<NotificationItem>) { _items.value = list }
    fun clear(pkg: String) { _items.value = _items.value.filterNot { it.pkg == pkg } }
    fun clearAll() { _items.value = emptyList() }
}

class LuminaNotificationListener : NotificationListenerService() {
    override fun onListenerConnected() = publish()

    override fun onNotificationPosted(sbn: StatusBarNotification?) = publish()

    override fun onNotificationRemoved(sbn: StatusBarNotification?) = publish()

    private fun publish() {
        val list = activeNotifications.orEmpty()
            .filter { !it.isOngoing }
            .map { sbn ->
                val extras = sbn.notification.extras
                NotificationItem(
                    pkg = sbn.packageName,
                    title = extras.getCharSequence("android.title")?.toString() ?: sbn.packageName,
                    text = extras.getCharSequence("android.text")?.toString() ?: "",
                    time = sbn.postTime,
                    key = sbn.key
                )
            }
            .sortedByDescending { it.time }
        NotificationStore.update(list)
    }
}
