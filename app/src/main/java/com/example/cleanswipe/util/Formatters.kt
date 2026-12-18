package com.example.cleanswipe.util

import com.example.cleanswipe.data.model.MediaItem
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.log10
import kotlin.math.pow

object Formatters {

    private val idLocale: Locale = Locale.forLanguageTag("id-ID")
    private val fullDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd MMMM yyyy", idLocale)
    private val monthYearFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMMM yyyy", idLocale)
    private val fullDateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd MMMM yyyy, HH:mm", idLocale)

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt()
        val index = digitGroups.coerceIn(0, units.size - 1)
        val value = bytes / 1024.0.pow(index.toDouble())
        val symbols = DecimalFormatSymbols(Locale.US)
        val df = DecimalFormat("#,##0.#", symbols)
        return "${df.format(value)} ${units[index]}"
    }

    fun formatDuration(durationMs: Long?): String {
        if (durationMs == null || durationMs <= 0L) return ""
        val minutes = TimeUnit.MILLISECONDS.toMinutes(durationMs)
        val seconds = TimeUnit.MILLISECONDS.toSeconds(durationMs) % 60
        return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }

    fun formatFullDateTime(
        timestampMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        return Instant.ofEpochMilli(timestampMs)
            .atZone(zoneId)
            .format(fullDateTimeFormatter)
    }

    fun groupMediaDaily(
        items: List<MediaItem>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        today: LocalDate = LocalDate.now(zoneId)
    ): Map<String, List<MediaItem>> {
        val groups = LinkedHashMap<String, MutableList<MediaItem>>()
        if (items.isEmpty()) return groups

        val yesterday = today.minusDays(1)
        val dayCache = HashMap<LocalDate, String>()

        for (item in items) {
            val itemDate = Instant.ofEpochMilli(item.sortTimestampMs)
                .atZone(zoneId)
                .toLocalDate()

            val header = dayCache.getOrPut(itemDate) {
                val formattedDate = itemDate.format(fullDateFormatter)
                when (itemDate) {
                    today -> "Hari ini | $formattedDate"
                    yesterday -> "Kemarin | $formattedDate"
                    else -> formattedDate
                }
            }
            groups.getOrPut(header) { mutableListOf() }.add(item)
        }
        return groups
    }

    fun groupMediaMonthly(
        items: List<MediaItem>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Map<String, List<MediaItem>> {
        val groups = LinkedHashMap<String, MutableList<MediaItem>>()
        if (items.isEmpty()) return groups

        val monthCache = HashMap<YearMonth, String>()

        for (item in items) {
            val itemMonth = YearMonth.from(
                Instant.ofEpochMilli(item.sortTimestampMs).atZone(zoneId)
            )
            val header = monthCache.getOrPut(itemMonth) {
                itemMonth.format(monthYearFormatter)
            }
            groups.getOrPut(header) { mutableListOf() }.add(item)
        }
        return groups
    }
}
