package com.ranjit.geminicustom

import android.app.Application
import com.ranjit.geminicustom.audio.VoiceAudioController
import com.ranjit.geminicustom.data.local.GeminiCustomDatabase
import com.ranjit.geminicustom.data.ota.OtaUpdateManager
import com.ranjit.geminicustom.data.prefs.SettingsStore
import com.ranjit.geminicustom.data.remote.GatewayApiClient

class GeminiCustomApp : Application() {
    lateinit var database: GeminiCustomDatabase
        private set
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var apiClient: GatewayApiClient
        private set
    lateinit var voiceController: VoiceAudioController
        private set
    lateinit var otaUpdateManager: OtaUpdateManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = GeminiCustomDatabase.get(this)
        settingsStore = SettingsStore(this)
        apiClient = GatewayApiClient()
        voiceController = VoiceAudioController(this, apiClient)
        otaUpdateManager = OtaUpdateManager(this, apiClient)
    }
}
