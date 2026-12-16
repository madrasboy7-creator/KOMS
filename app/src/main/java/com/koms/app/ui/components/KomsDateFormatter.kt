package com.koms.app.ui.components

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object KomsDateFormatter {
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.getDefault())
    private val dateOnlyFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault())

    fun formatIsoTimestamp(iso: String): String = runCatching {
        val instant = Instant.parse(iso)
        dateTimeFormatter.format(instant.atZone(ZoneId.systemDefault()))
    }.getOrDefault(iso)

    fun formatIsoDate(isoDate: String): String = runCatching {
        val date = LocalDate.parse(isoDate.take(10))
        dateOnlyFormatter.format(date)
    }.getOrDefault(isoDate)

    fun formatEpochMs(epochMs: Long): String = runCatching {
        val instant = Instant.ofEpochMilli(epochMs)
        dateTimeFormatter.format(instant.atZone(ZoneId.systemDefault()))
    }.getOrDefault("recently")
}
