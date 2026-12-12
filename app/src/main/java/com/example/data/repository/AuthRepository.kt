package com.example.data.repository

import com.example.data.local.UserAccountDao
import com.example.data.local.UserAccountEntity
import com.example.data.prefs.UserPreferencesRepository
import com.example.security.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

class AuthRepository(
    private val userAccountDao: UserAccountDao,
    private val prefsRepo: UserPreferencesRepository
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    val currentAccount: Flow<UserAccountEntity?> = prefsRepo.settings.flatMapLatest { settings ->
        val username = settings.loggedInUsername
        if (username.isNullOrBlank()) {
            flowOf(null)
        } else {
            userAccountDao.observeAccount(username)
        }
    }

    val registeredUsernames: Flow<List<String>> = userAccountDao.observeRegisteredUsernames()

    suspend fun signUp(
        usernameRaw: String,
        displayNameRaw: String,
        password: String,
        bioRaw: String = ""
    ): Result<UserAccountEntity> = withContext(Dispatchers.IO) {
        val username = PasswordHasher.normalizeUsername(usernameRaw)
        val displayName = displayNameRaw.trim()
        val bio = bioRaw.trim().ifEmpty { "Relay Offline Member" }

        if (!PasswordHasher.isValidUsername(username)) {
            return@withContext Result.failure(
                IllegalArgumentException("Username must be 3–20 characters (letters, numbers, _ or .)")
            )
        }
        if (displayName.length < 2 || displayName.length > 32) {
            return@withContext Result.failure(
                IllegalArgumentException("Display name must be 2–32 characters")
            )
        }
        if (password.length < 4) {
            return@withContext Result.failure(
                IllegalArgumentException("Password must be at least 4 characters")
            )
        }

        if (userAccountDao.getAccount(username) != null) {
            return@withContext Result.failure(
                IllegalStateException("Username @$username already exists on this device. Sign in instead.")
            )
        }

        val salt = PasswordHasher.generateSalt()
        val hash = PasswordHasher.hashPassword(password, salt)
        val palette = listOf(0xFF14B8A6, 0xFFF59E0B, 0xFF22D3EE, 0xFF818CF8, 0xFFFB7185)

        val account = UserAccountEntity(
            username = username,
            displayName = displayName,
            roleOrBio = bio,
            passwordHash = hash,
            passwordSalt = salt,
            accentColorHex = palette.random(),
            createdAt = System.currentTimeMillis()
        )
        userAccountDao.insertAccount(account)
        prefsRepo.setLoggedInSession(username, displayName)
        Result.success(account)
    }

    suspend fun signIn(
        usernameRaw: String,
        password: String
    ): Result<UserAccountEntity> = withContext(Dispatchers.IO) {
        val username = PasswordHasher.normalizeUsername(usernameRaw)
        if (username.isBlank() || password.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Enter both username and password")
            )
        }

        val account = userAccountDao.getAccount(username)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Invalid username or password")
            )

        val verified = PasswordHasher.verifyPassword(
            password = password,
            saltBase64 = account.passwordSalt,
            expectedHashBase64 = account.passwordHash
        )
        if (!verified) {
            return@withContext Result.failure(
                IllegalArgumentException("Invalid username or password")
            )
        }

        prefsRepo.setLoggedInSession(account.username, account.displayName)
        Result.success(account)
    }

    suspend fun signOut() {
        prefsRepo.setLoggedInSession(null, null)
    }

    suspend fun updateDisplayName(newName: String) {
        val cleaned = newName.trim().take(32)
        if (cleaned.length < 2) return
        val username = prefsRepo.settings.first().loggedInUsername
        if (!username.isNullOrBlank()) {
            userAccountDao.updateDisplayName(username, cleaned)
        }
        prefsRepo.setDisplayName(cleaned)
    }
}
