package com.example.booknookv2

import android.app.Application
import android.database.sqlite.SQLiteConstraintException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RegisterViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as BookNookApplication).userRepository

    private val _result = MutableLiveData<Event<RegistrationResult>>()
    val result: LiveData<Event<RegistrationResult>> = _result

    private val _busy = MutableLiveData(false)
    val busy: LiveData<Boolean> = _busy

    fun registerUser(username: String, email: String, password: String, imagePath: String?) {
        val name = username.trim()
        val mail = email.trim()
        RegistrationValidator.validate(name, mail, password)?.let {
            post(RegistrationResult.Invalid(it))
            return
        }
        viewModelScope.launch {
            _busy.value = true
            try {
                when {
                    repository.getUserByUsername(name) != null -> post(RegistrationResult.UsernameTaken)
                    repository.getUserByEmail(mail) != null -> post(RegistrationResult.EmailTaken)
                    else -> {
                        val hash = withContext(Dispatchers.Default) { PasswordHasher.hash(password) }
                        repository.insertUser(
                            User(username = name, email = mail, passwordHash = hash, profileImagePath = imagePath)
                        )
                        post(RegistrationResult.Success)
                    }
                }
            } catch (e: SQLiteConstraintException) {
                // Another registration took the name or email between the check and the insert.
                post(RegistrationResult.Invalid("That username or email is already registered"))
            } catch (e: Exception) {
                post(RegistrationResult.Invalid("Couldn't create the account: ${e.message}"))
            } finally {
                _busy.value = false
            }
        }
    }

    private fun post(r: RegistrationResult) = _result.postValue(Event(r))
}
