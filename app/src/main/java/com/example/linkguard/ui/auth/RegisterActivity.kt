package com.example.linkguard.ui.auth

import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.example.linkguard.R
import com.example.linkguard.databinding.ActivityRegisterBinding
import com.example.linkguard.utils.Resource
import com.example.linkguard.viewmodel.AuthViewModel
import com.example.linkguard.viewmodel.ViewModelFactory

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private val viewModel: AuthViewModel by viewModels { ViewModelFactory(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupListeners()
        observeViewModel()
    }

    private fun setupListeners() {
        binding.btnRegister.setOnClickListener {
            handleRegister()
        }

        binding.tvGoToLogin.setOnClickListener {
            finish()
        }
    }

    private fun handleRegister() {
        val name = binding.etNameRegister.text?.toString()?.trim().orEmpty()
        val email = binding.etEmailRegister.text?.toString()?.trim().orEmpty()
        val pass = binding.etPasswordRegister.text?.toString()?.trim().orEmpty()
        val confirmPass = binding.etConfirmPasswordRegister.text?.toString()?.trim().orEmpty()

        var isValid = true

        if (name.isEmpty()) {
            binding.tilNameRegister.error = getString(R.string.error_name_required)
            isValid = false
        } else {
            binding.tilNameRegister.error = null
        }

        if (email.isEmpty()) {
            binding.tilEmailRegister.error = getString(R.string.error_email_required)
            isValid = false
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilEmailRegister.error = getString(R.string.error_email_invalid)
            isValid = false
        } else {
            binding.tilEmailRegister.error = null
        }

        if (pass.isEmpty()) {
            binding.tilPasswordRegister.error = getString(R.string.error_password_required)
            isValid = false
        } else if (pass.length < 6) {
            binding.tilPasswordRegister.error = getString(R.string.error_password_length)
            isValid = false
        } else {
            binding.tilPasswordRegister.error = null
        }

        if (confirmPass != pass) {
            binding.tilConfirmPasswordRegister.error = getString(R.string.error_password_mismatch)
            isValid = false
        } else {
            binding.tilConfirmPasswordRegister.error = null
        }

        if (isValid) {
            viewModel.register(name, email, pass)
        }
    }

    private fun observeViewModel() {
        viewModel.registerResult.observe(this) { resource ->
            when (resource) {
                is Resource.Loading -> {
                    binding.pbRegister.visibility = View.VISIBLE
                    binding.btnRegister.isEnabled = false
                }
                is Resource.Success -> {
                    binding.pbRegister.visibility = View.GONE
                    binding.btnRegister.isEnabled = true
                    Toast.makeText(this, getString(R.string.toast_register_success), Toast.LENGTH_SHORT).show()
                    finish()
                }
                is Resource.Error -> {
                    binding.pbRegister.visibility = View.GONE
                    binding.btnRegister.isEnabled = true
                    Toast.makeText(this, resource.message ?: getString(R.string.error_register_failed), Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}