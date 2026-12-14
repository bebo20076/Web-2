package com.bebo.dialer

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The app's own favorites: only people you add here (not the phone's starred list). */
object Favs {
    var items by mutableStateOf<List<Contact>>(emptyList())
    private var loaded = false

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        val set = ctx.getSharedPreferences("custom", Context.MODE_PRIVATE).getStringSet("favs", emptySet()) ?: emptySet()
        items = set.mapNotNull { v -> v.indexOf('|').takeIf { it > 0 }?.let { Contact(v.substring(0, it), v.substring(it + 1), true) } }
            .sortedBy { it.name.lowercase() }
    }

    fun has(number: String) = items.any { Spam.normalize(it.number) == Spam.normalize(number) }

    fun toggle(ctx: Context, c: Contact) {
        load(ctx)
        items = if (has(c.number)) items.filter { Spam.normalize(it.number) != Spam.normalize(c.number) }
                else (items + c.copy(starred = true)).sortedBy { it.name.lowercase() }
        ctx.getSharedPreferences("custom", Context.MODE_PRIVATE).edit()
            .putStringSet("favs", items.map { it.name.replace("|", " ") + "|" + it.number }.toSet()).apply()
    }
}
