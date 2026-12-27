package com.kutchmuslim.enterprise.features.religious

import android.os.SystemClock
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.features.shared.PublicRecord

/** Short-lived, account-scoped live results for fast repeat visits; never written to disk. */
internal object InstitutionDirectoryMemory {
    private data class Entry<T>(val value: T, val time: Long)
    private val pages = mutableMapOf<String, Entry<List<PublicRecord>>>()
    private var counts: Entry<List<Long>>? = null
    private var account = ""
    private const val TTL = 60_000L
    private val auth get() = FirebaseAuth.getInstance()
    init {
        auth.addAuthStateListener { current -> synchronized(this) { select(current.currentUser?.uid.orEmpty()) } }
    }
    private fun select(uid: String) {
        if (account != uid) { pages.clear(); counts = null; account = uid }
    }
    private fun current(uid: String): Boolean {
        val active = auth.currentUser?.uid.orEmpty()
        select(active)
        return uid.isNotBlank() && active == uid
    }
    private fun fresh(time: Long) = SystemClock.elapsedRealtime() - time in 0..TTL
    @Synchronized fun rows(uid: String, category: String): List<PublicRecord>? {
        if (!current(uid)) return null
        val entry = pages[category] ?: return null
        if (!fresh(entry.time)) { pages.remove(category); return null }
        return entry.value
    }
    @Synchronized fun putRows(uid: String, category: String, rows: List<PublicRecord>) {
        if (!current(uid)) return
        pages.remove(category)
        if (rows.size <= 3000) pages[category] = Entry(rows, SystemClock.elapsedRealtime())
    }
    @Synchronized fun totals(uid: String): List<Long>? {
        if (!current(uid)) return null
        val entry = counts ?: return null
        if (!fresh(entry.time)) { counts = null; return null }
        return entry.value
    }
    @Synchronized fun putTotals(uid: String, values: List<Long>) {
        if (current(uid)) counts = Entry(values, SystemClock.elapsedRealtime())
    }
    @Synchronized fun invalidate(uid: String) {
        if (current(uid)) { pages.clear(); counts = null }
    }
}
