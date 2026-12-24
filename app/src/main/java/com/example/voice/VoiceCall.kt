package com.example.voice

import android.content.Context
import android.util.Log
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig

/** Live audio call for one room. Nothing is recorded. */
class VoiceCall(
    private val context: Context,
    private val appId: String,
    private val onStatus: (String) -> Unit
) {
    private var engine: RtcEngine? = null

    private val events = object : IRtcEngineEventHandler() {
        override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) =
            onStatus("Waiting for your partner...")

        override fun onUserJoined(uid: Int, elapsed: Int) = onStatus("Connected. Start talking!")

        override fun onUserOffline(uid: Int, reason: Int) = onStatus("Your partner left the call.")

        override fun onError(err: Int) {
            Log.e("VoiceCall", "Agora error $err")
            // 101 = invalid app ID, 109/110 = token required or expired.
            if (err == 101 || err == 109 || err == 110) onStatus("Voice call failed (error $err).")
        }
    }

    fun join(channel: String) {
        if (engine != null) return
        if (appId.isBlank()) {
            onStatus("Voice call is not configured in this build.")
            return
        }
        try {
            val config = RtcEngineConfig()
            config.mContext = context.applicationContext
            config.mAppId = appId
            config.mEventHandler = events
            val rtc = RtcEngine.create(config)
            engine = rtc
            rtc.enableAudio()
            rtc.setDefaultAudioRoutetoSpeakerphone(true)
            val options = ChannelMediaOptions()
            options.channelProfile = Constants.CHANNEL_PROFILE_COMMUNICATION
            options.clientRoleType = Constants.CLIENT_ROLE_BROADCASTER
            options.publishMicrophoneTrack = true
            options.autoSubscribeAudio = true
            onStatus("Connecting...")
            rtc.joinChannel(null, channel, 0, options)
        } catch (e: Exception) {
            Log.e("VoiceCall", "Could not start voice call", e)
            onStatus("Could not start the voice call.")
        }
    }

    fun setMuted(muted: Boolean) {
        engine?.muteLocalAudioStream(muted)
    }

    fun setSpeaker(on: Boolean) {
        engine?.setEnableSpeakerphone(on)
    }

    fun leave() {
        if (engine == null) return
        engine?.leaveChannel()
        engine = null
        RtcEngine.destroy()
    }
}
