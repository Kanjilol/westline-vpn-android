package io.nekohasekai.sfa.compose.screen.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.component.PromoCodeDialog
import io.nekohasekai.sfa.compose.theme.SimpleGlassCard
import io.nekohasekai.sfa.compose.theme.SimpleGlassIconButton
import io.nekohasekai.sfa.compose.theme.SimpleGlassTextField
import io.nekohasekai.sfa.compose.theme.SimplePremiumDefaults
import io.nekohasekai.sfa.compose.theme.SimplePremiumPrimaryButton
import io.nekohasekai.sfa.compose.theme.SimplePremiumScreenBackground
import io.nekohasekai.sfa.compose.theme.SimplePremiumTheme
import io.nekohasekai.sfa.compose.theme.SimpleSectionEyebrow
import io.nekohasekai.sfa.compose.topbar.OverrideTopBar
import io.nekohasekai.sfa.provisioning.ProvisioningRestoreUseCase
import io.nekohasekai.sfa.provisioning.ProvisioningSnapshot
import io.nekohasekai.sfa.provisioning.ProvisioningState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.res.stringResource

@Composable
fun RestoreOnlyDashboardScreen(
    uiState: DashboardUiState,
    onOpenSettings: () -> Unit,
    onRestoreCompleted: (ProvisioningSnapshot) -> Unit,
    onRestoreDiscountPromoChanged: (String) -> Unit,
    onApplyRestoreDiscountPromo: () -> Unit,
    onSkipRestoreDiscountPromo: () -> Unit,
) {
    SimplePremiumTheme {
        OverrideTopBar {}

        val scope = rememberCoroutineScope()
        var recoveryCodeInput by rememberSaveable { mutableStateOf("") }
        var restoreErrorMessage by remember { mutableStateOf<String?>(null) }
        var restoreInProgress by remember { mutableStateOf(false) }
        val waitingForDashboard =
            (uiState.provisioningState == ProvisioningState.TrialActive || uiState.provisioningState == ProvisioningState.PaidActive) &&
                uiState.selectedProfileId == -1L

        val visibleRestoreError = restoreErrorMessage ?: if (uiState.provisioningState == ProvisioningState.Error) {
            uiState.provisioningErrorMessage
        } else {
            null
        }

        SimplePremiumScreenBackground {
            if (uiState.showRestoreDiscountPromoDialog) {
                PromoCodeDialog(
                    code = uiState.restoreDiscountPromoCodeInput,
                    onCodeChanged = onRestoreDiscountPromoChanged,
                    onApply = onApplyRestoreDiscountPromo,
                    onSkip = onSkipRestoreDiscountPromo,
                    onDismiss = onSkipRestoreDiscountPromo,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        SimpleSectionEyebrow(text = stringResource(R.string.restore_only_dashboard_title))
                        Text(
                            text = stringResource(R.string.simple_auto_access_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    SimpleGlassIconButton(
                        modifier = Modifier.padding(start = 12.dp),
                        onClick = onOpenSettings,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.title_settings),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                SimpleGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    active = restoreInProgress || waitingForDashboard,
                    shape = RoundedCornerShape(30.dp),
                ) {
                    SimpleSectionEyebrow(text = stringResource(R.string.simple_restore_access_title))
                    if (waitingForDashboard) {
                        Text(
                            text = stringResource(R.string.restore_only_access_restored),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(R.string.restore_only_opening_main_screen),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SimplePremiumDefaults.TextMuted,
                        )
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(24.dp)
                                .align(Alignment.CenterHorizontally),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.restore_only_dashboard_description),
                            style = MaterialTheme.typography.bodyLarge,
                            color = SimplePremiumDefaults.TextMuted,
                        )
                        SimpleGlassTextField(
                            value = recoveryCodeInput,
                            onValueChange = { recoveryCodeInput = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.simple_recovery_code_title)) },
                            placeholder = { Text(stringResource(R.string.simple_premium_restore_placeholder)) },
                        )
                        if (!visibleRestoreError.isNullOrBlank()) {
                            Text(
                                text = visibleRestoreError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        SimplePremiumPrimaryButton(
                            text = stringResource(R.string.simple_action_restore_access),
                            modifier = Modifier.fillMaxWidth(),
                            enabled = recoveryCodeInput.isNotBlank() && !restoreInProgress,
                            onClick = {
                                scope.launch {
                                    restoreInProgress = true
                                    restoreErrorMessage = null
                                    val result = withContext(Dispatchers.IO) {
                                        ProvisioningRestoreUseCase.restore(recoveryCodeInput)
                                    }
                                    restoreInProgress = false
                                    if (result.isSuccess) {
                                        recoveryCodeInput = ""
                                        restoreErrorMessage = null
                                        onRestoreCompleted(result.snapshot)
                                    } else {
                                        restoreErrorMessage = result.errorMessage
                                    }
                                }
                            },
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}
