package com.example

import androidx.compose.runtime.Composable
import com.example.core.PreferencesManager
import com.example.core.UserAppPreferences

/**
 * Release builds NEVER bypass Google Sign-In. Always returns false so AuthScreen is shown.
 */
@Composable
fun DebugPreviewHost(
    preferencesManager: PreferencesManager,
    preferences: UserAppPreferences,
    onExitToAuth: () -> Unit
): Boolean = false
