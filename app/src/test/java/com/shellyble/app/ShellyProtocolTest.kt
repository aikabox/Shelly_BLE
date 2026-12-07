package com.shellyble.app

import com.shellyble.app.ble.ShellyBleUuids
import com.shellyble.app.ble.ShellyProtocolCodec
import com.shellyble.app.ble.ShellyRpcCommand
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellyProtocolTest {

    @Test
    fun appMetadata_matchesShellyBleV1() {
        assertEquals("1.0.0", BuildConfig.VERSION_NAME)
        assertEquals(1, BuildConfig.VERSION_CODE)
        assertEquals("com.shellyble.app", BuildConfig.APPLICATION_ID)
    }

    @Test
    fun bleUuids_matchShellyGen2RpcSpecification() {
        assertEquals("5f6d4f53-5f52-5043-5f53-56435f49445f", ShellyBleUuids.SERVICE_UUID.toString())
        assertEquals("5f6d4f53-5f52-5043-5f64-6174615f5f5f", ShellyBleUuids.RPC_DATA_UUID.toString())
        assertEquals("5f6d4f53-5f52-5043-5f74-785f63746c5f", ShellyBleUuids.TX_CONTROL_UUID.toString())
        assertEquals("5f6d4f53-5f52-5043-5f72-785f63746c5f", ShellyBleUuids.RX_CONTROL_UUID.toString())
    }

    @Test
    fun lengthEncodingAndDecoding_roundTripsBigEndian() {
        val testValues = listOf(0, 1, 51, 255, 256, 65535, 0x01020304)
        for (value in testValues) {
            val encoded = ShellyProtocolCodec.encodeLengthBigEndian(value)
            assertEquals(4, encoded.size)
            assertEquals(value, ShellyProtocolCodec.decodeLengthBigEndian(encoded))
        }
        assertEquals(0, ShellyProtocolCodec.decodeLengthBigEndian(byteArrayOf(1, 2, 3)))
        assertEquals(
            "00 00 00 33",
            ShellyProtocolCodec.formatLengthBytes(ShellyProtocolCodec.encodeLengthBigEndian(51)),
        )
    }

    @Test
    fun rpcCommands_haveExpectedIdsAndJsonPayloads() {
        assertEquals(1, ShellyRpcCommand.SwitchToggle.id)
        assertTrue(ShellyRpcCommand.SwitchToggle.payloadJson.contains("\"method\":\"Switch.Toggle\""))
        assertEquals(51, ShellyRpcCommand.SwitchToggle.payloadBytes.size)

        assertEquals(2, ShellyRpcCommand.SwitchGetStatus.id)
        assertEquals(3, ShellyRpcCommand.WifiSetApOn.id)
        assertEquals(4, ShellyRpcCommand.WifiSetApOff.id)
        assertEquals(5, ShellyRpcCommand.WifiSetStaOn.id)
        assertEquals(6, ShellyRpcCommand.WifiSetStaOff.id)
        assertEquals(7, ShellyRpcCommand.WifiGetStatus.id)
        assertEquals(8, ShellyRpcCommand.WifiGetConfig.id)

        assertArrayEquals(
            ShellyRpcCommand.WifiGetConfig.payloadJson.toByteArray(Charsets.UTF_8),
            ShellyRpcCommand.WifiGetConfig.payloadBytes,
        )
    }

    @Test
    fun parseRpcResponse_returnsNullForNonJsonInput() {
        assertNull(ShellyProtocolCodec.parseRpcResponse("not json"))
        assertNull(ShellyProtocolCodec.parseRpcResponse("   "))
    }
}
