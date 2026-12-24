package com.example.unvoice.matching

import io.socket.client.IO
import io.socket.client.Socket
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

interface SignalingListener {
    fun onConnected()
    fun onDisconnected(reason: String)
    fun onQueueJoined(statusText: String)
    fun onMatched(roomId: String, partnerAlias: String, isInitiator: Boolean)
    fun onWebRtcOffer(roomId: String, sdp: String)
    fun onWebRtcAnswer(roomId: String, sdp: String)
    fun onWebRtcIceCandidate(roomId: String, sdpMid: String, sdpMLineIndex: Int, candidate: String)
    fun onPartnerDisconnected(roomId: String)
    fun onServerError(message: String)
    fun onPresenceUpdated(activeUsers: Int) {}
    fun onReactionReceived(roomId: String, emoji: String) {}
}

/**
 * Authenticated Socket.IO signaling client connecting to the Unvoice Render backend over WSS.
 */
class MatchingSocket(private val listener: SignalingListener) {

    private var socket: Socket? = null

    val isConnected: Boolean
        get() = socket?.connected() == true

    fun connect(baseHttpsUrl: String, sessionToken: String) {
        disconnect()
        val normalized = baseHttpsUrl.trim().trimEnd('/')
        if (!normalized.startsWith("https://")) {
            listener.onServerError("Backend URL must use HTTPS / WSS.")
            return
        }

        val options = IO.Options.builder()
            .setTransports(arrayOf("websocket"))
            .setForceNew(true)
            .setReconnection(true)
            .setReconnectionAttempts(4)
            .setTimeout(20000L)
            .setAuth(mapOf("token" to sessionToken))
            .build()

        val s = IO.socket(URI.create(normalized), options)
        socket = s

        s.on(Socket.EVENT_CONNECT) {
            listener.onConnected()
        }
        s.on(Socket.EVENT_DISCONNECT) { args ->
            val reason = args.firstOrNull()?.toString() ?: "disconnected"
            listener.onDisconnected(reason)
        }
        s.on(Socket.EVENT_CONNECT_ERROR) { args ->
            val err = args.firstOrNull()?.toString() ?: "Unable to connect to signaling server"
            listener.onServerError(err)
        }
        s.on("queue:joined") { args ->
            val obj = args.firstOrNull() as? JSONObject
            val msg = obj?.optString("message", "Waiting in worldwide queue…")
                ?: "Waiting in worldwide queue…"
            listener.onQueueJoined(msg)
        }
        s.on("match:found") { args ->
            val obj = args.firstOrNull() as? JSONObject ?: return@on
            val roomId = obj.optString("roomId")
            val partnerAlias = obj.optString("partnerAlias", "Guest Voice")
            val isInitiator = obj.optBoolean("isInitiator", false)
            if (roomId.isNotBlank()) {
                listener.onMatched(roomId, partnerAlias, isInitiator)
            }
        }
        s.on("webrtc:offer") { args ->
            val obj = args.firstOrNull() as? JSONObject ?: return@on
            val roomId = obj.optString("roomId")
            val sdp = obj.optString("sdp")
            if (roomId.isNotBlank() && sdp.isNotBlank()) {
                listener.onWebRtcOffer(roomId, sdp)
            }
        }
        s.on("webrtc:answer") { args ->
            val obj = args.firstOrNull() as? JSONObject ?: return@on
            val roomId = obj.optString("roomId")
            val sdp = obj.optString("sdp")
            if (roomId.isNotBlank() && sdp.isNotBlank()) {
                listener.onWebRtcAnswer(roomId, sdp)
            }
        }
        s.on("webrtc:ice") { args ->
            val obj = args.firstOrNull() as? JSONObject ?: return@on
            val roomId = obj.optString("roomId")
            val mid = obj.optString("sdpMid")
            val idx = obj.optInt("sdpMLineIndex", 0)
            val cand = obj.optString("candidate")
            if (roomId.isNotBlank() && cand.isNotBlank()) {
                listener.onWebRtcIceCandidate(roomId, mid, idx, cand)
            }
        }
        s.on("call:partner_left") { args ->
            val obj = args.firstOrNull() as? JSONObject
            val roomId = obj?.optString("roomId") ?: ""
            listener.onPartnerDisconnected(roomId)
        }
        s.on("unvoice:error") { args ->
            val obj = args.firstOrNull() as? JSONObject
            val msg = obj?.optString("message", "Server rejected request") ?: "Server error"
            listener.onServerError(msg)
        }
        s.on("presence:update") { args ->
            val obj = args.firstOrNull() as? JSONObject ?: return@on
            val count = obj.optInt("activeUsers", -1)
            if (count >= 0) {
                listener.onPresenceUpdated(count)
            }
        }
        s.on("call:reaction") { args ->
            val obj = args.firstOrNull() as? JSONObject ?: return@on
            val roomId = obj.optString("roomId")
            val emoji = obj.optString("emoji")
            if (roomId.isNotBlank() && emoji.isNotBlank()) {
                listener.onReactionReceived(roomId, emoji)
            }
        }

        s.connect()
    }

    fun joinQueue(language: String, interests: Set<String>, matchingMode: String) {
        val payload = JSONObject().apply {
            put("language", language)
            put("interests", JSONArray(interests.toList()))
            put("matchingMode", matchingMode)
        }
        socket?.emit("queue:join", payload)
    }

    fun leaveQueue() {
        socket?.emit("queue:leave")
    }

    fun sendOffer(roomId: String, sdp: String) {
        socket?.emit("webrtc:offer", JSONObject().apply {
            put("roomId", roomId)
            put("sdp", sdp)
        })
    }

    fun sendAnswer(roomId: String, sdp: String) {
        socket?.emit("webrtc:answer", JSONObject().apply {
            put("roomId", roomId)
            put("sdp", sdp)
        })
    }

    fun sendIceCandidate(roomId: String, sdpMid: String, sdpMLineIndex: Int, candidate: String) {
        socket?.emit("webrtc:ice", JSONObject().apply {
            put("roomId", roomId)
            put("sdpMid", sdpMid)
            put("sdpMLineIndex", sdpMLineIndex)
            put("candidate", candidate)
        })
    }

    fun leaveCall(roomId: String) {
        socket?.emit("call:leave", JSONObject().apply {
            put("roomId", roomId)
        })
    }

    fun sendReaction(roomId: String, emoji: String) {
        socket?.emit("call:reaction", JSONObject().apply {
            put("roomId", roomId)
            put("emoji", emoji)
        })
    }

    fun disconnect() {
        runCatching {
            socket?.off()
            socket?.disconnect()
        }
        socket = null
    }
}
