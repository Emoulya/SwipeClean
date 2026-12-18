package com.example.cleanswipe

import com.example.cleanswipe.data.model.MediaItem
import com.example.cleanswipe.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class FormattersTest {

    private val jakartaZone: ZoneId = ZoneId.of("Asia/Jakarta")

    @Test
    fun testFormatFileSize() {
        assertEquals("0 B", Formatters.formatFileSize(-10))
        assertEquals("0 B", Formatters.formatFileSize(0))
        assertEquals("500 B", Formatters.formatFileSize(500))
        assertEquals("1 KB", Formatters.formatFileSize(1024))
        assertEquals("1.5 KB", Formatters.formatFileSize(1536))
        assertEquals("1 MB", Formatters.formatFileSize(1024 * 1024))
        assertEquals("20 MB", Formatters.formatFileSize(20 * 1024 * 1024))
        assertEquals("1.5 GB", Formatters.formatFileSize((1.5 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun testFormatDuration() {
        assertEquals("", Formatters.formatDuration(null))
        assertEquals("", Formatters.formatDuration(0))
        assertEquals("", Formatters.formatDuration(-5_000))
        assertEquals("00:45", Formatters.formatDuration(45_000))
        assertEquals("01:30", Formatters.formatDuration(90_000))
        assertEquals("12:05", Formatters.formatDuration(725_000))
    }

    @Test
    fun testGroupMediaDaily_handlesTodayYesterdayOlderAndCrossYear() {
        val today = LocalDate.of(2026, 1, 1)
        val todayTs = ZonedDateTime.of(2026, 1, 1, 10, 0, 0, 0, jakartaZone).toEpochSecond()
        val yesterdayTs = ZonedDateTime.of(2025, 12, 31, 22, 0, 0, 0, jakartaZone).toEpochSecond()
        val olderTs = ZonedDateTime.of(2025, 11, 15, 8, 30, 0, 0, jakartaZone).toEpochSecond()

        val items = listOf(
            testMediaItem(id = 1, dateModifiedSec = olderTs, dateTakenMs = todayTs * 1000L),
            testMediaItem(id = 2, dateModifiedSec = yesterdayTs),
            testMediaItem(id = 3, dateModifiedSec = olderTs)
        )

        val grouped = Formatters.groupMediaDaily(items, zoneId = jakartaZone, today = today)
        assertEquals(
            listOf(
                "Hari ini | 01 Januari 2026",
                "Kemarin | 31 Desember 2025",
                "15 November 2025"
            ),
            grouped.keys.toList()
        )
        assertEquals(listOf(1L), grouped.values.elementAt(0).map { it.id })
    }

    @Test
    fun testGroupMediaMonthly_andEmptyInput() {
        assertTrue(Formatters.groupMediaDaily(emptyList(), jakartaZone).isEmpty())
        assertTrue(Formatters.groupMediaMonthly(emptyList(), jakartaZone).isEmpty())

        val janTs = ZonedDateTime.of(2026, 1, 20, 12, 0, 0, 0, jakartaZone).toEpochSecond()
        val decTs = ZonedDateTime.of(2025, 12, 5, 9, 0, 0, 0, jakartaZone).toEpochSecond()
        val items = listOf(
            testMediaItem(id = 1, dateModifiedSec = janTs),
            testMediaItem(id = 2, dateModifiedSec = janTs),
            testMediaItem(id = 3, dateModifiedSec = decTs)
        )

        val grouped = Formatters.groupMediaMonthly(items, zoneId = jakartaZone)
        assertEquals(listOf("Januari 2026", "Desember 2025"), grouped.keys.toList())
        assertEquals(2, grouped["Januari 2026"]?.size)
        assertEquals(1, grouped["Desember 2025"]?.size)
    }

    @Test
    fun testFormatFullDateTime_andMediaItemHelpers() {
        val tsMs = ZonedDateTime.of(2026, 12, 19, 14, 30, 0, 0, jakartaZone).toInstant().toEpochMilli()
        assertEquals("19 Desember 2026, 14:30", Formatters.formatFullDateTime(tsMs, jakartaZone))

        val nowSec = 1_700_000_000L
        val trashedItem = testMediaItem(
            id = 9,
            name = "Screenshot_2026.png",
            size = MediaItem.LARGE_FILE_THRESHOLD_BYTES,
            bucketName = "Pictures",
            dateExpiresSec = nowSec + (23L * MediaItem.SECONDS_PER_DAY) - 3_600L
        )
        assertTrue(trashedItem.isScreenshot)
        assertTrue(trashedItem.isLargeFile)
        assertEquals(23, trashedItem.daysUntilExpiry(nowSec))
        assertEquals(7, trashedItem.estimatedTrashAgeDays(nowSec))

        val normalItem = testMediaItem(id = 10, size = 1024L, dateExpiresSec = nowSec - 10L)
        assertFalse(normalItem.isScreenshot)
        assertFalse(normalItem.isLargeFile)
        assertEquals(0, normalItem.daysUntilExpiry(nowSec))
        assertEquals(30, normalItem.estimatedTrashAgeDays(nowSec))
    }
}
