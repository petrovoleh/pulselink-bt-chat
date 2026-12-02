package com.pulsegram.btchat.model

import android.bluetooth.BluetoothDevice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PulseModelsTest {

    @Test
    fun btPhyModeFlagsAreConsistent() {
        assertTrue(BtPhyMode.OFF.isOff)
        assertFalse(BtPhyMode.OFF.uses1M)
        assertFalse(BtPhyMode.OFF.usesCoded)

        assertTrue(BtPhyMode.STANDARD_1M.uses1M)
        assertFalse(BtPhyMode.STANDARD_1M.usesCoded)

        assertFalse(BtPhyMode.EXTENDED_CODED.uses1M)
        assertTrue(BtPhyMode.EXTENDED_CODED.usesCoded)

        assertTrue(BtPhyMode.BOTH.uses1M)
        assertTrue(BtPhyMode.BOTH.usesCoded)
    }

    @Test
    fun detectedPhyFromAndroidPhyMapsCorrectly() {
        assertEquals(
            DetectedPhy.PHY_BOTH,
            DetectedPhy.fromAndroidPhy(BluetoothDevice.PHY_LE_1M, BluetoothDevice.PHY_LE_CODED)
        )
        assertEquals(
            DetectedPhy.PHY_CODED,
            DetectedPhy.fromAndroidPhy(BluetoothDevice.PHY_LE_CODED, BluetoothDevice.PHY_LE_CODED)
        )
        assertEquals(
            DetectedPhy.PHY_1M,
            DetectedPhy.fromAndroidPhy(BluetoothDevice.PHY_LE_1M, 0)
        )
        assertEquals(
            DetectedPhy.CLASSIC_OR_UNKNOWN,
            DetectedPhy.fromAndroidPhy(0, 0)
        )
    }

    @Test
    fun nearbyPeerSignalStrengthBarsAndDistanceEstimation() {
        val strong = NearbyPeer(1, "A", "00", true, -55, -55, true, false, false, System.currentTimeMillis())
        val medium = NearbyPeer(2, "B", "01", true, -70, -70, true, false, false, System.currentTimeMillis())
        val weak = NearbyPeer(3, "C", "02", true, -85, -85, false, true, true, System.currentTimeMillis())
        val edge = NearbyPeer(4, "D", "03", true, -100, -100, false, true, true, 0L)

        assertEquals(4, strong.signalStrengthBars)
        assertEquals(3, medium.signalStrengthBars)
        assertEquals(2, weak.signalStrengthBars)
        assertEquals(1, edge.signalStrengthBars)

        assertTrue(strong.estimatedDistanceMeters > 0.0)
        assertTrue(edge.estimatedDistanceMeters > strong.estimatedDistanceMeters)
        assertTrue(strong.isCurrentlyInRange)
        assertFalse(edge.isCurrentlyInRange)
    }

    @Test
    fun chatMessageParsedLocationStickerAndSos() {
        val locMsg = ChatMessage("1", 1, 2, 1, "A", 2, "LOC:50.45010,30.52340", 0L, true, DeliveryStatus.SENT_TO_AIR, "1M")
        assertTrue(locMsg.isLocationMessage)
        assertEquals(Pair(50.45010, 30.52340), locMsg.parsedCoordinates)

        val badLoc = locMsg.copy(text = "LOC:abc,def")
        assertNull(badLoc.parsedCoordinates)
        val shortLoc = locMsg.copy(text = "LOC:50.0")
        assertNull(shortLoc.parsedCoordinates)

        val stkMsg = locMsg.copy(text = "STK:RADAR_PING")
        assertTrue(stkMsg.isStickerMessage)
        assertEquals(PulseSticker.RADAR_PING, stkMsg.parsedSticker)

        val unknownStk = locMsg.copy(text = "STK:NONEXISTENT")
        assertTrue(unknownStk.isStickerMessage)
        assertNull(unknownStk.parsedSticker)

        val sosMsg = locMsg.copy(text = "SOS:Help!")
        assertTrue(sosMsg.isSosMessage)
        assertTrue(sosMsg.previewText.contains("SOS: Help!"))
    }

    @Test
    fun pulseStickerWirePayloadRoundTrip() {
        for (sticker in PulseSticker.entries) {
            val code = sticker.wirePayload.removePrefix(ChatMessage.STICKER_PREFIX)
            val parsed = PulseSticker.fromCode(code)
            assertNotNull(parsed)
            assertEquals(sticker, parsed)
        }
    }
}
