package androidx.navigation.compose

import androidx.compose.runtime.Composable
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController

@Composable
fun NavHost(navController: NavHostController, startDestination: Any, builder: NavGraphBuilder.() -> Unit) {}

inline fun <reified T : Any> NavGraphBuilder.navigation(startDestination: Any, noinline builder: NavGraphBuilder.() -> Unit) {}

inline fun <reified T : Any> NavGraphBuilder.composable(noinline content: @Composable (NavBackStackEntry) -> Unit) {}
