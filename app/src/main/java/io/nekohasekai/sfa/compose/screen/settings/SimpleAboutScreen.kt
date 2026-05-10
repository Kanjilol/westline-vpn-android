package io.nekohasekai.sfa.compose.screen.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.SimpleGlassActionButton
import io.nekohasekai.sfa.compose.theme.SimpleGlassCard
import io.nekohasekai.sfa.compose.theme.SimpleGlassIconButton
import io.nekohasekai.sfa.compose.theme.SimplePremiumDefaults
import io.nekohasekai.sfa.compose.theme.SimplePremiumScreenBackground
import io.nekohasekai.sfa.compose.theme.SimplePremiumTheme
import io.nekohasekai.sfa.compose.theme.SimpleSectionEyebrow
import io.nekohasekai.sfa.compose.topbar.OverrideTopBar
import io.nekohasekai.sfa.ktx.launchCustomTab

@Composable
fun SimpleAboutScreen(navController: NavController) {
    SimplePremiumTheme {
        OverrideTopBar {}

        val context = LocalContext.current

        SimplePremiumScreenBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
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
                        Text(
                            text = stringResource(R.string.about),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    SimpleGlassIconButton(
                        modifier = Modifier.padding(start = 12.dp),
                        onClick = { navController.navigateUp() },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.content_description_back),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                SimpleGlassCard(modifier = Modifier.fillMaxWidth()) {
                    SimpleSectionEyebrow(text = stringResource(R.string.simple_about_app_info_title))
                    AboutInfoRow(
                        label = stringResource(R.string.simple_about_version_label),
                        value = BuildConfig.VERSION_NAME,
                    )
                }

                SimpleGlassCard(modifier = Modifier.fillMaxWidth()) {
                    SimpleSectionEyebrow(text = stringResource(R.string.simple_about_contacts_title))
                    SimpleGlassActionButton(
                        text = stringResource(R.string.simple_about_open_website),
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Outlined.Public,
                        onClick = { context.launchCustomTab(WestlineAppInfo.websiteUrl) },
                    )
                    SimpleGlassActionButton(
                        text = stringResource(R.string.simple_about_open_email),
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Outlined.Email,
                        onClick = {
                            val intent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:${WestlineAppInfo.supportEmail}")
                            }
                            context.startActivity(intent)
                        },
                    )
                }

                SimpleGlassCard(modifier = Modifier.fillMaxWidth()) {
                    SimpleSectionEyebrow(text = stringResource(R.string.simple_premium_documents_title))
                    SimpleGlassActionButton(
                        text = stringResource(R.string.simple_access_offer),
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Outlined.Description,
                        onClick = { context.launchCustomTab(WestlineAppInfo.legalUrl("offer.pdf")) },
                    )
                    SimpleGlassActionButton(
                        text = stringResource(R.string.simple_about_privacy_full),
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Outlined.VerifiedUser,
                        onClick = { context.launchCustomTab(WestlineAppInfo.legalUrl("privacy.pdf")) },
                    )
                    SimpleGlassActionButton(
                        text = stringResource(R.string.simple_access_terms),
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Outlined.Info,
                        onClick = { context.launchCustomTab(WestlineAppInfo.legalUrl("terms.pdf")) },
                    )
                    SimpleGlassActionButton(
                        text = stringResource(R.string.simple_about_user_agreement_full),
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Outlined.Info,
                        onClick = { context.launchCustomTab(WestlineAppInfo.legalUrl("user-agreement.pdf")) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutInfoRow(
    label: String,
    value: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SimpleSectionEyebrow(text = label)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
