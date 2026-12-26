package com.predictengines.app.data.bankroll

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * The ledger's own file. Unlike the bet list, a file that cannot be read is reported and left as it is, never taken
 * for an empty ledger. Priwin Picks only: nothing in Priwin calls this.
 */
class BankrollStore(private val file: File) {

    sealed class Load {
        data class Ok(val ledger: Ledger) : Load()
        object Unreadable : Load()
    }

    /** No file yet is an empty ledger. */
    fun load(): Load = synchronized(LOCK) {
        if (!file.exists()) return@synchronized Load.Ok(Ledger())
        try {
            val ledger = LedgerCodec.decode(file.readText())
            if (LedgerCheck.problems(ledger).isEmpty()) Load.Ok(ledger) else Load.Unreadable
        } catch (e: Exception) {
            Load.Unreadable
        }
    }

    /** Reads, applies [change] and saves as one step, so two callers cannot overwrite each other. */
    fun update(change: (Ledger) -> LedgerResult): LedgerResult = synchronized(LOCK) {
        val before = when (val l = load()) {
            is Load.Ok -> l.ledger
            Load.Unreadable -> return@synchronized LedgerResult.Refused(Ledger(), Refusal.UNREADABLE)
        }
        val result = change(before)
        if (result !is LedgerResult.Changed) result
        else if (write(result.ledger)) result
        else LedgerResult.Refused(before, Refusal.SAVE_FAILED)
    }

    /** Written beside the old file and then swapped in, so a stopped app leaves one whole ledger. */
    private fun write(ledger: Ledger): Boolean {
        if (LedgerCheck.problems(ledger).isNotEmpty()) return false
        val next = File(file.path + ".tmp")
        return try {
            FileOutputStream(next).use {
                it.write(LedgerCodec.encode(ledger).toByteArray())
                it.fd.sync()
            }
            Files.move(next.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            true
        } catch (e: Exception) {
            next.delete()
            false
        }
    }

    companion object {
        private val LOCK = Any()

        /** Kept out of Android's automatic cloud backup: financial data only leaves the phone in a protected backup. */
        fun of(context: Context) = BankrollStore(File(context.applicationContext.noBackupFilesDir, "bankroll_ledger.json"))
    }
}
