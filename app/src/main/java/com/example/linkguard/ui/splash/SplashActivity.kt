package com.example.linkguard.ui.splash

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.linkguard.data.repository.AuthRepository
import com.example.linkguard.databinding.ActivitySplashBinding
import com.example.linkguard.ui.auth.LoginActivity
import com.example.linkguard.ui.main.MainActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SplashActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashBinding
    private lateinit var authRepository: AuthRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        authRepository = AuthRepository(this)

        lifecycleScope.launch {
            delay(1800)
            checkAuthenticationState()
        }
    }

    private fun checkAuthenticationState() {
        val user = authRepository.getCurrentUser()
        if (user != null) {
            startActivity(Intent(this, MainActivity::class.java))
        } else {
            startActivity(Intent(this, LoginActivity::class.java))
        }
        finish()
    }
}