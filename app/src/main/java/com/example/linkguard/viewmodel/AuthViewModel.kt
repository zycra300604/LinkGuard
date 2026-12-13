package com.example.linkguard.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.linkguard.data.model.User
import com.example.linkguard.data.repository.AuthRepository
import com.example.linkguard.utils.Resource
import kotlinx.coroutines.launch

class AuthViewModel(private val repository: AuthRepository) : ViewModel() {

    private val _loginResult = MutableLiveData<Resource<User>>()
    val loginResult: LiveData<Resource<User>> = _loginResult

    private val _registerResult = MutableLiveData<Resource<User>>()
    val registerResult: LiveData<Resource<User>> = _registerResult

    private val _profileAction = MutableLiveData<Resource<Boolean>>()
    val profileAction: LiveData<Resource<Boolean>> = _profileAction

    private val _currentUser = MutableLiveData<User?>()
    val currentUser: LiveData<User?> = _currentUser

    fun checkCurrentUser() {
        _currentUser.value = repository.getCurrentUser()
    }

    fun login(email: String, pass: String) {
        _loginResult.value = Resource.Loading()
        viewModelScope.launch {
            _loginResult.value = repository.login(email, pass)
        }
    }

    fun register(name: String, email: String, pass: String) {
        _registerResult.value = Resource.Loading()
        viewModelScope.launch {
            _registerResult.value = repository.register(name, email, pass)
        }
    }


    fun updateDisplayName(name: String) {
        _profileAction.value = Resource.Loading()
        viewModelScope.launch {
            when (val result = repository.updateDisplayName(name)) {
                is Resource.Success -> {
                    _currentUser.value = result.data
                    _profileAction.value = Resource.Success(true)
                }
                is Resource.Error -> _profileAction.value = Resource.Error(result.message ?: "")
                is Resource.Loading -> _profileAction.value = Resource.Loading()
            }
        }
    }

    fun updateEmail(email: String, currentPassword: String) {
        _profileAction.value = Resource.Loading()
        viewModelScope.launch {
            when (val result = repository.updateEmail(email, currentPassword)) {
                is Resource.Success -> _profileAction.value = Resource.Success(true)
                is Resource.Error -> _profileAction.value = Resource.Error(result.message ?: "")
                is Resource.Loading -> _profileAction.value = Resource.Loading()
            }
        }
    }

    fun updatePassword(currentPassword: String, newPassword: String) {
        _profileAction.value = Resource.Loading()
        viewModelScope.launch {
            when (val result = repository.updatePassword(currentPassword, newPassword)) {
                is Resource.Success -> _profileAction.value = Resource.Success(true)
                is Resource.Error -> _profileAction.value = Resource.Error(result.message ?: "")
                is Resource.Loading -> _profileAction.value = Resource.Loading()
            }
        }
    }


    fun logout() {
        repository.logout()
        _currentUser.value = null
    }
}