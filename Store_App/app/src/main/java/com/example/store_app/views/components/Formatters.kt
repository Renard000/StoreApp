package com.example.store_app.views.components

import java.text.DateFormat
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** Formateurs créés UNE fois (coûteux à construire), réutilisés partout. */
object Formatters {
    private val price: NumberFormat = NumberFormat.getCurrencyInstance(Locale.CANADA_FRENCH)

    // Dates ISO du serveur (« 2026-12-01T21:04:00.000Z »). SimpleDateFormat : compatible minSdk 24.
    private val isoParser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ROOT).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    private val dateTime: DateFormat = DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.SHORT, Locale.CANADA_FRENCH)

    // Ces formateurs ne sont pas thread-safe : accès synchronisé.
    fun price(value: Double): String = synchronized(price) { price.format(value) }

    fun dateTime(iso: String?): String {
        if (iso.isNullOrBlank()) return "—"
        return synchronized(isoParser) {
            runCatching { dateTime.format(isoParser.parse(iso)!!) }.getOrDefault(iso)
        }
    }
}
