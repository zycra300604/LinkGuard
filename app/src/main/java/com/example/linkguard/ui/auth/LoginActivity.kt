package com.example.linkguard.ui.auth

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.example.linkguard.R
import com.example.linkguard.databinding.ActivityLoginBinding
import com.example.linkguard.ui.main.MainActivity
import com.example.linkguard.utils.Resource
import com.example.linkguard.viewmodel.AuthViewModel
import com.example.linkguard.viewmodel.ViewModelFactory

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private val viewModel: AuthViewModel by viewModels { ViewModelFactory(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupListeners()
        observeViewModel()
    }

    private fun setupListeners() {
        binding.btnLogin.setOnClickListener {
            handleLogin()
        }

        binding.tvGoToRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun handleLogin() {
        val email = binding.etEmailLogin.text?.toString()?.trim().orEmpty()
        val pass = binding.etPasswordLogin.text?.toString()?.trim().orEmpty()

        var isValid = true

        if (email.isEmpty()) {
            binding.tilEmailLogin.error = getString(R.string.error_email_required)
            isValid = false
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilEmailLogin.error = getString(R.string.error_email_invalid)
            isValid = false
        } else {
            binding.tilEmailLogin.error = null
        }

        if (pass.isEmpty()) {
            binding.tilPasswordLogin.error = getString(R.string.error_password_required)
            isValid = false
        } else if (pass.length < 6) {
            binding.tilPasswordLogin.error = getString(R.string.error_password_length)
            isValid = false
        } else {
            binding.tilPasswordLogin.error = null
        }

        if (isValid) {
            viewModel.login(email, pass)
        }
    }

    private fun observeViewModel() {
        viewModel.loginResult.observe(this) { resource ->
            when (resource) {
                is Resource.Loading -> {
                    binding.pbLogin.visibility = View.VISIBLE
                    binding.btnLogin.isEnabled = false
                }
                is Resource.Success -> {
                    binding.pbLogin.visibility = View.GONE
                    binding.btnLogin.isEnabled = true
                    Toast.makeText(this, getString(R.string.toast_login_success), Toast.LENGTH_SHORT).show()
                    startActivity(Intent(this, MainActivity::class.java))
                    finish()
                }
                is Resource.Error -> {
                    binding.pbLogin.visibility = View.GONE
                    binding.btnLogin.isEnabled = true
                    Toast.makeText(this, resource.message ?: getString(R.string.error_login_failed), Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}