package com.tahmidx.vpn.ui.update

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tahmidx.vpn.BuildConfig
import com.tahmidx.vpn.ui.components.glassBorderBrush
import com.tahmidx.vpn.ui.components.glassDialogColor
import com.tahmidx.vpn.ui.components.glassShadowColor
import com.tahmidx.vpn.ui.theme.LocalRewireAccent
import com.tahmidx.vpn.ui.theme.TahmidxSpacing

/** Minimal local build-status dialog; no remote update service is contacted. */
@Composable
fun UpdateDialog(
    state: UpdateUiState,
    onDismiss: () -> Unit,
) {
    if (state is UpdateUiState.Hidden) return
    val accent = LocalRewireAccent.current
    val shape = RoundedCornerShape(28.dp)
    val border = glassBorderBrush()
    val shadow = glassShadowColor()
    Dialog(
        onDismissRequest = { if (state !is UpdateUiState.Checking) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Box(
                modifier = Modifier
                    .padding(TahmidxSpacing.lg)
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .shadow(
                        elevation = 18.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = shadow,
                        spotColor = shadow,
                    )
                    .clip(shape)
                    .background(glassDialogColor(), shape)
                    .border(BorderStroke(1.dp, border), shape),
            ) {
                Column(
                    modifier = Modifier.padding(TahmidxSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(TahmidxSpacing.md),
                ) {
                    Text(
                        text = when (state) {
                            UpdateUiState.Checking -> "Checking build"
                            UpdateUiState.UpToDate -> "Open-source edition"
                            is UpdateUiState.Failed -> "Build status"
                            UpdateUiState.Hidden -> ""
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )

                    when (state) {
                        UpdateUiState.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = accent.content,
                            )
                            Spacer(Modifier.width(TahmidxSpacing.sm))
                            Text(
                                text = "Reading installed version…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        UpdateUiState.UpToDate -> Column(
                            verticalArrangement = Arrangement.spacedBy(TahmidxSpacing.xs),
                        ) {
                            Text(
                                text = "Installed version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.titleSmall,
                                color = accent.content,
                            )
                            Text(
                                text = "This open-source edition does not use a remote update service. " +
                                    "Install newer releases from the distribution source you chose, " +
                                    "for example the project's GitHub releases.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        is UpdateUiState.Failed -> Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )

                        UpdateUiState.Hidden -> Unit
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (state !is UpdateUiState.Checking) {
                            TextButton(onClick = onDismiss) { Text("Close") }
                        }
                    }
                }
            }
        }
    }
}
