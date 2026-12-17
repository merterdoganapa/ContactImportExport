package com.mea.contact_import_export

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.mea.contact_import_export.data.ThemeSettings
import com.mea.contact_import_export.ui.screens.home.AppContent
import com.mea.contact_import_export.ui.theme.ContactImportExportTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeSettings.load(this)
        setContent {
            val override by ThemeSettings.darkMode.collectAsState()
            ContactImportExportTheme(darkTheme = override ?: isSystemInDarkTheme()) {
                AppContent()
            }
        }

    }

}
