package com.predictengines.app.data

/** Ready-written help answers for the Help screen (not AI). Add a topic by adding one line to [ALL]. */
object HelpTopics {
    data class Topic(val question: String, val answer: String, val words: String = "")

    val ALL: List<Topic> = listOf(
        Topic("Picks haven't updated",
            "New picks load when you open the app and your phone is online. Open Settings > About > Check for updates and wait for the bar to finish. If it still says it couldn't reach the data server, check your internet or data bundle and try again in a few minutes.",
            "update refresh old new data server"),
        Topic("When do new picks come out?",
            "Picks are updated each week. Premium members get the early list on Monday, and everyone else gets the normal lists on Thursday. Open the app after that and check for updates.",
            "monday thursday weekly early when"),
        Topic("What does flex mean?",
            "Flex lets a slip still win even if a few games lose. A flex of 2 means the slip wins when 2 or fewer of its games lose. A bigger flex wins more often but pays less. The app suggests a flex from the list's record and the slip size, and you can set your own number on the slip.",
            "flex lose system"),
        Topic("How do I place a slip?",
            "Priwin Picks does not place bets. Open Slips, choose a slip and copy its games. Then enter them in your betting site or shop yourself. Never bet money you can't afford to lose.",
            "bet place slip betting how"),
        Topic("What are the lists (Handicap, Goals, Corners)?",
            "Each list is a weekly set of picks for one kind of bet. Handicap is team handicap picks, Goals covers over/under and both teams to score, and Corners covers corner counts. Open a list on Home to see its picks and the record it has built up.",
            "lists handicap goals corners over under gg"),
        Topic("How do I build my own slip?",
            "Open the Build tab. Pick the games you like or let the app mix a slip for you. Then save it to Bets to follow how it does.",
            "build mix make create"),
        Topic("A game I expected is missing",
            "The app only shows games from the leagues in your data, and only when a pick passes its checks. A game can also be left out when a team has too few past games, or when it was dropped as risky that week. If you think a league is missing, use Contact us and name the game.",
            "missing game league fixture not showing"),
        Topic("A score or result is wrong",
            "Results come from the data that came with your last update. Check for updates first. If it is still wrong, tell us the league, the teams and the real score through Contact us.",
            "score result wrong settle"),
        Topic("My code doesn't work",
            "Type the code exactly as you received it, with no extra spaces. A code only works with the user ID it was made for, so check that the ID you gave us is the one shown in your app. If it still fails, send us your user ID and the code through Contact us.",
            "premium code activate user id"),
        Topic("My trial ended",
            "The free trial lasts 1 month of early lists. To continue, premium is GHS 19 a month. Contact us on WhatsApp to pay with Mobile Money and get a new code. The normal Thursday lists stay free.",
            "trial expired premium pay momo price 19"),
        Topic("How do I pay for premium?",
            "Premium is paid by Mobile Money, GHS 19 for a month, with no automatic renewal. Contact us on WhatsApp with your user ID and we will send your code once payment is confirmed.",
            "premium pay momo mobile money subscription"),
        Topic("The app closes by itself",
            "Please update to the latest version and restart your phone. Close other heavy apps to free memory. If it keeps happening, leave Send crash reports automatically on in Contact us, so the developer gets the details, or tell us your phone model.",
            "crash close freeze slow memory"),
        Topic("Play Protect warning when installing",
            "Priwin Picks is installed from our website, not from the Play Store, so Android may show a warning for apps from outside the store. Tap More details, then Install anyway. Only download the app from the official website.",
            "play protect install warning unsafe blocked apk"),
        Topic("How do I update the app?",
            "Download the newest version from the website and install it over the old one. Your settings and bets stay. Use the same website each time so the update is accepted.",
            "update version install new apk"),
        Topic("Dark or light mode",
            "Open Settings > Appearance and choose Dark, Light or Follow phone. Dark is the default.",
            "theme light dark mode colour color"),
        Topic("Are the picks guaranteed to win?",
            "No. Picks are predictions from past results, and every list shows its record, wins and losses. No pick is certain. Bet only what you can afford to lose. If gambling is a problem for you, please stop and talk to someone you trust.",
            "guarantee sure win risk gambling responsible"),
        Topic("How do I send feedback or a complaint?",
            "Open Settings > Contact us, choose Request, Complaint or Feedback, type your message and send it on WhatsApp or Telegram.",
            "feedback complaint request contact developer report")
    )

    /** Topics matching what the user typed; all of them when the box is empty. */
    fun search(q: String): List<Topic> {
        val words = q.lowercase().split(' ', ',', '.', '?').filter { it.length > 1 }
        if (words.isEmpty()) return ALL
        return ALL.map { t ->
            val hay = (t.question + " " + t.words).lowercase()
            t to words.count { hay.contains(it) }
        }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
    }
}
