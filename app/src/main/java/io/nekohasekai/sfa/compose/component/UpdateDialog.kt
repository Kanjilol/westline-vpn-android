package io.nekohasekai.sfa.compose.component

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.jeziellago.compose.markdowntext.MarkdownText
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.SimpleGlassActionButton
import io.nekohasekai.sfa.compose.theme.SimpleGlassCard
import io.nekohasekai.sfa.compose.theme.SimplePremiumDefaults
import io.nekohasekai.sfa.compose.theme.SimplePremiumPrimaryButton
import io.nekohasekai.sfa.compose.theme.SimplePremiumScreenBackground
import io.nekohasekai.sfa.compose.theme.SimplePremiumTheme
import io.nekohasekai.sfa.compose.theme.SimpleSectionEyebrow
import io.nekohasekai.sfa.compose.theme.SimpleStatusPill
import io.nekohasekai.sfa.update.UpdateInfo
import io.nekohasekai.sfa.update.UpdateState
import kotlin.math.roundToInt
import org.kodein.emoji.Emoji
import org.kodein.emoji.EmojiTemplateCatalog
import org.kodein.emoji.all

@Composable
fun UpdateAvailableDialog(
    updateInfo: UpdateInfo,
    onDismiss: () -> Unit,
    onInstall: () -> Unit,
) {
    val emojiCatalog = remember { EmojiTemplateCatalog(Emoji.all()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false,
        ),
    ) {
        SimplePremiumTheme {
            Surface(color = androidx.compose.ui.graphics.Color.Transparent) {
                SimpleGlassCard(
                    modifier = Modifier
                        .fillMaxWidth(0.94f),
                    shape = RoundedCornerShape(32.dp),
                    contentPadding = PaddingValues(24.dp),
                    active = true,
                    containerColor = SimplePremiumDefaults.GlassSurfaceRaised.copy(alpha = 0.97f),
                ) {
                    SimpleSectionEyebrow(text = stringResource(R.string.update_dialog_eyebrow))
                    Text(
                        text = stringResource(R.string.update_available_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                    SimpleStatusPill(
                        text = stringResource(R.string.update_available_version_label, updateInfo.versionName),
                    )

                    if (!updateInfo.releaseNotes.isNullOrBlank()) {
                        val processedNotes = remember(updateInfo.releaseNotes) {
                            emojiCatalog.replaceShortcodes(updateInfo.releaseNotes)
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MarkdownText(
                                markdown = processedNotes,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SimpleGlassActionButton(
                            text = stringResource(R.string.update_later_action),
                            modifier = Modifier.weight(1f),
                            onClick = onDismiss,
                        )
                        SimplePremiumPrimaryButton(
                            text = stringResource(R.string.install_update),
                            modifier = Modifier.weight(1.18f),
                            onClick = onInstall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun UpdateInstallDialog(
    updateInfo: UpdateInfo,
    installStatus: UpdateState.InstallStatus,
    downloadedBytes: Long,
    totalBytes: Long,
    onErrorDismiss: () -> Unit,
) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        SimplePremiumTheme {
            Surface(color = androidx.compose.ui.graphics.Color.Transparent) {
                SimpleGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    shape = RoundedCornerShape(32.dp),
                    contentPadding = PaddingValues(24.dp),
                    active = true,
                ) {
                    SimpleSectionEyebrow(text = stringResource(R.string.update_dialog_eyebrow))
                    Text(
                        text = stringResource(R.string.update_download_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.update_available_version_label, updateInfo.versionName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    when (installStatus) {
                        UpdateState.InstallStatus.Downloading -> {
                            val progress = if (totalBytes > 0L) {
                                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else {
                                null
                            }
                            if (progress != null) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = SimplePremiumDefaults.Emerald,
                                    trackColor = SimplePremiumDefaults.GlassSurfaceHighlight,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.update_download_percent,
                                        (progress * 100f).roundToInt(),
                                    ),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = SimplePremiumDefaults.Emerald,
                                    trackColor = SimplePremiumDefaults.GlassSurfaceHighlight,
                                )
                            }
                            Text(
                                text = if (totalBytes > 0L) {
                                    stringResource(
                                        R.string.update_download_progress,
                                        Formatter.formatFileSize(context, downloadedBytes),
                                        Formatter.formatFileSize(context, totalBytes),
                                    )
                                } else {
                                    stringResource(
                                        R.string.update_download_progress_unknown,
                                        Formatter.formatFileSize(context, downloadedBytes),
                                    )
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = stringResource(R.string.update_install_prompt_note),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        UpdateState.InstallStatus.LaunchingInstaller -> {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = SimplePremiumDefaults.Emerald)
                            }
                            Text(
                                text = stringResource(R.string.update_preparing_install),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = stringResource(R.string.update_install_prompt_note),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        is UpdateState.InstallStatus.Failed -> {
                            Text(
                                text = stringResource(R.string.update_download_failed_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = installStatus.error,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            SimplePremiumPrimaryButton(
                                text = stringResource(R.string.close),
                                modifier = Modifier.fillMaxWidth(),
                                onClick = onErrorDismiss,
                            )
                        }

                        else -> Unit
                    }
                }
            }
        }
    }
}

@Preview(
    showBackground = true,
    backgroundColor = 0xFF080A0F,
    widthDp = 430,
    heightDp = 820,
    locale = "ru-rRU",
)
@Composable
private fun UpdateAvailableDialogPreview() {
    SimplePremiumTheme {
        SimplePremiumScreenBackground {
            UpdateAvailableDialog(
                updateInfo = UpdateInfo(
                    versionCode = 653,
                    versionName = "1.15.3-alpha",
                    downloadUrl = "https://api.westlinevpn.ru/download/android",
                    releaseUrl = "https://api.westlinevpn.ru/install",
                    releaseNotes = """
                        Новая тестовая сборка.

                        - приложение стало стабильнее;
                        - улучшена работа VPN в фоне;
                        - продолжается подготовка Telegram-бота;
                        - интерфейс и общая логика постепенно становятся удобнее.
                    """.trimIndent(),
                    isPrerelease = true,
                    fileSize = 28_100_000,
                ),
                onDismiss = {},
                onInstall = {},
            )
        }
    }
}

@Preview(
    showBackground = true,
    backgroundColor = 0xFF080A0F,
    widthDp = 430,
    heightDp = 820,
    locale = "ru-rRU",
)
@Composable
private fun UpdateInstallDialogPreview() {
    SimplePremiumTheme {
        SimplePremiumScreenBackground {
            UpdateInstallDialog(
                updateInfo = UpdateInfo(
                    versionCode = 653,
                    versionName = "1.15.3-alpha",
                    downloadUrl = "https://api.westlinevpn.ru/download/android",
                    releaseUrl = "https://api.westlinevpn.ru/install",
                    releaseNotes = null,
                    isPrerelease = true,
                    fileSize = 28_100_000,
                ),
                installStatus = UpdateState.InstallStatus.Downloading,
                downloadedBytes = 12_645_000,
                totalBytes = 28_100_000,
                onErrorDismiss = {},
            )
        }
    }
}
