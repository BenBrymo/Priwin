package com.predictengines.app.push

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging

/**
 * Priwin Picks: joins the "slips" push topic. These Firebase settings are the public app settings that ship in every APK
 * (they are not secret); sending a push needs a private key that only lives in the data repository's GitHub secrets.
 */
object Push {
    fun start(ctx: Context) {
        try {
            val app = ctx.applicationContext
            if (FirebaseApp.getApps(app).isEmpty()) {
                FirebaseApp.initializeApp(
                    app,
                    FirebaseOptions.Builder()
                        .setApplicationId("1:679147001371:android:e7849df1cc816a93898abe")
                        .setApiKey("AIzaSyArkNZ_ZJvnWkhwkpYXmQEnxDGhaJhsrvc")
                        .setProjectId("priwin-picks")
                        .setGcmSenderId("679147001371")
                        .build()
                )
            }
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { com.predictengines.app.reminders.PushLog.token(app, it) }
                .addOnFailureListener { com.predictengines.app.reminders.PushLog.tokenError(app, it.message ?: it.javaClass.simpleName) }
            FirebaseMessaging.getInstance().subscribeToTopic("slips")
                .addOnSuccessListener { com.predictengines.app.reminders.PushLog.signup(app, "signed up for push") }
                .addOnFailureListener { com.predictengines.app.reminders.PushLog.signup(app, "could not sign up: ${it.message}") }
        } catch (e: Throwable) {
            com.predictengines.app.reminders.PushLog.signup(ctx.applicationContext, "push set-up failed: ${e.javaClass.simpleName} ${e.message}")
            // push is a bonus: the app still checks for new slips when it opens and every couple of hours
        }
    }
}
