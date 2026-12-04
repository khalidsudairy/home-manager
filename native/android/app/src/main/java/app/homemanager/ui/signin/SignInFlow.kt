package app.homemanager.ui.signin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.logic.StaffLogin
import app.homemanager.sync.AuthFailure
import app.homemanager.sync.SignInOutcome
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.components.GradientButton
import app.homemanager.ui.components.IconTile
import app.homemanager.ui.components.Note
import app.homemanager.ui.components.SecondaryButton
import app.homemanager.ui.components.TextInput
import app.homemanager.ui.components.Tone
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Space
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class Step { admin, signUp, staff, household }

/**
 * Admin email + password, Staff username + PIN, then "set up your household" for a new login.
 * Without Supabase keys, any email and password open the sample household (as in the web preview).
 */
@Composable
fun SignInFlow() {
    val env = LocalAppEnv.current
    val session = env.session
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(Step.admin) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }

    val msgSignIn = stringResource(R.string.signInFailed)
    val msgStaff = stringResource(R.string.staffSignInFailed)
    val msgNetwork = stringResource(R.string.networkError)
    val msgConfirm = stringResource(R.string.checkEmail)

    fun launchAuth(staff: Boolean = false, block: suspend () -> SignInOutcome?) {
        busy = true
        error = null
        info = null
        scope.launch {
            try {
                when (block()) {
                    SignInOutcome.NeedsHousehold -> step = Step.household
                    SignInOutcome.ConfirmEmail -> {
                        info = msgConfirm
                        step = Step.admin
                    }
                    else -> Unit
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: AuthFailure.InvalidCredentials) {
                error = if (staff) msgStaff else msgSignIn
            } catch (e: AuthFailure.Network) {
                error = msgNetwork
            } catch (e: Exception) {
                error = e.message ?: msgSignIn
            } finally {
                busy = false
            }
        }
    }

    Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(Space.screen),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            IconTile(Icons.Outlined.Home, tone = Tone.accent, size = 56.dp)
            when (step) {
                Step.admin, Step.signUp -> AdminForm(
                    signUp = step == Step.signUp,
                    busy = busy,
                    serverConfigured = session.isServerConfigured,
                    onSubmit = { email, password ->
                        launchAuth { if (step == Step.signUp) session.signUpAdmin(email, password) else session.signInAdmin(email, password) }
                    },
                    onForgot = { email ->
                        launchAuth {
                            session.resetPassword(email)
                            null
                        }
                    },
                    onToggleSignUp = { step = if (step == Step.signUp) Step.admin else Step.signUp },
                    onStaff = { step = Step.staff },
                )
                Step.staff -> StaffForm(
                    busy = busy,
                    serverConfigured = session.isServerConfigured,
                    onSubmit = { username, pin -> launchAuth(staff = true) { session.signInStaff(username, pin) } },
                    onAdmin = { step = Step.admin },
                )
                Step.household -> HouseholdSetup(
                    busy = busy,
                    onCreate = { name, you -> launchAuth { session.createHousehold(name, you); SignInOutcome.SignedIn } },
                    onJoin = { code, you -> launchAuth { session.joinWithInvite(code, you); SignInOutcome.SignedIn } },
                )
            }
            if (busy) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            info?.let { Note(it) }
            if (session.isServerConfigured && step != Step.household) {
                TextButton(onClick = { session.startSample() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(stringResource(R.string.useSampleData))
                }
            }
        }
    }
}

