package app.homemanager

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.homemanager.platform.AppLanguage
import app.homemanager.ui.HomeManagerRoot
import app.homemanager.ui.theme.isDark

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

        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle()
            val dark = isDark(settings.mode, isSystemInDarkTheme())
            // System bar icons follow the app's own Light/Dark choice, not only the phone's.
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
                )
                onDispose {}
            }
            HomeManagerRoot(container.env)
        }
    }

    private companion object {
        // Same scrims androidx.activity uses for 3-button navigation.
        val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
