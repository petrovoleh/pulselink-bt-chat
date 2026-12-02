package com.pulsegram.btchat.ui

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.pulsegram.btchat.bluetooth.PulsePacketCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PulseViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModel: PulseViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val app = ApplicationProvider.getApplicationContext<Application>()
        viewModel = PulseViewModel(app)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun conversationsPinsGlobalMeshAtTop() = runTest {
        val list = viewModel.conversations.first { it.isNotEmpty() }
        assertTrue(list.first().isGlobalMesh)
        assertEquals(PulsePacketCodec.BROADCAST_NODE_ID, list.first().conversationId)
    }

    @Test
    fun openAndCloseConversationUpdatesSelectedId() {
        assertNull(viewModel.selectedConversationId.value)
        viewModel.openConversation(1234)
        assertEquals(1234, viewModel.selectedConversationId.value)
        viewModel.closeConversation()
        assertNull(viewModel.selectedConversationId.value)
    }

    @Test
    fun sendLocationAndSosFormatsExpectedStrings() {
        viewModel.sendLocationMessage(PulsePacketCodec.BROADCAST_NODE_ID, 50.45012, 30.52345)
        val locMsg = viewModel.messages.value.lastOrNull { it.isLocationMessage }
        assertEquals("LOC:50.45012,30.52345", locMsg?.text)

        viewModel.sendSosMessage(PulsePacketCodec.BROADCAST_NODE_ID, "Emergency", 50.45, 30.52)
        val sosMsg = viewModel.messages.value.lastOrNull { it.isSosMessage }
        assertEquals("SOS:Emergency (GPS: 50.45000, 30.52000)", sosMsg?.text)
    }
}
