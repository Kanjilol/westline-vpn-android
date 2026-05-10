package io.nekohasekai.sfa.compose.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.SimpleGlassActionButton
import io.nekohasekai.sfa.compose.theme.SimpleGlassCard
import io.nekohasekai.sfa.compose.theme.SimpleGlassTextField
import io.nekohasekai.sfa.compose.theme.SimplePremiumDefaults
import io.nekohasekai.sfa.compose.theme.SimplePremiumPrimaryButton

@Composable
fun PromoCodeDialog(
    code: String,
    onCodeChanged: (String) -> Unit,
    onApply: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
    isLoading: Boolean = false,
) {
    Dialog(onDismissRequest = onDismiss) {
        SimpleGlassCard(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            shape = RoundedCornerShape(30.dp),
            active = true,
        ) {
            Text(
                text = stringResource(R.string.promo_dialog_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
            )
            SimpleGlassTextField(
                value = code,
                onValueChange = onCodeChanged,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading,
                label = { Text(stringResource(R.string.promo_code_label)) },
                placeholder = { Text(stringResource(R.string.promo_code_placeholder)) },
            )
            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SimpleGlassActionButton(
                    text = stringResource(R.string.promo_skip),
                    modifier = Modifier.weight(1f),
                    enabled = !isLoading,
                    onClick = onSkip,
                )
                SimplePremiumPrimaryButton(
                    text = stringResource(R.string.promo_apply),
                    modifier = Modifier.weight(1f),
                    enabled = code.isNotBlank() && !isLoading,
                    onClick = onApply,
                    leading = if (isLoading) {
                        {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = SimplePremiumDefaults.Background,
                            )
                            Box(modifier = Modifier.size(8.dp))
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
}
