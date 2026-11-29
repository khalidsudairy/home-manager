package app.homemanager.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import app.homemanager.R
import app.homemanager.data.settings.AppSettings
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.format.propertyName
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.settings.AddPropertySheet

/**
 * Top-app-bar action that switches the property shown everywhere (All, Home, Farm…).
 * The icon is the current property's; "All" shows a swap icon. Hidden with only one property.
 * Admins also get an "Add property" item at the bottom.
 */
@Composable
fun PropertyMenuButton() {
    val env = LocalAppEnv.current
    val properties = rememberStoreState().data.properties
    val settings = rememberSettings()
    if (properties.size < 2) return
    val active = settings.activeProperty
    val current = properties.firstOrNull { it.id == active }
    var open by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    val isAdmin = settings.session?.isAdmin != false
    val select: (String) -> Unit = { id ->
        open = false
        env.settings.update { it.copy(activeProperty = id) }
    }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                imageVector = if (current == null) Icons.Outlined.SwapHoriz else propertyIcon(current.kind),
                contentDescription = stringResource(R.string.switchLocation),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.allProperties)) },
                leadingIcon = { Icon(Icons.Outlined.SwapHoriz, contentDescription = null) },
                trailingIcon = if (current == null) ({ Icon(Icons.Outlined.Check, contentDescription = null) }) else null,
                onClick = { select(AppSettings.ALL) },
            )
            for (p in properties) {
                DropdownMenuItem(
                    text = { Text(propertyName(p)) },
                    leadingIcon = { Icon(propertyIcon(p.kind), contentDescription = null) },
                    trailingIcon = if (p.id == active) ({ Icon(Icons.Outlined.Check, contentDescription = null) }) else null,
                    onClick = { select(p.id) },
                )
            }
            if (isAdmin) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.addProperty)) },
                    leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    onClick = {
                        open = false
                        adding = true
                    },
                )
            }
        }
    }
    if (adding) AddPropertySheet(onDismiss = { adding = false })
}
