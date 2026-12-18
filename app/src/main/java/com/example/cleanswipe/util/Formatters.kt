package com.example.cleanswipe.util

import com.example.cleanswipe.data.model.MediaItem
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.log10
import kotlin.math.pow

object Formatters {

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt()
        val index = digitGroups.coerceIn(0, units.size - 1)
        val value = bytes / 1024.0.pow(index.toDouble())
        val symbols = DecimalFormatSymbols(Locale.US)
        val df = DecimalFormat("#,##0.#", symbols)
        return "${df.format(value)} ${units[index]}"
    }

    fun formatDuration(durationMs: Long?): String {
        if (durationMs == null || durationMs <= 0) return ""
        val minutes = TimeUnit.MILLISECONDS.toMinutes(durationMs)
        val seconds = TimeUnit.MILLISECONDS.toSeconds(durationMs) % 60
        return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }

    private val fullDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.forLanguageTag("id-ID"))

    private val monthYearFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("id-ID"))

    fun formatDateHeader(dateModifiedSeconds: Long): String {
        val zoneId = ZoneId.systemDefault()
        val itemDate = Instant.ofEpochSecond(dateModifiedSeconds).atZone(zoneId).toLocalDate()
        val today = LocalDate.now(zoneId)
        val yesterday = today.minusDays(1)

        val formattedDate = itemDate.format(fullDateFormatter)
        return when (itemDate) {
            today -> "Hari ini | $formattedDate"
            yesterday -> "Kemarin | $formattedDate"
            else -> formattedDate
        }
    }

    /**
     * Pengelompokan Harian (4 Kolom)
     * Format Label:
     * - "Hari ini | 04 September 2026"
     * - "Kemarin | 03 September 2026"
     * - "dd MMMM yyyy" untuk hari-hari sebelumnya
     */
    fun groupMediaDaily(items: List<MediaItem>): Map<String, List<MediaItem>> {
        val groups = LinkedHashMap<String, MutableList<MediaItem>>()
        if (items.isEmpty()) return groups

        val zoneId = ZoneId.systemDefault()
        val today = LocalDate.now(zoneId)
        val yesterday = today.minusDays(1)
        val dayCache = HashMap<LocalDate, String>()

        for (item in items) {
            val itemDate = Instant.ofEpochSecond(item.dateModified).atZone(zoneId).toLocalDate()

            val header = when (itemDate) {
                today -> {
                    dayCache.getOrPut(today) { "Hari ini | ${today.format(fullDateFormatter)}" }
                }
                yesterday -> {
                    dayCache.getOrPut(yesterday) { "Kemarin | ${yesterday.format(fullDateFormatter)}" }
                }
                else -> {
                    dayCache.getOrPut(itemDate) { itemDate.format(fullDateFormatter) }
                }
            }
            val list = groups.getOrPut(header) { mutableListOf() }
            list.add(item)
        }
        return groups
    }

    /**
     * Pengelompokan Bulanan (6 Kolom)
     * Format Label: "September 2026", "Agustus 2026", dsb.
     */
    fun groupMediaMonthly(items: List<MediaItem>): Map<String, List<MediaItem>> {
        val groups = LinkedHashMap<String, MutableList<MediaItem>>()
        if (items.isEmpty()) return groups

        val zoneId = ZoneId.systemDefault()
        val monthCache = HashMap<Long, String>()

        for (item in items) {
            val itemDate = Instant.ofEpochSecond(item.dateModified).atZone(zoneId).toLocalDate()
            val monthKey = itemDate.year * 100L + itemDate.monthValue

            val header = monthCache.getOrPut(monthKey) {
                itemDate.format(monthYearFormatter)
            }
            val list = groups.getOrPut(header) { mutableListOf() }
            list.add(item)
        }
        return groups
    }

    fun groupMediaByDate(items: List<MediaItem>): Map<String, List<MediaItem>> = groupMediaDaily(items)
}
