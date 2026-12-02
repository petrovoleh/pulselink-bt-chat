package com.pulsegram.btchat.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pulsegram.btchat.bluetooth.PulsePacketCodec
import com.pulsegram.btchat.model.BtPhyMode
import com.pulsegram.btchat.model.ChatMessage
import com.pulsegram.btchat.model.DeliveryStatus
import com.pulsegram.btchat.model.NearbyPeer
import com.pulsegram.btchat.model.PowerPresetMode
import com.pulsegram.btchat.model.RadioConfig
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PulseDatabaseHelperTest {

    private lateinit var context: Context
    private lateinit var dbHelper: PulseDatabaseHelper

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase("pulsegram_chat.db")
        context.getSharedPreferences("pulsegram_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        dbHelper = PulseDatabaseHelper(context)
    }

    @After
    fun teardown() {
        dbHelper.close()
    }

    @Test
    fun initialDatabaseContainsWelcomeMessage() {
        val messages = dbHelper.loadAllMessages()
        assertEquals(1, messages.size)
        assertEquals("system_welcome_0", messages[0].id)
        assertEquals(PulsePacketCodec.BROADCAST_NODE_ID, messages[0].conversationId)
    }

    @Test
    fun upsertAndLoadMessageRoundTrip() {
        val msg = ChatMessage(
            id = "100_1",
            msgId = 1,
            conversationId = 200,
            senderNodeId = 100,
            senderName = "Oleh",
            targetNodeId = 200,
            text = "Test E2EE message",
            timestamp = 1700000000000L,
            isOutgoing = true,
            status = DeliveryStatus.QUEUED,
            receivedViaPhy = "1M + LR",
            rssiAtReceipt = -68,
            hopCount = 1,
            retryCount = 2,
            isEncrypted = true
        )
        dbHelper.upsertMessage(msg)

        val loaded = dbHelper.loadAllMessages().firstOrNull { it.id == "100_1" }
        assertEquals(msg.text, loaded?.text)
        assertEquals(DeliveryStatus.QUEUED, loaded?.status)
        assertEquals(-68, loaded?.rssiAtReceipt)
        assertEquals(1, loaded?.hopCount)
        assertEquals(2, loaded?.retryCount)
        assertTrue(loaded?.isEncrypted == true)
    }

    @Test
    fun updateMessageStatusAndRetryCount() {
        val msg = ChatMessage(
            id = "100_2",
            msgId = 2,
            conversationId = 200,
            senderNodeId = 100,
            senderName = "Oleh",
            targetNodeId = 200,
            text = "Retry test",
            timestamp = 1700000000001L,
            isOutgoing = true,
            status = DeliveryStatus.QUEUED,
            receivedViaPhy = "1M"
        )
        dbHelper.upsertMessage(msg)
        dbHelper.updateMessageStatus("100_2", DeliveryStatus.DELIVERED_ACK, retryCount = 3)

        val loaded = dbHelper.loadAllMessages().first { it.id == "100_2" }
        assertEquals(DeliveryStatus.DELIVERED_ACK, loaded.status)
        assertEquals(3, loaded.retryCount)
    }

    @Test
    fun deleteMessageAndClearConversation() {
        val m1 = ChatMessage("1_1", 1, 50, 1, "A", 50, "one", 10L, true, DeliveryStatus.SENT_TO_AIR, "1M")
        val m2 = ChatMessage("1_2", 2, 50, 1, "A", 50, "two", 20L, true, DeliveryStatus.SENT_TO_AIR, "1M")
        val m3 = ChatMessage("1_3", 3, 60, 1, "A", 60, "other", 30L, true, DeliveryStatus.SENT_TO_AIR, "1M")
        dbHelper.upsertMessage(m1)
        dbHelper.upsertMessage(m2)
        dbHelper.upsertMessage(m3)

        dbHelper.deleteMessage("1_1")
        assertNull(dbHelper.loadAllMessages().firstOrNull { it.id == "1_1" })

        dbHelper.deleteConversationMessages(50)
        val remainingIds = dbHelper.loadAllMessages().map { it.id }
        assertTrue("1_2" !in remainingIds)
        assertTrue("1_3" in remainingIds)
    }

    @Test
    fun wipeAllDataResetsAndReSeedsWelcome() {
        dbHelper.upsertMessage(
            ChatMessage("1_1", 1, 50, 1, "A", 50, "secret", 10L, true, DeliveryStatus.SENT_TO_AIR, "1M")
        )
        dbHelper.upsertPeer(
            NearbyPeer(50, "Peer50", "00:11:22:33:44:55", true, -60, -58, true, false, true, 100L)
        )

        dbHelper.wipeAllData()
        val msgs = dbHelper.loadAllMessages()
        assertEquals(1, msgs.size)
        assertEquals("system_welcome_0", msgs[0].id)
        assertTrue(dbHelper.loadPeers().isEmpty())
    }

    @Test
    fun upsertAndLoadPeersOrderedByLastSeen() {
        val p1 = NearbyPeer(10, "Older", "AA:BB", true, -70, -65, true, false, false, 1000L)
        val p2 = NearbyPeer(20, "Newer", "CC:DD", true, -55, -50, true, true, true, 2000L)
        dbHelper.upsertPeer(p1)
        dbHelper.upsertPeer(p2)

        val loaded = dbHelper.loadPeers()
        assertEquals(2, loaded.size)
        assertEquals(20, loaded[0].nodeId)
        assertEquals(10, loaded[1].nodeId)
    }

    @Test
    fun saveAndLoadRadioConfig() {
        val cfg = RadioConfig(
            nickname = "Alpha",
            localNodeId = 4321,
            phyMode = BtPhyMode.EXTENDED_CODED,
            powerPreset = PowerPresetMode.TURBO,
            notificationsEnabled = false,
            showDebugInfo = true,
            autoRetryUnacked = false,
            maxRetries = 9,
            enableMeshRelay = false,
            showAllBleDevicesInRadar = true
        )
        dbHelper.saveRadioConfig(cfg)
        assertEquals(cfg, dbHelper.loadRadioConfig())
    }

    @Test
    fun onUpgradeFromV1AddsIsEncryptedColumn() {
        val db = dbHelper.writableDatabase
        dbHelper.onUpgrade(db, 1, 2)
        val cursor = db.rawQuery("PRAGMA table_info(messages)", null)
        val columns = mutableListOf<String>()
        cursor.use {
            val nameIdx = it.getColumnIndexOrThrow("name")
            while (it.moveToNext()) {
                columns.add(it.getString(nameIdx))
            }
        }
        assertTrue("is_encrypted" in columns)
    }
}
