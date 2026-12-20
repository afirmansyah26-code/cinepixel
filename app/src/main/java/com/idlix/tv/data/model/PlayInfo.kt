package com.idlix.tv.data.model

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

@Serializable
data class PrerollInfo(
    val countdownSec: Int = 0
)

@Serializable
data class PlaybackVerification(
    val siteKey: String = "",
    val action: String = "play"
)

@Serializable
data class PlayInfoResponse(
    val kind: String = "",
    val gateToken: String = "",
    val serverNow: Long = 0L,
    val unlockAt: Long = 0L,
    val viewerTier: String = "guest",
    val maxHeight: Int = 720,
    val preroll: PrerollInfo? = null,
    val verification: PlaybackVerification? = null
)

@Serializable
data class ClaimRequest(
    val gateToken: String,
    val verificationToken: String? = null
)

@Serializable
data class ClaimResponse(
    val kind: String = "",
    val claim: String = "",
    val claimExpiresAt: Long = 0L,
    val redeemUrl: String = "",
    val videoId: String = "",
    val title: String = "",
    val durationSec: Long = 0L,
    val viewerTier: String = "guest",
    val maxHeight: Int = 720,
    val qualityLadder: List<Int> = emptyList(),
    val remainingMs: Long = 0L
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class RedeemRequest(
    val claim: String,
    // Server rejects the redemption when "mode" is missing from the JSON body.
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val mode: String = "browser"
)

@Serializable
data class RedeemResponse(
    val code: String = "",
    val url: String = "",
    val expiresAt: Long = 0L,
    val mode: String = "browser",
    val ttlSeconds: Long = 3600L,
    val subtitles: List<SubtitleTrack> = emptyList(),
    val videoId: String = ""
)

@Serializable
data class SubtitleTrack(
    val lang: String = "id",
    val label: String = "Indonesian",
    val path: String = ""
)

/**
 * Resolved stream ready for ExoPlayer consumption
 */
@Serializable
data class ResolvedPlayback(
    val title: String = "",
    val hlsMasterUrl: String = "",
    val subtitles: List<SubtitleTrack> = emptyList(),
    val durationSec: Long = 0L,
    val videoId: String = ""
)
