package com.predictengines.app.data

import com.predictengines.app.BuildConfig

/**
 * What changed in each version, newest first. [pro] is shown in Priwin, [lite] in Priwin Picks.
 * Add the new version at the TOP of [ALL] every release.
 */
object ReleaseNotes {
    class Note(val version: String, val pro: List<String>, val lite: List<String>)

    val ALL = listOf(
        Note("26.96",
            pro = emptyList(),
            lite = listOf("Premium: the \"I have a code\" card is hidden while premium or a trial is on, so it can't be tapped by accident.")),
        Note("26.95",
            pro = emptyList(),
            lite = listOf("Premium: the early file download tries twice, waits longer, and the Premium page says exactly why a download failed.")),
        Note("26.94",
            pro = emptyList(),
            lite = listOf("Premium: the early pack is fetched fresh (no stale copy) and as soon as its notification arrives. The Premium page shows one line saying which week the early file is for and whether your code opens it.")),
        Note("26.93",
            pro = emptyList(),
            lite = listOf("Premium: once your free trial has been used or stopped, the button says Buy premium instead of Start free trial.")),
        Note("26.92",
            pro = listOf("Lists: \"Hide slip\" now scrolls to that slip's own place in the list.", "Lists: an up/down jump button, like the Data tab's."),
            lite = listOf("\"Hide slip\" now scrolls to that slip's own place in the list.")),
        Note("26.91",
            pro = listOf("Adding a secondary matches file now works out only that league again, not every league.", "Goals mix: a game that was settled no longer keeps the \"awaiting\" tag when the strongest of its three goals picks changed after it was written down."),
            lite = emptyList()),
        Note("26.9",
            pro = listOf("Every list now keeps one game per team in a week: when a team plays twice, its second game is left out automatically (games already played stay)."),
            lite = listOf("Lists now keep one game per team in a week, so a team never appears twice.")),
        Note("26.8",
            pro = listOf("Captain Planet: a list or market you drop is only offered back after games played AFTER the drop have recovered (at least 10 settled picks at 55% or better). Drops from before this update are judged as before."),
            lite = emptyList()),
        Note("26.71", pro = emptyList(), lite = listOf("Fixed the slips panel build.")),
        Note("26.7",
            pro = emptyList(),
            lite = listOf("This week's slips on Home is now a panel of picture tiles. Tap a tile for its slip; a list that isn't ready yet says its ingredients are being gathered.")),
        Note("26.6",
            pro = listOf(
                "Date check: games with no kick-off time (00:00) in the next 14 days are listed, and you can type the time there. They no longer show \"time TBC\".",
                "Date check: doubles in a fixtures file can be resolved with \"Remove this copy\".",
                "Date check: fixing many dates refreshes the lists once, so it is much faster.",
                "Renaming a league is lighter on memory and should no longer crash."
            ),
            lite = listOf("A background check that can't reach the server stays silent now, with no message.")),
        Note("26.5",
            pro = listOf("Find a team is smooth now: the lists are prepared in the background, so typing no longer freezes the screen.", "The survey just says thank you and goes away."),
            lite = listOf(
                "Find a team is smooth now, and it only searches the lists shown in Priwin Picks.",
                "Fixed: pressing Back in a game's analysis no longer jumps to the league's fixtures first.",
                "The survey just says thank you and goes away.",
                "Buy me Indomie: shorter wording."
            )),
        Note("26.4",
            pro = listOf("Premium bot: the code now comes as its own message you can tap to copy."),
            lite = listOf(
                "The premium card on Home is gone. Premium is still in Settings.",
                "The PRO tag on Home is no longer hidden by the search icon.",
                "The \"Couldn't reach the server\" line in Premium is gone."
            )),
        Note("26.3",
            pro = listOf("New: \"Copy bot seed (secret)\" in the Premium codes card, for the automatic premium bot."),
            lite = listOf("Request premium and Start free trial now open the Priwin premium bot on Telegram with your ID already filled in, and your code comes back in seconds.")),
        Note("26.2",
            pro = listOf(
                "New: rename a league. Tap the pencil next to it under Data > Leagues. Only the name you see changes, and \"Original name\" brings it back.",
                "New: Find a team, a card at the top of Home. It lists every game of a team across all the lists, with its result if it has played."
            ),
            lite = listOf(
                "New: a search icon on Home finds every game of a team across all the slips and lists.",
                "The Buy me Indomie card, row and page now have a picture of Indomie."
            )),
        Note("26.1",
            pro = listOf(
                "Date check: \"Use matches file date\" now shows a progress bar and tells you how many games were fixed, inside the Date check screen.",
                "Date check: \"Scan all leagues\" shows a progress bar with the league it is on, and a result line when it finishes.",
                "Show not-ready fixtures now takes you straight to those cards.",
                "The fixtures screens have the same jump to bottom / top button as the Data tab.",
                "The premium free trial code is now 4 weeks (a month)."
            ),
            lite = listOf(
                "Checking for updates no longer freezes the app, and the lag after it is much smaller. A check with nothing new is now quick.",
                "The free premium trial is now a month."
            )),
        Note("26.0",
            pro = emptyList(),
            lite = listOf(
                "New: Buy me Indomie. A small tip page in Settings and a soft link on Home (shown to free readers only).",
                "Cleaner slip cards: the long flex sentence and the Sportybet \"already started\" notes are gone."
            )),
        Note("25.91",
            pro = emptyList(),
            lite = listOf("New: \"Reset and test\" in the Push check box clears what the app remembers about new-slip alerts and shows a sample notification.")),
        Note("25.9",
            pro = emptyList(),
            lite = listOf("New: the Push check box in Settings shows this phone's push ID, with a Copy button, for testing.")),
        Note("25.8",
            pro = emptyList(),
            lite = listOf(
                "Fixed: a push could be ignored because a quiet background check had already seen the same pack.",
                "New: a \"Push check\" box in Settings shows whether this phone signed up for push and what happened to the last push."
            )),
        Note("25.7",
            pro = emptyList(),
            lite = listOf(
                "Slips are now numbered from 1 in the order you see them (Slip 1, Slip 2...), whatever number they had when they were made. \"Part\" is now \"Slip\".",
                "The flex now sits in the corner of each slip as a tag, \"Flex by 2\", so it is easy to spot."
            )),
        Note("25.6",
            pro = listOf(
                "New: a Hide slip button at the bottom of each slip too. Hiding from the bottom takes you back to the top of that slip.",
                "Fixed: slips of the coming week showed twice in the Handicap list and most other lists (the Flex plan slips, then the same slips again).",
                "New: Unstable, a new Kryptonite. Mark a team as Unstable on the Players tab (Team news), then set under Kryptonites whether its picks warn, sink or hide."
            ),
            lite = listOf("Fixed: a game that has kicked off now says \"Not available\", then \"awaiting\" two hours later, instead of \"Started\".")),
        Note("25.5",
            pro = emptyList(),
            lite = listOf("New: a notification with sound reaches your phone within about a minute of new slips being published, even when the app is closed.")),
        Note("25.4",
            pro = emptyList(),
            lite = listOf(
                "Fixed: when new slips arrive, the lock now opens by itself. You no longer have to press Unlock.",
                "New: a full-screen, swipe-through \"Just finished cooking! Slips are ready\" message when new slips land while the app is open.",
                "While the app is open, it now looks for new slips every minute."
            )),
        Note("25.3",
            pro = listOf(
                "New: before a data pack or early pack is published, the app checks that every played game in the lists has its result. It lists what is missing and offers \"Check all results now\", \"Publish anyway\" or Cancel.",
                "New: the early pack asks you to confirm if today is not Monday, and is blocked when this week's Thursday pack is already published."
            ),
            lite = emptyList()),
        Note("25.2",
            pro = listOf(
                "New: a \"Check result\" button under every game that is waiting for a result. It looks in the matches file (and your typed scores) and settles the game if it finds it, or tells you why not.",
                "New: \"Check all results\" in each list's Results needed card.",
                "Fixed: after you change a date, the open week cards and Select games mode stay as they were.",
                "Fixed: Priwin Picks no longer lists Priwin-only notes."
            ),
            lite = emptyList()),
        Note("25.1",
            pro = listOf(
                "New: \"What's new\" has its own screen, one card for every version.",
                "New: Date check on the Data screen. It compares every league's fixtures file with its matches file and lists games on different dates, played games with no result, and doubles. Fix one game, tick several, or fix a whole week at once."
            ),
            lite = listOf("New: \"What's new\" has its own screen, one card for every version.")),
        Note("25.04",
            pro = listOf("Fixed: a game whose date or time you corrected now stays in its lists and shows as a normal upcoming pick again, with its options, instead of disappearing."),
            lite = emptyList()),
        Note("25.03",
            pro = listOf(
                "Fixed: pressing Hide slip no longer throws the screen to the bottom. The Hide / Show slip button now sits at the top of every slip, hidden or shown.",
                "Fixed: corners, cards and half-time numbers from the matches file now show beside the tick or cross in lists, not only the ones you typed."
            ),
            lite = listOf("Corners, cards and half-time numbers now show beside the tick or cross in lists.")),
        Note("25.02",
            pro = listOf(
                "Fixed: a game whose time you corrected no longer stays in a list as \"played, waiting for result\". It shows as a normal upcoming pick again, with its options.",
                "New: a progress bar and the step it is on while \"Refresh all weeks\" works."
            ),
            lite = emptyList()),
        Note("25.0",
            pro = listOf(
                "New: each list shows \"Results needed\" with the played games that have no result yet, and a button to add them.",
                "Premium price is now GHS 19 a month."
            ),
            lite = listOf(
                "You now get a notification (with sound) when this week's slips are ready, even when the app is closed.",
                "Lively in-app message when new slips land.",
                "The locked card now says \"Slips are being cooked. Check back soon.\" and the Unlock button is easy to reach.",
                "The stake plan has a new colourful, swipe-through look. Open it from the Bets screen.",
                "Premium is now GHS 19 a month."
            )),
        Note("24.9",
            pro = listOf(
                "Fixed: changing a score or a date in one league no longer makes every league work everything out again. Only that league is redone.",
                "Fixed: Save in \"Set date and time\" no longer freezes the app. It saves in the background and tells you when it is done.",
                "Fixed: a game whose date you corrected in another league's list now leaves \"played, waiting for result\" in that list.",
                "New: calendar and clock buttons to pick the date and time.",
                "New: \"Refresh all weeks\" in every list works all weeks of all lists out again.",
                "A moved game keeps its place on its slip.",
                "New: release notes show after every update, and under Data."
            ),
            lite = listOf("New: release notes show after every update, and under Settings > About.")),
        Note("24.8",
            pro = listOf(
                "Each saved week now shows which games were removed, added or changed after the Thursday pack.",
                "New: tick several games and give them one date and time in one go."
            ),
            lite = emptyList()),
        Note("24.7",
            pro = listOf(
                "New: \"Publish Thursday pack\" button. Priwin Picks unlocks the new slips only after you press it and make a pack.",
                "Fixed: a pack with no stamp stays locked in Priwin Picks."
            ),
            lite = listOf(
                "The stake plan is no longer on the Bets screen. It asks the first time you open the app and again at the start of each new month.",
                "Thursday's slips stay locked until they are really published."
            )),
        Note("24.6",
            pro = listOf("Every tick or cross now shows the real result beside it: the score, corners, cards or half-time score."),
            lite = listOf("Every tick or cross now shows the real result beside it: the score, corners, cards or half-time score.")),
        Note("24.5",
            pro = listOf(
                "New: set the real date and time of any game, played or coming. Its picks, ticks and choices move with it.",
                "Fixed: edited times were lost when a league was reloaded.",
                "Added the Sp Lisbon and Sp Braga club names."
            ),
            lite = emptyList()),
        Note("24.3",
            pro = listOf("A time of 00:00 now means \"time not known\", so the game is not treated as played too early."),
            lite = emptyList()),
        Note("24.2",
            pro = listOf("New: Monday and Thursday lists are saved by themselves. Compare them and see which did better."),
            lite = emptyList()),
        Note("24.1",
            pro = listOf(
                "New: hide and show slips, and search for a game inside a slip.",
                "Smaller option rows in the Korners, Cards and Booking points lists.",
                "Ranking pauses while you edit options. Press \"Finished picks edit\" to re-rank."
            ),
            lite = emptyList()),
        Note("24.0",
            pro = listOf(
                "New: a switch on each slip to share it with Priwin Picks or not.",
                "New: a Sportybet code for each slip.",
                "Fixed the Thursday countdown stamp."
            ),
            lite = listOf(
                "New: Sportybet codes with a Copy button on slips.",
                "Thursday's slips show \"being updated\" until the new pack arrives."
            ))
    )

    fun current(): String = BuildConfig.VERSION_NAME.substringBefore('-')

    fun lines(n: Note): List<String> = if (BuildConfig.LITE) n.lite else n.pro

    /** Notes of every version after [seen] (all the way to the newest) that have something to say for this app. */
    fun since(seen: String?): List<Note> {
        val out = ArrayList<Note>()
        for (n in ALL) { if (n.version == seen) break; if (lines(n).isNotEmpty()) out += n; if (seen == null) break }
        return out
    }
}
