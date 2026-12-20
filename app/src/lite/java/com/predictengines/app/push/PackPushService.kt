package com.predictengines.app.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.predictengines.app.reminders.PackWatch
import com.predictengines.app.reminders.PushLog

/** A push saying a new pack was published. The words depend on the reader (premium or not), so the phone decides them. */
class PackPushService : FirebaseMessagingService() {
    override fun onNewToken(token: String) { PushLog.token(applicationContext, token) }

    override fun onMessageReceived(message: RemoteMessage) {
        val week = message.data["week"]
        val part = message.data["part"]?.toIntOrNull()
        if (week == null || part == null) { PushLog.received(applicationContext, "a push arrived without the week and pack"); return }
        try { PackWatch.onPush(applicationContext, week, part) } catch (e: Throwable) { PushLog.received(applicationContext, "error: ${e.javaClass.simpleName} ${e.message}") }
    }
}
