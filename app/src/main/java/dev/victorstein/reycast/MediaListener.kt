package dev.victorstein.reycast

import android.service.notification.NotificationListenerService

/** Exists only so ReyCast can be granted notification access, which reading media sessions requires. */
class MediaListener : NotificationListenerService()
