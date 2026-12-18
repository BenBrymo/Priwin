package com.predictengines.app.data

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * One-file backup of everything the user created in the app, so a reinstall (or a new phone) loses nothing:
 * ticks and crosses (the reports), linked team names, scores added to leagues, stats edits and deletions,
 * files loaded from the phone, and custom leagues. The built-in data and the speed cache are not included
 * (they come with the app / are rebuilt).
 */
class BackupManager(context: Context) {

    private val appContext = context.applicationContext
    private val files = appContext.filesDir
    private val prefs = appContext.getSharedPreferences("predict_engines", Context.MODE_PRIVATE)

    sealed class Restored {
        data class Ok(val files: Int) : Restored()
        data class Failed(val message: String) : Restored()
    }

    /** When the backup or data pack that was last restored was made (0 if none). */
    fun packTime(): Long = prefs.getLong("backup_at", 0L)

    /** When the last automatic backup was saved (0 if never). */
    fun autoBackupAt(): Long = prefs.getLong("auto_backup_at", 0L)

    /**
     * Saves a backup to the phone's Downloads/Priwin folder. Files there stay after the app is uninstalled,
     * so a reinstall can restore them (Data tab, Restore). Keeps the newest 5. Needs Android 10 or newer.
     */
    fun autoBackup(): Boolean {
        if (android.os.Build.VERSION.SDK_INT < 29) return false
        return try {
            val resolver = appContext.contentResolver
            val coll = android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val day = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
            val name = "priwin_auto_$day.zip"
            val old = ArrayList<Pair<android.net.Uri, String>>()
            resolver.query(
                coll, arrayOf(android.provider.MediaStore.Downloads._ID, android.provider.MediaStore.Downloads.DISPLAY_NAME),
                android.provider.MediaStore.Downloads.DISPLAY_NAME + " LIKE ?", arrayOf("priwin_auto_%"),
                android.provider.MediaStore.Downloads.DATE_ADDED + " DESC"
            )?.use { c ->
                while (c.moveToNext()) old.add(android.content.ContentUris.withAppendedId(coll, c.getLong(0)) to c.getString(1))
            }
            // today's file is replaced; only the newest 4 others are kept
            old.filter { it.second == name }.forEach { runCatching { resolver.delete(it.first, null, null) } }
            old.filter { it.second != name }.drop(4).forEach { runCatching { resolver.delete(it.first, null, null) } }
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, name)
                put(android.provider.MediaStore.Downloads.MIME_TYPE, "application/zip")
                put(android.provider.MediaStore.Downloads.RELATIVE_PATH, "Download/Priwin")
                put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(coll, values) ?: return false
            val ok = resolver.openOutputStream(uri)?.use { write(it) } != null
            if (!ok) { runCatching { resolver.delete(uri, null, null) }; return false }
            resolver.update(uri, android.content.ContentValues().apply { put(android.provider.MediaStore.Downloads.IS_PENDING, 0) }, null, null)
            prefs.edit().putLong("auto_backup_at", System.currentTimeMillis()).apply()
            true
        } catch (e: Throwable) { false }
    }

    /** Writes the backup zip to [out]; returns how many files it holds. */
    fun write(out: OutputStream, forPack: Boolean = false): Int {
        var count = 0
        ZipOutputStream(out).use { zip ->
            fun put(name: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
            // files are streamed, so a big file is never held in memory whole
            fun putFile(name: String, f: File) {
                zip.putNextEntry(ZipEntry(name))
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
            put(MARKER, JSONObject().put("app", "Priwin").put("version", 1).put("at", System.currentTimeMillis()).toString().toByteArray())
            for (name in TOP_FILES) {
                val f = File(files, name)
                if (f.exists()) { putFile(name, f); count++ }
            }
            val league = File(files, LEAGUE_DIR)
            if (league.exists()) {
                league.walkTopDown().filter { it.isFile }.forEach { f ->
                    putFile(LEAGUE_DIR + "/" + f.relativeTo(league).path.replace(File.separatorChar, '/'), f)
                    count++
                }
            }
            val photos = File(files, PHOTO_DIR)
            if (photos.exists()) {
                photos.walkTopDown().filter { it.isFile }.forEach { f ->
                    putFile(PHOTO_DIR + "/" + f.name, f)
                    count++
                }
            }
            val p = JSONObject()
            for ((k, v) in prefs.all) if (v is String && !(forPack && (k.startsWith("early_") || (k.startsWith("flex_") && k != "flex_manual" && k != "flex_layout" && k != "flex_top50" && k != "flex_odds" && k != "flex_copies_pub" && k != "flex_stamp" && k != "flex_times" && k != "flex_codes" && k != "flex_pub_slips"))) && (k == KEY_CUSTOM || (k.startsWith("krypto_") || (k.startsWith("loki_") || k.startsWith("trend_") || k.startsWith("cp_") || k.startsWith("results_") || k.startsWith("post_") || k.startsWith("lite_list_") || k.startsWith("choice_") || k.startsWith("chnote_") || k.startsWith("chcustom_") || k.startsWith("sec_") || k.startsWith("early_") || k.startsWith("flex_"))) || k == KEY_HIDDEN || k == KEY_LAST || k == KEY_AUTO || k.startsWith("info_"))) p.put(k, v)
            put(PREFS_FILE, p.toString().toByteArray())
        }
        return count
    }

    /** Replaces the app's own data with the backup in [input]. Nothing is touched unless the whole file is valid. */
    fun restore(input: InputStream): Restored {
        val entries = LinkedHashMap<String, ByteArray>()
        var total = 0L
        try {
            ZipInputStream(input).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    if (e.isDirectory) continue
                    val bytes = zip.readBytes()
                    total += bytes.size
                    if (total > MAX_BYTES) return Restored.Failed("That file is too big to be a Priwin backup.")
                    entries[e.name] = bytes
                }
            }
        } catch (ex: Exception) {
            return Restored.Failed("That doesn't look like a Priwin backup file.")
        }
        if (!entries.containsKey(MARKER)) return Restored.Failed("That doesn't look like a Priwin backup file.")
        val bad = entries.keys.firstOrNull { !allowed(it) }
        if (bad != null) return Restored.Failed("The backup contains an unexpected file ($bad), so it was not restored.")

        try {
            // wipe what the backup replaces, then lay the backup down
            for (name in TOP_FILES) File(files, name).delete()
            File(files, LEAGUE_DIR).deleteRecursively()
            File(files, PHOTO_DIR).deleteRecursively()
            File(files, "league_cache").deleteRecursively()
            var count = 0
            for ((name, bytes) in entries) {
                if (name == MARKER || name == PREFS_FILE) continue
                val target = File(files, name)
                target.parentFile?.mkdirs()
                target.writeBytes(bytes)
                count++
            }
            entries[PREFS_FILE]?.let { raw ->
                val p = JSONObject(String(raw))
                val edit = prefs.edit()
                prefs.all.keys.filter { it == KEY_CUSTOM || (it.startsWith("krypto_") || (it.startsWith("loki_") || it.startsWith("trend_") || it.startsWith("cp_") || it.startsWith("results_") || it.startsWith("post_") || it.startsWith("lite_list_") || it.startsWith("choice_") || it.startsWith("chnote_") || it.startsWith("chcustom_") || it.startsWith("sec_") || it.startsWith("early_") || it.startsWith("flex_"))) || it == KEY_HIDDEN || it == KEY_LAST || it == KEY_AUTO || it.startsWith("info_") }.forEach { edit.remove(it) }
                for (k in p.keys()) if (k == KEY_CUSTOM || (k.startsWith("krypto_") || (k.startsWith("loki_") || k.startsWith("trend_") || k.startsWith("cp_") || k.startsWith("results_") || k.startsWith("post_") || k.startsWith("lite_list_") || k.startsWith("choice_") || k.startsWith("chnote_") || k.startsWith("chcustom_") || k.startsWith("sec_") || k.startsWith("early_") || k.startsWith("flex_"))) || k == KEY_HIDDEN || k == KEY_LAST || k == KEY_AUTO || k.startsWith("info_")) edit.putString(k, p.getString(k))
                edit.commit()
            }
            // when this pack was made (shown as "data updated" in Priwin Picks)
            try { prefs.edit().putLong("backup_at", JSONObject(String(entries.getValue(MARKER))).optLong("at")).commit() } catch (e: Exception) { }
            return Restored.Ok(count)
        } catch (ex: Exception) {
            return Restored.Failed("Couldn't restore the backup: ${ex.message}")
        }
    }

    /** Only files this app itself writes may be restored, and never outside its own folder. */
    private fun allowed(name: String): Boolean {
        if (name.contains("..") || name.startsWith("/") || name.contains('\\')) return false
        return name == MARKER || name == PREFS_FILE || name in TOP_FILES || (name.startsWith("$LEAGUE_DIR/") && name.length > LEAGUE_DIR.length + 1) ||
            (name.startsWith("$PHOTO_DIR/") && name.length > PHOTO_DIR.length + 1 && name.count { it == '/' } == 1)
    }

    private companion object {
        const val MARKER = "priwin_backup.json"
        const val PREFS_FILE = "settings.json"
        const val LEAGUE_DIR = "league_data"
        val TOP_FILES = listOf("prediction_marks.json", "name_links.json", "result_extras.json", "settled_fixtures.json", "list_picks.json", "key_players.json")
        const val PHOTO_DIR = "player_photos"
        const val KEY_CUSTOM = "custom_leagues"
        const val KEY_HIDDEN = "hidden_leagues"
        const val KEY_LAST = "last_league"
        const val KEY_AUTO = "auto_settle_from"
        const val MAX_BYTES = 200L * 1024 * 1024
    }
}
