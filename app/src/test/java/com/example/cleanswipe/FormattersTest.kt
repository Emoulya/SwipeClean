package com.example.cleanswipe

import android.net.Uri
import com.example.cleanswipe.data.model.MediaItem
import com.example.cleanswipe.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {

    @Test
    fun testFormatFileSize() {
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
        assertEquals("00:45", Formatters.formatDuration(45_000))
        assertEquals("01:30", Formatters.formatDuration(90_000))
        assertEquals("12:05", Formatters.formatDuration(725_000))
    }

    @Test
    fun testFormatDateHeader_todayAndYesterday() {
        val nowSeconds = System.currentTimeMillis() / 1000L
        val todayHeader = Formatters.formatDateHeader(nowSeconds)
        org.junit.Assert.assertTrue("Harus mengandung 'Hari ini'", todayHeader.startsWith("Hari ini |"))

        val yesterdaySeconds = nowSeconds - 86400L
        val yesterdayHeader = Formatters.formatDateHeader(yesterdaySeconds)
        org.junit.Assert.assertTrue("Harus mengandung 'Kemarin'", yesterdayHeader.startsWith("Kemarin |"))
    }

    @Test
    fun testGroupMediaDaily_groupsCorrectly() {
        val nowSeconds = System.currentTimeMillis() / 1000L
        val item1 = MediaItem(
            id = 1L,
            uri = Uri.parse("content://dummy/1"),
            displayName = "img1.jpg",
            size = 1000L,
            dateAdded = nowSeconds,
            dateModified = nowSeconds,
            mimeType = "image/jpeg"
        )
        val item2 = MediaItem(
            id = 2L,
            uri = Uri.parse("content://dummy/2"),
            displayName = "img2.jpg",
            size = 2000L,
            dateAdded = nowSeconds,
            dateModified = nowSeconds,
            mimeType = "image/jpeg"
        )

        val grouped = Formatters.groupMediaDaily(listOf(item1, item2))
        assertEquals(1, grouped.size)
        val key = grouped.keys.first()
        org.junit.Assert.assertTrue(key.startsWith("Hari ini |"))
        assertEquals(2, grouped[key]?.size)
    }

    @Test
    fun testGroupMediaMonthly_groupsCorrectly() {
        val nowSeconds = System.currentTimeMillis() / 1000L
        val item = MediaItem(
            id = 1L,
            uri = Uri.parse("content://dummy/1"),
            displayName = "img1.jpg",
            size = 1000L,
            dateAdded = nowSeconds,
            dateModified = nowSeconds,
            mimeType = "image/jpeg"
        )

        val grouped = Formatters.groupMediaMonthly(listOf(item))
        assertEquals(1, grouped.size)
        org.junit.Assert.assertNotNull(grouped.values.first())
    }
}
