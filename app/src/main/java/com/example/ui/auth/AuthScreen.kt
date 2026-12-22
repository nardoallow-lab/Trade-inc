package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.ui.theme.InkOnSignal
import com.example.ui.theme.Obsidian
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "TradeIncAuth"

fun Context?.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

fun signOut(credentialManager: CredentialManager, scope: CoroutineScope) {
    scope.launch {
        withContext(NonCancellable) {
            runCatching {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            }.onFailure { err ->
                Log.w(TAG, "clearCredentialState failed", err)
            }
            Firebase.auth.signOut()
        }
    }
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()
    val serverClientId = remember(context) { context.getString(R.string.default_web_client_id) }

    var busy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    suspend fun exchangeGoogleCredential(credential: androidx.credentials.Credential) {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            Firebase.auth.signInWithCredential(firebaseCred).await()
            onAuthSuccess()
        } else {
            errorMessage = "Unsupported sign-in credential received."
        }
    }

    // Attempt silent auto-sign-in once if an authorized Google credential is already cached.
    LaunchedEffect(activity) {
        if (activity == null || Firebase.auth.currentUser != null) return@LaunchedEffect
        try {
            val autoOption = GetGoogleIdOption.Builder()
                .setServerClientId(serverClientId)
                .setFilterByAuthorizedAccounts(true)
                .build()
            val req = GetCredentialRequest.Builder()
                .addCredentialOption(autoOption)
                .build()
            val resp = credentialManager.getCredential(activity, req)
            exchangeGoogleCredential(resp.credential)
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            // Normal on first launch before the user signs in interactively.
        } catch (_: GetCredentialCancellationException) {
            // User dismissed silent sheet.
        } catch (e: Exception) {
            Log.d(TAG, "Silent sign-in skipped: ${e.message}")
        }
    }

    fun startInteractiveSignIn() {
        val hostActivity = activity
        if (hostActivity == null) {
            errorMessage = "Unable to launch Google Sign-In from this context."
            return
        }
        errorMessage = null
        busy = true
        scope.launch {
            try {
                val option = GetSignInWithGoogleOption.Builder(serverClientId).build()
                val req = GetCredentialRequest.Builder()
                    .addCredentialOption(option)
                    .build()
                val resp = credentialManager.getCredential(hostActivity, req)
                exchangeGoogleCredential(resp.credential)
            } catch (e: CancellationException) {
                throw e
            } catch (_: GetCredentialCancellationException) {
                errorMessage = null
            } catch (e: Exception) {
                Log.e(TAG, "Interactive Google Sign-In failed", e)
                errorMessage = e.localizedMessage ?: "Sign-in failed. Please try again."
            } finally {
                busy = false
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0E1721), Obsidian, Obsidian),
                ),
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(ObsidianSurface)
                .border(1.dp, SlateBorder, RoundedCornerShape(24.dp))
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(id = R.drawable.trade_inc_icon_fg_1797928282738),
                contentDescription = "Trade Inc logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.dp, SignalEmerald.copy(alpha = 0.45f), RoundedCornerShape(22.dp)),
            )

            Spacer(Modifier.height(18.dp))

            Text(
                text = "Trade Inc",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Automated Multi-Broker Execution & Risk Desk",
                style = MaterialTheme.typography.bodyLarge,
                color = SignalCyan,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(24.dp))

            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                FeatureRow(
                    icon = Icons.Rounded.AccountBalance,
                    accent = SignalEmerald,
                    title = "IC Markets + Multi-Broker",
                    subtitle = "Connect Pepperstone, OANDA v20, Eightcap, IBKR or custom REST bridges.",
                )
                FeatureRow(
                    icon = Icons.Rounded.Shield,
                    accent = SignalCyan,
                    title = "Automated Risk Guard",
                    subtitle = "Floor-rounded lot sizing, ATR/pip SL & TP, and daily drawdown auto-halt.",
                )
                FeatureRow(
                    icon = Icons.Rounded.AutoGraph,
                    accent = Color(0xFFF59E0B),
                    title = "Cloud-Synced Audit Trail",
                    subtitle = "Strategies, broker profiles & closed trades saved securely to your account.",
                )
            }

            Spacer(Modifier.height(26.dp))

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = SignalCrimson,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }

            Button(
                onClick = ::startInteractiveSignIn,
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalEmerald,
                    contentColor = InkOnSignal,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("google_sign_in_button"),
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        color = InkOnSignal,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text(
                        text = "Continue with Google",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "Paper Demo mode is enabled by default for risk-free strategy testing. API tokens remain encrypted on-device only.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun FeatureRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SlateCard)
            .border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
