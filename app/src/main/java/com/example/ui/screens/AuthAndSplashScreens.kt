package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CameraEnhance
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.attemptAutoSignIn
import com.example.data.onGoogleSignInClicked
import com.example.ui.theme.AzureAccent
import com.example.ui.theme.CoralError
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IgIndigo
import com.example.ui.theme.IgOrange
import com.example.ui.theme.IgPink
import com.example.ui.theme.IgPurple
import com.example.ui.theme.LoginCardSurface
import com.example.ui.theme.LoginDarkBg
import com.example.ui.theme.LoginPrimaryBlue
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.SubtleOutline
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onFinished: () -> Unit
) {
    var started by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (started) 1f else 0.85f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "splash_scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 700),
        label = "splash_alpha"
    )

    LaunchedEffect(Unit) {
        started = true
        delay(1600L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF15203A), ObsidianBg)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .scale(scale)
                .alpha(alpha)
                .padding(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(108.dp)
                    .shadow(
                        elevation = 24.dp,
                        shape = RoundedCornerShape(30.dp),
                        ambientColor = ElectricCyan,
                        spotColor = NeonMagenta
                    )
                    .background(
                        brush = Brush.linearGradient(
                            listOf(ElectricCyan, AzureAccent, NeonMagenta)
                        ),
                        shape = RoundedCornerShape(30.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraEnhance,
                    contentDescription = stringResource(R.string.app_name),
                    tint = Color.White,
                    modifier = Modifier.size(54.dp)
                )
            }
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.tagline_creative_hub),
                style = MaterialTheme.typography.labelLarge,
                color = ElectricCyan
            )
        }
    }
}

private enum class AuthLanguage(val label: String) {
    ENGLISH("English (US)"),
    HINGLISH("Hinglish"),
    HINDI("Hindi")
}

private data class LocalizedAuthCopy(
    val subtitle: String,
    val featureMedia: String,
    val featureSafety: String,
    val googleSignInCta: String,
    val providerNote: String
)

private fun AuthLanguage.copyStrings(): LocalizedAuthCopy = when (this) {
    AuthLanguage.ENGLISH -> LocalizedAuthCopy(
        subtitle = "Sign in to explore Reels, 24h Stories, and creator chats",
        featureMedia = "Share vertical Reels, 24h Stories & photo Posts",
        featureSafety = "AI-assisted community safety & private 1-on-1 chat",
        googleSignInCta = "Continue with Google",
        providerNote = "Secured with Google Sign-In. Email/Password or Phone OTP providers can also be enabled in the Firebase Console."
    )
    AuthLanguage.HINGLISH -> LocalizedAuthCopy(
        subtitle = "Reels, 24h Stories aur creator chats ke liye sign in karein",
        featureMedia = "Vertical Reels, 24h Stories aur photo Posts share karein",
        featureSafety = "AI community safety aur private 1-on-1 chat ke saath",
        googleSignInCta = "Google se Continue karein",
        providerNote = "Google Sign-In se surakshit login. Email/Password ya Phone OTP ke liye Firebase Console mein provider enable karein."
    )
    AuthLanguage.HINDI -> LocalizedAuthCopy(
        subtitle = "रील्स, 24 घंटे की स्टोरी और क्रिएटर चैट के लिए साइन इन करें",
        featureMedia = "वर्टिकल रील्स, 24h स्टोरी और फ़ोटो पोस्ट साझा करें",
        featureSafety = "AI समुदाय सुरक्षा और निजी 1-ऑन-1 चैट के साथ",
        googleSignInCta = "Google से जारी रखें",
        providerNote = "Google Sign-In से सुरक्षित। ईमेल/पासवर्ड या फ़ोन OTP के लिए Firebase Console में प्रदाता सक्रिय करें।"
    )
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var selectedLanguage by remember { mutableStateOf(AuthLanguage.ENGLISH) }
    var languageMenuExpanded by remember { mutableStateOf(false) }

    val copy = remember(selectedLanguage) { selectedLanguage.copyStrings() }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LoginDarkBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = { languageMenuExpanded = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("language_selector_button")
                ) {
                    Text(
                        text = selectedLanguage.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftSlate
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Select language",
                        tint = SoftSlate,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = languageMenuExpanded,
                    onDismissRequest = { languageMenuExpanded = false },
                    containerColor = LoginCardSurface
                ) {
                    AuthLanguage.entries.forEach { lang ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = lang.label,
                                    color = CrispWhite,
                                    fontWeight = if (lang == selectedLanguage) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            trailingIcon = if (lang == selectedLanguage) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = LoginPrimaryBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                null
                            },
                            onClick = {
                                selectedLanguage = lang
                                languageMenuExpanded = false
                            },
                            modifier = Modifier.testTag("language_option_${lang.name.lowercase()}")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f, fill = true))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(74.dp)
                        .shadow(
                            elevation = 18.dp,
                            shape = RoundedCornerShape(20.dp),
                            ambientColor = IgPink,
                            spotColor = IgIndigo
                        )
                        .background(
                            brush = Brush.linearGradient(
                                listOf(IgOrange, IgPink, IgPurple, IgIndigo)
                            ),
                            shape = RoundedCornerShape(20.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = stringResource(R.string.app_name),
                        tint = CrispWhite,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = CrispWhite,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = copy.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoftSlate,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                Surface(
                    color = LoginCardSurface,
                    border = BorderStroke(1.dp, SubtleOutline),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        FeatureRow(
                            icon = Icons.Rounded.AutoAwesome,
                            text = copy.featureMedia
                        )
                        FeatureRow(
                            icon = Icons.Rounded.Shield,
                            text = copy.featureSafety
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        color = CoralError.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = CoralError,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        errorMessage = null
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isLoading = false
                            }
                        )
                    },
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LoginPrimaryBlue,
                        contentColor = CrispWhite,
                        disabledContainerColor = LoginPrimaryBlue.copy(alpha = 0.6f),
                        disabledContentColor = CrispWhite
                    ),
                    shape = RoundedCornerShape(25.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("google_sign_in_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = CrispWhite,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Text(
                            text = copy.googleSignInCta,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = copy.providerNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftSlate.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            Spacer(modifier = Modifier.weight(1f, fill = true))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AllInclusive,
                    contentDescription = null,
                    tint = CrispWhite.copy(alpha = 0.75f),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.labelLarge,
                    color = CrispWhite.copy(alpha = 0.75f),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun FeatureRow(
    icon: ImageVector,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = IgPink,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = SoftSlate
        )
    }
}
