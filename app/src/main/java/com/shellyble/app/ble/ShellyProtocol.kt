package com.shellyble.app.ble

import org.json.JSONObject
import java.util.UUID

object ShellyBleUuids {
    val SERVICE_UUID: UUID = UUID.fromString("5f6d4f53-5f52-5043-5f53-56435f49445f")
    val RPC_DATA_UUID: UUID = UUID.fromString("5f6d4f53-5f52-5043-5f64-6174615f5f5f")
    val TX_CONTROL_UUID: UUID = UUID.fromString("5f6d4f53-5f52-5043-5f74-785f63746c5f")
    val RX_CONTROL_UUID: UUID = UUID.fromString("5f6d4f53-5f52-5043-5f72-785f63746c5f")
    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
}

sealed class ShellyRpcCommand(
    val id: Int,
    val label: String,
    val payloadJson: String,
) {
    val payloadBytes: ByteArray = payloadJson.toByteArray(Charsets.UTF_8)

    data object SwitchToggle : ShellyRpcCommand(
        id = 1,
        label = "Switch.Toggle",
        payloadJson = """{"id":1,"method":"Switch.Toggle","params":{"id":0}}""",
    )

    data object SwitchGetStatus : ShellyRpcCommand(
        id = 2,
        label = "Switch.GetStatus",
        payloadJson = """{"id":2,"method":"Switch.GetStatus","params":{"id":0}}""",
    )

    data object WifiSetApOn : ShellyRpcCommand(
        id = 3,
        label = "WiFi.SetConfig (AP ON)",
        payloadJson = """{"id":3,"method":"WiFi.SetConfig","params":{"config":{"ap":{"enable":true}}}}""",
    )

    data object WifiSetApOff : ShellyRpcCommand(
        id = 4,
        label = "WiFi.SetConfig (AP OFF)",
        payloadJson = """{"id":4,"method":"WiFi.SetConfig","params":{"config":{"ap":{"enable":false}}}}""",
    )

    data object WifiSetStaOn : ShellyRpcCommand(
        id = 5,
        label = "WiFi.SetConfig (STA ON)",
        payloadJson = """{"id":5,"method":"WiFi.SetConfig","params":{"config":{"sta":{"enable":true}}}}""",
    )

    data object WifiSetStaOff : ShellyRpcCommand(
        id = 6,
        label = "WiFi.SetConfig (STA OFF)",
        payloadJson = """{"id":6,"method":"WiFi.SetConfig","params":{"config":{"sta":{"enable":false}}}}""",
    )

    data object WifiGetStatus : ShellyRpcCommand(
        id = 7,
        label = "WiFi.GetStatus",
        payloadJson = """{"id":7,"method":"WiFi.GetStatus"}""",
    )

    data object WifiGetConfig : ShellyRpcCommand(
        id = 8,
        label = "WiFi.GetConfig",
        payloadJson = """{"id":8,"method":"WiFi.GetConfig"}""",
    )
}

data class ShellyRpcParsedResponse(
    val id: Int,
    val rawJson: String,
    val relayOn: Boolean? = null,
    val temperatureC: Double? = null,
    val staIp: String? = null,
    val staIpChecked: Boolean = false,
    val apEnabled: Boolean? = null,
    val staEnabled: Boolean? = null,
)

object ShellyProtocolCodec {
    fun encodeLengthBigEndian(length: Int): ByteArray =
        byteArrayOf(
            ((length ushr 24) and 0xFF).toByte(),
            ((length ushr 16) and 0xFF).toByte(),
            ((length ushr 8) and 0xFF).toByte(),
            (length and 0xFF).toByte(),
        )

    fun decodeLengthBigEndian(bytes: ByteArray): Int {
        if (bytes.size < 4) return 0
        return ((bytes[0].toInt() and 0xFF) shl 24) or
            ((bytes[1].toInt() and 0xFF) shl 16) or
            ((bytes[2].toInt() and 0xFF) shl 8) or
            (bytes[3].toInt() and 0xFF)
    }

    fun formatLengthBytes(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }

    fun parseRpcResponse(jsonText: String): ShellyRpcParsedResponse? {
        val trimmed = jsonText.trim()
        if (!trimmed.startsWith("{")) return null
        return runCatching {
            val root = JSONObject(trimmed)
            val id = root.optInt("id", -1)
            val result = root.optJSONObject("result")

            var relayOn: Boolean? = null
            var tempC: Double? = null
            var staIp: String? = null
            var staIpChecked = false
            var apEnabled: Boolean? = null
            var staEnabled: Boolean? = null

            if (result != null) {
                if (id == 2 || result.has("output")) {
                    if (result.has("output") && !result.isNull("output")) {
                        relayOn = result.optBoolean("output")
                    }
                    val tempObj = result.optJSONObject("temperature")
                    if (tempObj != null && tempObj.has("tC") && !tempObj.isNull("tC")) {
                        tempC = tempObj.optDouble("tC")
                    }
                }

                if (id == 7 || result.has("sta_ip")) {
                    staIpChecked = true
                    val rawIp = if (result.isNull("sta_ip")) "" else result.optString("sta_ip", "")
                    staIp = rawIp.takeIf { it.isNotBlank() && it != "null" && it != "0.0.0.0" }
                }

                if (id == 8 || result.has("ap") || result.has("sta")) {
                    val apObj = result.optJSONObject("ap")
                    if (apObj != null && apObj.has("enable") && !apObj.isNull("enable")) {
                        apEnabled = apObj.optBoolean("enable")
                    }
                    val staObj = result.optJSONObject("sta")
                    if (staObj != null && staObj.has("enable") && !staObj.isNull("enable")) {
                        staEnabled = staObj.optBoolean("enable")
                    }
                }
            }

            ShellyRpcParsedResponse(
                id = id,
                rawJson = trimmed,
                relayOn = relayOn,
                temperatureC = tempC,
                staIp = staIp,
                staIpChecked = staIpChecked,
                apEnabled = apEnabled,
                staEnabled = staEnabled,
            )
        }.getOrNull()
    }
}
