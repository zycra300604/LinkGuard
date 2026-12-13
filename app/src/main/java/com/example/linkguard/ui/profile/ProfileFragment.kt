package com.example.linkguard.ui.profile

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.example.linkguard.R
import com.example.linkguard.databinding.FragmentProfileBinding
import com.example.linkguard.ui.auth.LoginActivity
import com.example.linkguard.utils.Resource
import com.example.linkguard.viewmodel.AuthViewModel
import com.example.linkguard.viewmodel.ViewModelFactory
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class ProfileFragment : Fragment() {
    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private val authViewModel: AuthViewModel by viewModels { ViewModelFactory(requireContext()) }
    private var displayedName = ""
    private var successMessageRes = R.string.profile_name_updated

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupListeners()
        observeViewModel()
        authViewModel.checkCurrentUser()
    }

    // Dipanggil dari menu hamburger di bagian atas aplikasi.
    fun openEditNameDialog() = showEditNameDialog()
    fun openChangeEmailDialog() = showChangeEmailDialog()
    fun openChangePasswordDialog() = showChangePasswordDialog()
    fun openThemeDialog() = showThemeDialog()
    fun openLogoutDialog() { binding.btnLogout.performClick() }

    private fun setupListeners() {
        binding.btnEditName.setOnClickListener { showEditNameDialog() }
        binding.btnChangeEmail.setOnClickListener { showChangeEmailDialog() }
        binding.btnChangePassword.setOnClickListener { showChangePasswordDialog() }
        binding.btnTheme.setOnClickListener { showThemeDialog() }
        binding.btnLogout.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.btn_logout)
                .setMessage(R.string.toast_logged_out)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_logout) { _, _ ->
                    authViewModel.logout()
                    val intent = Intent(requireContext(), LoginActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    startActivity(intent)
                }.show()
        }
    }

    private fun observeViewModel() {
        authViewModel.currentUser.observe(viewLifecycleOwner) { user ->
            if (user != null) {
                displayedName = user.name
                binding.tvProfileName.text = user.name
                binding.tvProfileEmail.text = user.email
            }
        }
        authViewModel.profileAction.observe(viewLifecycleOwner) { result ->
            when (result) {
                is Resource.Loading -> setActionsEnabled(false)
                is Resource.Success -> {
                    setActionsEnabled(true)
                    val message = if (result.data == true) getString(successMessageRes) else getString(R.string.profile_update_failed)
                    Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                    authViewModel.checkCurrentUser()
                }
                is Resource.Error -> {
                    setActionsEnabled(true)
                    Toast.makeText(requireContext(), result.message ?: getString(R.string.profile_update_failed), Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun setActionsEnabled(enabled: Boolean) {
        binding.btnEditName.isEnabled = enabled
        binding.btnChangeEmail.isEnabled = enabled
        binding.btnChangePassword.isEnabled = enabled
        binding.btnTheme.isEnabled = enabled
    }

    private fun inputField(hint: String, password: Boolean = false): Pair<TextInputLayout, TextInputEditText> {
        val layout = TextInputLayout(requireContext()).apply { this.hint = hint }
        val edit = TextInputEditText(layout.context).apply {
            if (password) inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        layout.addView(edit)
        return layout to edit
    }

    private fun dialogContainer(vararg fields: TextInputLayout): LinearLayout = LinearLayout(requireContext()).apply {
        orientation = LinearLayout.VERTICAL
        val pad = (20 * resources.displayMetrics.density).toInt()
        setPadding(pad, pad / 2, pad, 0)
        fields.forEachIndexed { index, field ->
            addView(field, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                if (index > 0) topMargin = (10 * resources.displayMetrics.density).toInt()
            })
        }
    }

    private fun showEditNameDialog() {
        val (layout, edit) = inputField(getString(R.string.profile_enter_name))
        edit.setText(displayedName)
        MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.profile_edit_name)
            .setView(dialogContainer(layout)).setNegativeButton(R.string.btn_cancel, null)
            .setPositiveButton(R.string.btn_save, null).create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val value = edit.text?.toString()?.trim().orEmpty()
                        if (value.isBlank()) layout.error = getString(R.string.error_name_required)
                        else { layout.error = null; successMessageRes = R.string.profile_name_updated; authViewModel.updateDisplayName(value); dialog.dismiss() }
                    }
                }
                dialog.show()
            }
    }

    private fun showChangeEmailDialog() {
        val (emailLayout, email) = inputField(getString(R.string.profile_enter_email))
        email.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        val (passLayout, pass) = inputField(getString(R.string.profile_current_password), true)
        MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.profile_change_email)
            .setView(dialogContainer(emailLayout, passLayout)).setNegativeButton(R.string.btn_cancel, null)
            .setPositiveButton(R.string.btn_save, null).create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val mail = email.text?.toString()?.trim().orEmpty()
                        val password = pass.text?.toString().orEmpty()
                        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(mail).matches()) emailLayout.error = getString(R.string.error_invalid_email)
                        else if (password.isBlank()) passLayout.error = getString(R.string.error_password_required)
                        else { emailLayout.error = null; passLayout.error = null; successMessageRes = R.string.profile_email_verify_notice; authViewModel.updateEmail(mail, password); dialog.dismiss() }
                    }
                }
                dialog.show()
            }
    }

    private fun showChangePasswordDialog() {
        val (oldLayout, oldPass) = inputField(getString(R.string.profile_current_password), true)
        val (newLayout, newPass) = inputField(getString(R.string.profile_new_password), true)
        val (confirmLayout, confirm) = inputField(getString(R.string.profile_confirm_password), true)
        MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.profile_change_password)
            .setView(dialogContainer(oldLayout, newLayout, confirmLayout)).setNegativeButton(R.string.btn_cancel, null)
            .setPositiveButton(R.string.btn_save, null).create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val old = oldPass.text?.toString().orEmpty()
                        val fresh = newPass.text?.toString().orEmpty()
                        val repeated = confirm.text?.toString().orEmpty()
                        when {
                            old.isBlank() -> oldLayout.error = getString(R.string.error_password_required)
                            fresh.length < 6 -> newLayout.error = getString(R.string.error_password_length)
                            fresh != repeated -> confirmLayout.error = getString(R.string.error_password_mismatch)
                            else -> { oldLayout.error = null; newLayout.error = null; confirmLayout.error = null; successMessageRes = R.string.profile_password_updated; authViewModel.updatePassword(old, fresh); dialog.dismiss() }
                        }
                    }
                }
                dialog.show()
            }
    }

    private fun showThemeDialog() {
        val options = arrayOf(getString(R.string.profile_theme_dark), getString(R.string.profile_theme_light), getString(R.string.profile_theme_system))
        val prefs = requireContext().getSharedPreferences("linkguard_settings", android.content.Context.MODE_PRIVATE)
        val selected = prefs.getInt("theme_mode", AppCompatDelegate.MODE_NIGHT_YES)
        val checked = when (selected) { AppCompatDelegate.MODE_NIGHT_NO -> 1; AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM -> 2; else -> 0 }
        MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.profile_theme_title)
            .setSingleChoiceItems(options, checked) { dialog, which ->
                val mode = when (which) { 1 -> AppCompatDelegate.MODE_NIGHT_NO; 2 -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM; else -> AppCompatDelegate.MODE_NIGHT_YES }
                prefs.edit().putInt("theme_mode", mode).apply()
                AppCompatDelegate.setDefaultNightMode(mode)
                dialog.dismiss()
            }.setNegativeButton(R.string.btn_cancel, null).show()
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
