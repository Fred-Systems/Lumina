package com.lumina.launcher

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import com.lumina.launcher.ui.home.LauncherViewModel
import com.lumina.launcher.ui.settings.SettingsScreen
import com.lumina.launcher.ui.theme.LuminaTheme

class SettingsActivity : FragmentActivity() {
    private val vm: LauncherViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val theme by vm.themeMode.collectAsState()
            LuminaTheme(mode = theme) {
                SettingsScreen(vm = vm, onClose = { finish() })
            }
        }
    }
}
