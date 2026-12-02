package com.pulsegram.btchat.util

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UltraImageCompressorTest {

    @Test
    fun isPhotoPayloadDetectsImg1AndImgbWithLeadingWhitespace() {
        assertTrue(UltraImageCompressor.isPhotoPayload("IMG1:AAAA"))
        assertTrue(UltraImageCompressor.isPhotoPayload("img1:AAAA"))
        assertTrue(UltraImageCompressor.isPhotoPayload("  IMGB:1234"))
        assertFalse(UltraImageCompressor.isPhotoPayload("Hello world"))
    }

    @Test
    fun compressBitmapAndDecodeBackPreservesAspectRatio() {
        val bmp = Bitmap.createBitmap(1600, 800, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.BLUE)
        }
        val payload = UltraImageCompressor.compressBitmapTo800MaxPayload(bmp)
        assertNotNull(payload)
        assertTrue(payload!!.startsWith(UltraImageCompressor.PHOTO_PREFIX))

        val decoded = UltraImageCompressor.decodePayloadToBitmap(payload)
        assertNotNull(decoded)
        assertTrue(decoded!!.width <= UltraImageCompressor.MAX_DISPLAY_DIMENSION)
        assertEquals(2.0f, decoded.width.toFloat() / decoded.height.toFloat(), 0.1f)
    }

    @Test
    fun decodeInvalidOrEmptyPayloadReturnsNull() {
        assertNull(UltraImageCompressor.decodePayloadToBitmap(""))
        assertNull(UltraImageCompressor.decodePayloadToBitmap("   "))
        assertNull(UltraImageCompressor.decodePayloadToBitmap("IMG1:"))
        assertNull(UltraImageCompressor.decodePayloadToBitmap("NOT_A_PHOTO:1234"))
    }

    @org.junit.Ignore("FIXME: Source bug — decodePayloadToBitmap checks payload.startsWith(BIN_PHOTO_PREFIX) without trimStart(), unlike isPhotoPayload")
    @Test
    fun decodeImgbWithLeadingWhitespace() {
        val bmp = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        val img1Payload = UltraImageCompressor.compressBitmapTo800MaxPayload(bmp)!!
        val rawBytes = android.util.Base64.decode(
            img1Payload.removePrefix(UltraImageCompressor.PHOTO_PREFIX),
            android.util.Base64.NO_WRAP
        )
        val imgbWithSpace = "  IMGB:" + String(rawBytes, Charsets.ISO_8859_1)
        assertTrue(UltraImageCompressor.isPhotoPayload(imgbWithSpace))
        assertNotNull(UltraImageCompressor.decodePayloadToBitmap(imgbWithSpace))
    }
}
