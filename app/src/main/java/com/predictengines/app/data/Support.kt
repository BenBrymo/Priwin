package com.predictengines.app.data

import android.content.Context
import com.predictengines.app.BuildConfig

/** "Buy me Indomie": a tip jar in Priwin Picks, for free readers only. Fill in the MoMo details below. */
object Support {
    /** Your MoMo number, e.g. "0551234567". While it is empty the screen says the details are coming soon. */
    const val MOMO_NUMBER = ""
    /** The name the MoMo account is registered in, shown so people can check it before sending. */
    const val MOMO_NAME = ""

    /** The Telegram username of the premium bot, without the @ (e.g. "PriwinPremiumBot"). While empty, premium requests go to WhatsApp as before. */
    const val PREMIUM_BOT = "PriwinPremiumBot"

    /** The Settings row asks for this page to open (set by the Home link). */
    @Volatile var openPage = false

    fun visible(c: Context): Boolean = BuildConfig.LITE && PremiumLite.status(c) !is PremiumLite.Status.Active
}