@Composable
private fun AdminForm(
    signUp: Boolean,
    busy: Boolean,
    serverConfigured: Boolean,
    onSubmit: (String, String) -> Unit,
    onForgot: (String) -> Unit,
    onToggleSignUp: () -> Unit,
    onStaff: () -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var missing by remember { mutableStateOf(false) }
    var resetNote by remember { mutableStateOf(false) }

    Text(stringResource(if (signUp) R.string.createAccount else R.string.signInTitle), style = MaterialTheme.typography.headlineLarge)
    Text(stringResource(R.string.signInSubtitle), color = HomeTheme.colors.muted)
    TextInput(
        label = stringResource(R.string.email),
        value = email,
        onValueChange = { email = it },
        keyboardType = KeyboardType.Email,
        capitalization = KeyboardCapitalization.None,
    )
    OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        label = { Text(stringResource(R.string.password)) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
    if (missing) Text(stringResource(R.string.signInError), color = MaterialTheme.colorScheme.error)
    GradientButton(
        text = stringResource(if (signUp) R.string.createAccount else R.string.signIn),
        enabled = !busy,
        onClick = {
            missing = email.isBlank() || password.isBlank()
            if (!missing) onSubmit(email, password)
        },
        modifier = Modifier.fillMaxWidth(),
    )
    if (!serverConfigured) Note(stringResource(R.string.previewNote))
    if (serverConfigured) {
        TextButton(onClick = onToggleSignUp) { Text(stringResource(if (signUp) R.string.haveAccount else R.string.createAccount)) }
        if (!signUp) {
            TextButton(onClick = {
                if (email.isNotBlank()) {
                    onForgot(email)
                    resetNote = true
                }
            }) { Text(stringResource(R.string.forgotPassword)) }
            if (resetNote) Note(stringResource(R.string.resetSent))
        }
    }
    SecondaryButton(stringResource(R.string.staffSignInLink), onClick = onStaff, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun StaffForm(busy: Boolean, serverConfigured: Boolean, onSubmit: (String, String) -> Unit, onAdmin: () -> Unit) {
    var username by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }

    Text(stringResource(R.string.staffSignIn), style = MaterialTheme.typography.headlineLarge)
    if (!serverConfigured) {
        Note(stringResource(R.string.staffSignInNote))
    } else {
        TextInput(
            label = stringResource(R.string.username),
            value = username,
            onValueChange = { username = it },
            capitalization = KeyboardCapitalization.None,
        )
        OutlinedTextField(
            value = pin,
            onValueChange = { v -> pin = v.filter { it.isDigit() }.take(6) },
            label = { Text(stringResource(R.string.pinLabel)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth(),
        )
        if (invalid) Text(stringResource(R.string.staffSignInError), color = MaterialTheme.colorScheme.error)
        GradientButton(
            text = stringResource(R.string.signIn),
            enabled = !busy,
            onClick = {
                invalid = !StaffLogin.isValidUsername(username) || !StaffLogin.isValidPin(pin)
                if (!invalid) onSubmit(username, pin)
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    SecondaryButton(stringResource(R.string.adminSignIn), onClick = onAdmin, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun HouseholdSetup(busy: Boolean, onCreate: (String, String) -> Unit, onJoin: (String, String) -> Unit) {
    var householdName by remember { mutableStateOf("") }
    var yourName by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }

    Text(stringResource(R.string.setupHousehold), style = MaterialTheme.typography.headlineLarge)
    Text(stringResource(R.string.setupHouseholdBody), color = HomeTheme.colors.muted)
    TextInput(stringResource(R.string.yourName), yourName, { yourName = it }, capitalization = KeyboardCapitalization.Words)
    TextInput(stringResource(R.string.householdNameLabel), householdName, { householdName = it }, capitalization = KeyboardCapitalization.Words)
    GradientButton(
        text = stringResource(R.string.continueLabel),
        enabled = !busy && householdName.isNotBlank(),
        onClick = { onCreate(householdName, yourName) },
        modifier = Modifier.fillMaxWidth(),
    )
    Text(stringResource(R.string.joinWithCode), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = Space.lg))
    TextInput(stringResource(R.string.inviteCodeLabel), code, { code = it }, capitalization = KeyboardCapitalization.None)
    SecondaryButton(
        text = stringResource(R.string.joinWithCode),
        onClick = { if (code.isNotBlank()) onJoin(code, yourName) },
        modifier = Modifier.fillMaxWidth(),
    )
}
