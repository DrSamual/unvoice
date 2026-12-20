package com.example.unvoice.voice

import com.example.unvoice.data.models.TurnIceServerDto
import org.webrtc.PeerConnection

/**
 * Privacy-first ICE configuration.
 * Defaults strictly to IceTransportsType.RELAY so peer IP addresses are never exposed
 * directly over host or srflx candidates in production.
 */
object IceConfiguration {
    fun buildRtcConfig(
        iceServersDto: List<TurnIceServerDto>,
        relayOnly: Boolean = true
    ): PeerConnection.RTCConfiguration {
        val servers = iceServersDto.map { dto ->
            val builder = PeerConnection.IceServer.builder(dto.urls)
            if (!dto.username.isNullOrBlank()) {
                builder.setUsername(dto.username)
            }
            if (!dto.credential.isNullOrBlank()) {
                builder.setPassword(dto.credential)
            }
            builder.createIceServer()
        }

        return PeerConnection.RTCConfiguration(servers).apply {
            iceTransportsType = if (relayOnly) {
                PeerConnection.IceTransportsType.RELAY
            } else {
                PeerConnection.IceTransportsType.ALL
            }
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
            rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }
    }
}
