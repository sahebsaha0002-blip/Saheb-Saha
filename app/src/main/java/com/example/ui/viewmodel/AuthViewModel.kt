package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AuthFormState(
    val isSignUpMode: Boolean = true,
    val username: String = "",
    val displayName: String = "",
    val password: String = "",
    val bio: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    val registeredUsernames: StateFlow<List<String>> = authRepository.registeredUsernames
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val _formState = MutableStateFlow(AuthFormState())
    val formState: StateFlow<AuthFormState> = _formState.asStateFlow()

    init {
        viewModelScope.launch {
            val existing = authRepository.registeredUsernames.first()
            if (existing.isNotEmpty()) {
                _formState.value = _formState.value.copy(
                    isSignUpMode = false,
                    username = existing.first()
                )
            }
        }
    }

    fun setSignUpMode(isSignUp: Boolean) {
        _formState.value = _formState.value.copy(
            isSignUpMode = isSignUp,
            errorMessage = null
        )
    }

    fun onUsernameChange(value: String) {
        _formState.value = _formState.value.copy(username = value, errorMessage = null)
    }

    fun onDisplayNameChange(value: String) {
        _formState.value = _formState.value.copy(displayName = value, errorMessage = null)
    }

    fun onPasswordChange(value: String) {
        _formState.value = _formState.value.copy(password = value, errorMessage = null)
    }

    fun onBioChange(value: String) {
        _formState.value = _formState.value.copy(bio = value, errorMessage = null)
    }

    fun selectSavedUsername(username: String) {
        _formState.value = _formState.value.copy(
            isSignUpMode = false,
            username = username,
            password = "",
            errorMessage = null
        )
    }

    fun submit() {
        val current = _formState.value
        if (current.isLoading) return
        _formState.value = current.copy(isLoading = true, errorMessage = null)

        viewModelScope.launch {
            val result = if (current.isSignUpMode) {
                authRepository.signUp(
                    usernameRaw = current.username,
                    displayNameRaw = current.displayName,
                    password = current.password,
                    bioRaw = current.bio
                )
            } else {
                authRepository.signIn(
                    usernameRaw = current.username,
                    password = current.password
                )
            }

            result.fold(
                onSuccess = {
                    _formState.value = AuthFormState()
                },
                onFailure = { error ->
                    _formState.value = _formState.value.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Authentication failed"
                    )
                }
            )
        }
    }
}
