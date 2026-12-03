package com.today.reminders

import org.junit.Assert.*
import org.junit.Test

class SharedPairingTest {
    @Test fun roundTrip() {
        val uid = "AbC123_x-Y"
        assertEquals(uid, SharedPairing.decode(SharedPairing.encode(uid)))
    }

    @Test fun rejectsUnrelatedOrMalformedCodes() {
        listOf("", "https://example.com", "today-viewer:v2:abc",
            "today-viewer:v1:", "today-viewer:v1:a/b",
            "today-viewer:v1:__reserved", "today-viewer:v1:a b",
            "today-viewer:v1:" + "a".repeat(129)).forEach {
            assertNull(it, SharedPairing.decode(it))
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun refusesInvalidUid() {
        SharedPairing.encode("a/b")
    }

    @Test fun qrRoundTrip() {
        val payload = SharedPairing.encode("ExampleViewer123")
        val matrix = com.google.zxing.qrcode.QRCodeWriter().encode(
            payload, com.google.zxing.BarcodeFormat.QR_CODE, 256, 256)
        val pixels = IntArray(256 * 256) { i ->
            if (matrix[i % 256, i / 256]) 0xff000000.toInt() else 0xffffffff.toInt()
        }
        val source = com.google.zxing.RGBLuminanceSource(256, 256, pixels)
        val binary = com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(source))
        assertEquals(payload, com.google.zxing.qrcode.QRCodeReader().decode(binary).text)
    }
}
