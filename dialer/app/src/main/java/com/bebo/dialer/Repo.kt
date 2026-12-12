package com.bebo.dialer

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Loads contacts and recents once and keeps them, so switching tabs is instant. */
object Repo {
    var contacts by mutableStateOf<List<Contact>>(emptyList())
    var recents by mutableStateOf<List<RecentCall>>(emptyList())
    private var loadedFor = -1

    suspend fun refresh(ctx: Context, key: Int) {
        if (key == loadedFor) return
        loadedFor = key
        Photos.clearSystemCache()
        val c = withContext(Dispatchers.IO) { loadContacts(ctx) }
        val r = withContext(Dispatchers.IO) { loadRecents(ctx) }
        contacts = c; recents = r
    }

    fun historyFor(number: String): List<RecentCall> {
        val n = Spam.normalize(number)
        return recents.filter { Spam.normalize(it.number) == n }
    }

    /** Opened contact page (shown over the app). */
    var open by mutableStateOf<Contact?>(null)
}
