package app.homemanager

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import app.homemanager.platform.AppLanguage
import app.homemanager.ui.HomeManagerRoot

/**
 * AppCompatActivity (a ComponentActivity) so AppCompatDelegate.setApplicationLocales also works
 * below Android 13. Edge-to-edge; predictive back is on via android:enableOnBackInvokedCallback.
 */
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as HomeManagerApp).container
        // The language can also be changed in system Settings (Android 13+): keep ours in step.
        val lang = AppLanguage.current()
        if (container.settings.value.lang != lang) container.settings.update { it.copy(lang = lang) }
        setContent { HomeManagerRoot(container.env) }
    }
}
