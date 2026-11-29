package app.homemanager.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.homemanager.R
import app.homemanager.ui.format.Fmt
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.navigation.AppShell
import app.homemanager.ui.signin.SignInFlow
import app.homemanager.ui.theme.HomeManagerTheme

/** Theme, formatting and the sign-in gate. */
@Composable
fun HomeManagerRoot(env: AppEnv) {
    val settings by env.settings.settings.collectAsStateWithLifecycle()
    HomeManagerTheme(accent = settings.accent, mode = settings.mode, dynamicScheme = env.platform::dynamicColorScheme) {
        val sar = stringResource(R.string.sar)
        val fmt = remember(settings.lang, sar) { Fmt(settings.lang, sar) }
        CompositionLocalProvider(LocalAppEnv provides env, LocalFmt provides fmt) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                val session = settings.session
                if (session == null) SignInFlow() else AppShell(session)
            }
        }
    }
}
