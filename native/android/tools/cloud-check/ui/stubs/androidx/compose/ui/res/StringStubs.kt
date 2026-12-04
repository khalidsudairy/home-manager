package androidx.compose.ui.res

import androidx.compose.runtime.Composable

// Desktop stand-ins with the same signatures as Android's androidx.compose.ui.res functions.
@Composable fun stringResource(id: Int): String = id.toString()
@Composable fun stringResource(id: Int, vararg formatArgs: Any): String = id.toString() + formatArgs.joinToString()
@Composable fun pluralStringResource(id: Int, count: Int): String = "$id/$count"
@Composable fun pluralStringResource(id: Int, count: Int, vararg formatArgs: Any): String = "$id/$count" + formatArgs.joinToString()
