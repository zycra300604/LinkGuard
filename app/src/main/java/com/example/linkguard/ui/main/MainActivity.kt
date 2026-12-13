package com.example.linkguard.ui.main

import android.os.Bundle
import android.widget.PopupMenu
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import com.example.linkguard.R
import com.example.linkguard.databinding.ActivityMainBinding
import com.example.linkguard.ui.dashboard.DashboardFragment
import com.example.linkguard.ui.history.HistoryFragment
import com.example.linkguard.ui.profile.ProfileFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        val savedTheme = getSharedPreferences("linkguard_settings", MODE_PRIVATE)
            .getInt("theme_mode", AppCompatDelegate.MODE_NIGHT_YES)
        AppCompatDelegate.setDefaultNightMode(savedTheme)
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupBottomNavigation()
        binding.btnTopMenu.setOnClickListener { showAccountMenu() }

        if (savedInstanceState == null) {
            loadFragment(DashboardFragment())
        }
    }

    private fun setupBottomNavigation() {
        binding.bottomNavMain.setOnItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.nav_home -> { loadFragment(DashboardFragment()); true }
                R.id.nav_history -> { loadFragment(HistoryFragment()); true }
                R.id.nav_profile -> { loadFragment(ProfileFragment()); true }
                else -> false
            }
        }
    }

    private fun loadFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.mainFragmentContainer, fragment)
            .commit()
    }

    private fun showAccountMenu() {
        PopupMenu(this, binding.btnTopMenu).apply {
            menu.add(0, 1, 0, R.string.menu_account)
            menu.add(0, 2, 1, R.string.menu_edit_name)
            menu.add(0, 3, 2, R.string.menu_change_email)
            menu.add(0, 4, 3, R.string.menu_change_password)
            menu.add(0, 5, 4, R.string.menu_theme)
            menu.add(0, 6, 5, R.string.menu_logout)
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    1 -> openProfileAction { }
                    2 -> openProfileAction { it.openEditNameDialog() }
                    3 -> openProfileAction { it.openChangeEmailDialog() }
                    4 -> openProfileAction { it.openChangePasswordDialog() }
                    5 -> openProfileAction { it.openThemeDialog() }
                    6 -> openProfileAction { it.openLogoutDialog() }
                    else -> false
                }
                true
            }
            show()
        }
    }

    private fun openProfileAction(action: (ProfileFragment) -> Unit) {
        val profile = ProfileFragment()
        supportFragmentManager.beginTransaction()
            .replace(R.id.mainFragmentContainer, profile)
            .runOnCommit {
                binding.bottomNavMain.menu.findItem(R.id.nav_profile)?.isChecked = true
                action(profile)
            }
            .commit()
    }
}
