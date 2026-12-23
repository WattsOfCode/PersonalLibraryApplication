package com.example.booknookv2

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class LoginResult {
    data class Success(val user: User) : LoginResult()
    object InvalidCredentials : LoginResult()
    object NoSavedUser : LoginResult()
    data class Error(val message: String) : LoginResult()
}

class LoginViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as BookNookApplication).userRepository

    private val _loginResult = MutableLiveData<Event<LoginResult>>()
    val loginResult: LiveData<Event<LoginResult>> = _loginResult

    private val _busy = MutableLiveData(false)
    val busy: LiveData<Boolean> = _busy

    fun loginUser(username: String, password: String) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val user = repository.getUserByUsername(username.trim())
                val ok = user != null &&
                    withContext(Dispatchers.Default) { PasswordHasher.verify(password, user.passwordHash) }
                if (user == null || !ok) {
                    post(LoginResult.InvalidCredentials)
                    return@launch
                }
                // Accounts made before salted hashing are upgraded on their next login.
                if (PasswordHasher.needsRehash(user.passwordHash)) {
                    val newHash = withContext(Dispatchers.Default) { PasswordHasher.hash(password) }
                    repository.updatePassword(user.id, newHash)
                }
                UserSession.login(user)
                post(LoginResult.Success(user))
            } catch (e: Exception) {
                post(LoginResult.Error("Login failed: ${e.message}"))
            } finally {
                _busy.value = false
            }
        }
    }

    /** After a successful biometric prompt: logs in the user who last used a password on this device. */
    fun loginWithBiometricUser() {
        val userId = UserSession.biometricUserId()
        if (userId <= 0) {
            post(LoginResult.NoSavedUser)
            return
        }
        viewModelScope.launch {
            val user = repository.getUserById(userId)
            if (user == null) {
                UserSession.forget()
                post(LoginResult.NoSavedUser)
            } else {
                UserSession.login(user)
                post(LoginResult.Success(user))
            }
        }
    }

    private fun post(result: LoginResult) = _loginResult.postValue(Event(result))
}
