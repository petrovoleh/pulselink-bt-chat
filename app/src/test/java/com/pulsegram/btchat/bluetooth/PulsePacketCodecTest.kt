package com.pulsegram.btchat.bluetooth

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PulsePacketCodecTest {

    @Test
    fun encodeAndDecodeSingleChunkChatMessage() {
        val text = "Привіт, PulseLink! 📡"
        val frames = PulsePacketCodec.encodeChatMessageFrames(
            senderNodeId = 1234,
            senderNickname = "Oleh",
            targetNodeId = PulsePacketCodec.BROADCAST_NODE_ID,
            msgId = 42,
            messageText = text,
            senderSupportsCoded = true,
            sentViaCodedSet = true,
            ttlHops = 2,
            useExtendedPayloadSize = true
        )

        assertEquals(1, frames.size)
        val decoded = PulsePacketCodec.decodeFrame(frames[0])
        assertNotNull(decoded)
        decoded!!
        assertEquals(PulsePacketCodec.PacketType.CHAT_MSG, decoded.type)
        assertTrue(decoded.senderSupportsCoded)
        assertTrue(decoded.sentViaCodedSet)
        assertEquals(2, decoded.ttlHops)
        assertEquals(1234, decoded.senderNodeId)
        assertEquals(PulsePacketCodec.BROADCAST_NODE_ID, decoded.targetNodeId)
        assertEquals(42, decoded.msgId)
        assertEquals(0, decoded.chunkIndex)
        assertEquals(1, decoded.totalChunks)
        assertEquals("Oleh", decoded.senderNickname)
        assertEquals(text, decoded.payloadText)
    }

    @Test
    fun encodeAndDecodeMultiChunkLegacy1M() {
        val longText = "Hello from Legacy 1M BLE mesh! ".repeat(4)
        val frames = PulsePacketCodec.encodeChatMessageFrames(
            senderNodeId = 555,
            senderNickname = "LongNicknameShouldBeZeroOnLegacy",
            targetNodeId = 999,
            msgId = 77,
            messageText = longText,
            senderSupportsCoded = false,
            sentViaCodedSet = false,
            ttlHops = 1,
            useExtendedPayloadSize = false
        )

        assertTrue(frames.size > 1)
        val reassembled = ByteArray(frames.sumOf { PulsePacketCodec.decodeFrame(it)!!.payloadBytes.size })
        var offset = 0
        frames.forEachIndexed { idx, frame ->
            assertTrue("Frame $idx size ${frame.size} > 23", frame.size <= PulsePacketCodec.MAX_PAYLOAD_LEGACY_1M)
            val d = PulsePacketCodec.decodeFrame(frame)!!
            assertEquals(idx, d.chunkIndex)
            assertEquals(frames.size, d.totalChunks)
            assertEquals("", d.senderNickname)
            System.arraycopy(d.payloadBytes, 0, reassembled, offset, d.payloadBytes.size)
            offset += d.payloadBytes.size
        }
        assertEquals(longText, String(reassembled, Charsets.UTF_8))
    }

    @Test
    fun encodeEmptyMessageProducesSingleEmptyChunk() {
        val frames = PulsePacketCodec.encodeChatMessageFrames(
            senderNodeId = 1,
            senderNickname = "A",
            targetNodeId = 2,
            msgId = 3,
            messageText = "",
            senderSupportsCoded = false,
            sentViaCodedSet = false,
            useExtendedPayloadSize = true
        )
        assertEquals(1, frames.size)
        val decoded = PulsePacketCodec.decodeFrame(frames[0])!!
        assertEquals("", decoded.payloadText)
        assertEquals(1, decoded.totalChunks)
    }

    @Test
    fun encodeLargePayloadUses220ByteExtendedFramesAndCompactNick() {
        val largeText = "IMG1:" + "A".repeat(500)
        val frames = PulsePacketCodec.encodeChatMessageFrames(
            senderNodeId = 10,
            senderNickname = "VeryLongNickname",
            targetNodeId = 20,
            msgId = 99,
            messageText = largeText,
            senderSupportsCoded = true,
            sentViaCodedSet = false,
            useExtendedPayloadSize = true
        )
        assertTrue(frames.size >= 3)
        frames.forEach { frame ->
            assertTrue(frame.size <= 220)
            val d = PulsePacketCodec.decodeFrame(frame)!!
            assertTrue(d.senderNickname.toByteArray(Charsets.UTF_8).size <= 6)
        }
    }

    @Test
    fun encodeLargePayloadExceeding250ChunksOnLegacyTruncatesCleanlyWithoutCrash() {
        // 3500 bytes on Legacy 1M (12 bytes per chunk -> 292 chunks, clamped to 250)
        val hugeText = "X".repeat(3500)
        val frames = PulsePacketCodec.encodeChatMessageFrames(
            senderNodeId = 1,
            senderNickname = "A",
            targetNodeId = 2,
            msgId = 1,
            messageText = hugeText,
            senderSupportsCoded = false,
            sentViaCodedSet = false,
            useExtendedPayloadSize = false
        )
        assertEquals(250, frames.size)
    }

    @Test
    fun encodeAndDecodeFullAckAndSelectiveAck() {
        val fullAck = PulsePacketCodec.encodeAckFrame(
            ackSenderNodeId = 200,
            ackSenderNickname = "Bob",
            originalSenderNodeId = 100,
            ackedMsgId = 55,
            senderSupportsCoded = true,
            sentViaCodedSet = true,
            isFullAck = true
        )
        val decodedFull = PulsePacketCodec.decodeFrame(fullAck)!!
        assertEquals(PulsePacketCodec.PacketType.ACK, decodedFull.type)
        assertEquals(1, decodedFull.payloadBytes.size)
        assertEquals(0x01.toByte(), decodedFull.payloadBytes[0])

        val selectiveAck = PulsePacketCodec.encodeAckFrame(
            ackSenderNodeId = 200,
            ackSenderNickname = "Bob",
            originalSenderNodeId = 100,
            ackedMsgId = 55,
            senderSupportsCoded = true,
            sentViaCodedSet = false,
            isFullAck = false,
            receivedChunksList = byteArrayOf(0, 2, 5)
        )
        val decodedSack = PulsePacketCodec.decodeFrame(selectiveAck)!!
        assertArrayEquals(byteArrayOf(0x02, 0, 2, 5), decodedSack.payloadBytes)
    }

    @Test
    fun encodeAndDecodeBeaconWithAndWithoutL2capPsm() {
        val beaconWithPsm = PulsePacketCodec.encodeBeaconFrame(
            senderNodeId = 777,
            senderNickname = "RadarNode",
            senderSupportsCoded = true,
            sentViaCodedSet = true,
            rollingSeq = 123,
            l2capPsm = 192
        )
        val decodedWithPsm = PulsePacketCodec.decodeFrame(beaconWithPsm)!!
        assertEquals(PulsePacketCodec.PacketType.BEACON, decodedWithPsm.type)
        assertEquals(192, PulsePacketCodec.extractL2capPsm(decodedWithPsm))

        val beaconNoPsm = PulsePacketCodec.encodeBeaconFrame(
            senderNodeId = 777,
            senderNickname = "RadarNode",
            senderSupportsCoded = false,
            sentViaCodedSet = false,
            l2capPsm = 0
        )
        val decodedNoPsm = PulsePacketCodec.decodeFrame(beaconNoPsm)!!
        assertEquals(0, PulsePacketCodec.extractL2capPsm(decodedNoPsm))
    }

    @Test
    fun encodeAndDecodeKeyExchangeWithL2capPsm() {
        val dummyKey = ByteArray(33) { (it + 2).toByte() }
        dummyKey[0] = 0x02
        val frame = PulsePacketCodec.encodeKeyExchangeFrame(
            senderNodeId = 444,
            senderNickname = "CryptoPeer",
            compressedPubKey33 = dummyKey,
            senderSupportsCoded = true,
            sentViaCodedSet = false,
            l2capPsm = 205
        )
        val decoded = PulsePacketCodec.decodeFrame(frame)!!
        assertEquals(PulsePacketCodec.PacketType.KEY_EXCHANGE, decoded.type)
        assertEquals(35, decoded.payloadBytes.size)
        assertArrayEquals(dummyKey, decoded.payloadBytes.copyOfRange(0, 33))
        assertEquals(205, PulsePacketCodec.extractL2capPsm(decoded))
    }

    @Test
    fun decrementTtlForRelayDecrementsUntilZero() {
        val frame = PulsePacketCodec.encodeChatMessageFrames(
            senderNodeId = 1,
            senderNickname = "A",
            targetNodeId = PulsePacketCodec.BROADCAST_NODE_ID,
            msgId = 9,
            messageText = "Relay test",
            senderSupportsCoded = true,
            sentViaCodedSet = false,
            ttlHops = 2,
            useExtendedPayloadSize = true
        )[0]

        val hop1 = PulsePacketCodec.decrementTtlForRelay(frame)
        assertNotNull(hop1)
        assertEquals(1, PulsePacketCodec.decodeFrame(hop1)!!.ttlHops)

        val hop0 = PulsePacketCodec.decrementTtlForRelay(hop1!!)
        assertNotNull(hop0)
        assertEquals(0, PulsePacketCodec.decodeFrame(hop0)!!.ttlHops)

        assertNull(PulsePacketCodec.decrementTtlForRelay(hop0!!))
    }

    @Test
    fun decodeInvalidFramesReturnsNull() {
        assertNull(PulsePacketCodec.decodeFrame(null))
        assertNull(PulsePacketCodec.decodeFrame(byteArrayOf(0x50, 0x01)))
        val badMagic = ByteArray(15) { 0x00 }
        assertNull(PulsePacketCodec.decodeFrame(badMagic))
    }

    @Test
    fun trimUtf8BytesDoesNotSplitMultibyteCharacters() {
        // Each Ukrainian letter is 2 UTF-8 bytes; 7 letters = 14 bytes.
        // Compact nick limit is 6 bytes -> should trim cleanly to 3 letters without U+FFFD replacement char.
        val frames = PulsePacketCodec.encodeChatMessageFrames(
            senderNodeId = 1,
            senderNickname = "Олександр",
            targetNodeId = 2,
            msgId = 1,
            messageText = "IMG1:" + "A".repeat(400),
            senderSupportsCoded = true,
            sentViaCodedSet = false,
            useExtendedPayloadSize = true
        )
        val decoded = PulsePacketCodec.decodeFrame(frames[0])!!
        assertFalse(decoded.senderNickname.contains('\uFFFD'))
        assertEquals("Оле", decoded.senderNickname)
    }
}
