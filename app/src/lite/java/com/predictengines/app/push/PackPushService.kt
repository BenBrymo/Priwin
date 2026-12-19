package com.predictengines.app.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.predictengines.app.reminders.PackWatch

/** A push saying a new pack was published. The words depend on the reader (premium or not), so the phone decides them. */
class PackPushService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val week = message.data["week"] ?: return
        val part = message.data["part"]?.toIntOrNull() ?: return
        try { PackWatch.onPush(applicationContext, week, part) } catch (e: Throwable) { }
    }
}
