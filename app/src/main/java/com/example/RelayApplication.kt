package com.example

import android.app.Application
import com.example.data.local.RelayDatabase
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.ChatRepository
import com.example.media.MediaStorageHelper
import com.example.media.VoiceAudioEngine
import com.example.notifications.RelayNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RelayApplication : Application() {

    lateinit var database: RelayDatabase
        private set
    lateinit var preferencesRepository: UserPreferencesRepository
        private set
    lateinit var authRepository: AuthRepository
        private set
    lateinit var mediaStorageHelper: MediaStorageHelper
        private set
    lateinit var voiceAudioEngine: VoiceAudioEngine
        private set
    lateinit var notificationManager: RelayNotificationManager
        private set
    lateinit var chatRepository: ChatRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        database = RelayDatabase.getInstance(this)
        preferencesRepository = UserPreferencesRepository(this)
        authRepository = AuthRepository(
            userAccountDao = database.userAccountDao(),
            prefsRepo = preferencesRepository
        )
        mediaStorageHelper = MediaStorageHelper(this)
        voiceAudioEngine = VoiceAudioEngine(this)
        notificationManager = RelayNotificationManager(this).apply {
            createNotificationChannel()
        }
        chatRepository = ChatRepository(
            conversationDao = database.conversationDao(),
            messageDao = database.messageDao(),
            directoryPersonDao = database.directoryPersonDao(),
            prefsRepo = preferencesRepository,
            notificationManager = notificationManager
        )
        appScope.launch {
            chatRepository.ensureSeeded()
        }
    }
}
