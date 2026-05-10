package io.nekohasekai.sfa.compose.screen.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.SimpleGlassActionButton
import io.nekohasekai.sfa.compose.theme.SimpleGlassCard
import io.nekohasekai.sfa.compose.theme.SimpleGlassIconButton
import io.nekohasekai.sfa.compose.theme.SimpleGlassTextField
import io.nekohasekai.sfa.compose.theme.SimplePremiumDefaults
import io.nekohasekai.sfa.compose.theme.SimplePremiumPrimaryButton
import io.nekohasekai.sfa.compose.theme.SimplePremiumScreenBackground
import io.nekohasekai.sfa.compose.theme.SimplePremiumTheme
import io.nekohasekai.sfa.compose.theme.SimpleSectionEyebrow
import io.nekohasekai.sfa.compose.theme.SimpleStatusPill
import io.nekohasekai.sfa.compose.topbar.OverrideTopBar
import io.nekohasekai.sfa.provisioning.FamilyOwnerSummary
import io.nekohasekai.sfa.provisioning.FamilyRole
import io.nekohasekai.sfa.ktx.clipboardText
import io.nekohasekai.sfa.provisioning.FamilyMemberSummary
import io.nekohasekai.sfa.provisioning.FamilyStatusResponse
import io.nekohasekai.sfa.provisioning.ProvisioningRepository
import io.nekohasekai.sfa.provisioning.RemoteSubscriptionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@Composable
fun FamilyAccessScreen(
    navController: NavController,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dateFormatter = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    var familyStatus by remember { mutableStateOf<FamilyStatusResponse?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var joinCode by rememberSaveable { mutableStateOf("") }
    var renameMember by remember { mutableStateOf<FamilyMemberSummary?>(null) }
    var renameText by rememberSaveable { mutableStateOf("") }
    var kickMember by remember { mutableStateOf<FamilyMemberSummary?>(null) }
    var rotateKeyRequested by remember { mutableStateOf(false) }
    val accessState = resolveFamilyAccessState(familyStatus)

    fun loadFamilyStatus() {
        scope.launch {
            isLoading = true
            errorMessage = null
            val result = withContext(Dispatchers.IO) {
                runCatching { ProvisioningRepository.familyStatus() }
            }
            result.onSuccess { familyStatus = it }
                .onFailure { error ->
                    errorMessage = ProvisioningRepository.userFacingErrorMessage(
                        error,
                        ProvisioningRepository.ErrorContext.Refresh,
                    )
                }
            isLoading = false
        }
    }

    fun runFamilyAction(block: suspend () -> FamilyStatusResponse?) {
        scope.launch {
            isBusy = true
            errorMessage = null
            val result = withContext(Dispatchers.IO) { runCatching { block() } }
            result.onSuccess { updatedStatus ->
                if (updatedStatus != null) {
                    familyStatus = updatedStatus
                }
            }.onFailure { error ->
                    errorMessage = ProvisioningRepository.userFacingErrorMessage(
                        error,
                        ProvisioningRepository.ErrorContext.Restore,
                    )
                }
            isBusy = false
        }
    }

    LaunchedEffect(Unit) {
        loadFamilyStatus()
    }

    SimplePremiumTheme {
        OverrideTopBar {}
        SimplePremiumScreenBackground(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.simple_family_access_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    SimpleGlassIconButton(
                        modifier = Modifier.padding(start = 12.dp),
                        onClick = { navController.navigateUp() },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                if (isLoading) {
                    LoadingFamilyCard()
                } else {
                    if (accessState.mode == FamilyAccessMode.Member && familyStatus != null) {
                        MemberFamilyCard(
                            status = familyStatus!!,
                            dateFormatter = dateFormatter,
                            isBusy = isBusy,
                            onLeave = {
                                runFamilyAction {
                                    ProvisioningRepository.leaveFamily()
                                }
                            },
                        )
                    }
                    if (accessState.mode == FamilyAccessMode.Owner) {
                        OwnerFamilyCard(
                            status = familyStatus,
                            dateFormatter = dateFormatter,
                            isBusy = isBusy,
                            onCopyCode = { code ->
                                clipboardText = code
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.simple_family_key_copied),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                            onRename = { member ->
                                renameMember = member
                                renameText = member.displayName
                            },
                            onKick = { member -> kickMember = member },
                            onRotateKey = { rotateKeyRequested = true },
                        )
                    }
                    if (familyStatus != null && shouldShowFamilyJoinCard(accessState)) {
                        JoinFamilyCard(
                            joinCode = joinCode,
                            onJoinCodeChange = { joinCode = it },
                            isBusy = isBusy,
                            onJoin = {
                                val submittedCode = joinCode
                                joinCode = ""
                                runFamilyAction {
                                    if (!ProvisioningRepository.hasActiveSession()) {
                                        ProvisioningRepository.bootstrap()
                                    }
                                    ProvisioningRepository.joinFamily(submittedCode)
                                    ProvisioningRepository.familyStatus()
                                }
                            },
                        )
                    }
                }

                SimpleGlassActionButton(
                    text = stringResource(R.string.simple_family_refresh),
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isLoading && !isBusy,
                    icon = Icons.Outlined.Refresh,
                    onClick = { loadFamilyStatus() },
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    errorMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { errorMessage = null },
            title = { Text(stringResource(R.string.simple_family_error_title)) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { errorMessage = null }) {
                    Text(stringResource(R.string.ok))
                }
            },
        )
    }

    renameMember?.let { member ->
        AlertDialog(
            onDismissRequest = { renameMember = null },
            title = { Text(stringResource(R.string.simple_family_rename)) },
            text = {
                SimpleGlassTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.simple_family_name_label)) },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val memberId = member.memberId
                        val newName = renameText
                        renameMember = null
                        runFamilyAction {
                            ProvisioningRepository.setFamilyMemberDisplayName(memberId, newName)
                        }
                    },
                ) {
                    Text(stringResource(R.string.simple_family_save_name))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameMember = null }) {
                    Text(stringResource(R.string.simple_family_cancel))
                }
            },
        )
    }

    kickMember?.let { member ->
        AlertDialog(
            onDismissRequest = { kickMember = null },
            title = { Text(stringResource(R.string.simple_family_kick_title)) },
            text = { Text(member.displayName) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val memberId = member.memberId
                        kickMember = null
                        runFamilyAction {
                            ProvisioningRepository.kickFamilyMember(memberId)
                        }
                    },
                ) {
                    Text(stringResource(R.string.simple_family_kick_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { kickMember = null }) {
                    Text(stringResource(R.string.simple_family_cancel))
                }
            },
        )
    }

    if (rotateKeyRequested) {
        AlertDialog(
            onDismissRequest = { rotateKeyRequested = false },
            title = { Text(stringResource(R.string.simple_family_rotate_key_title)) },
            text = { Text(stringResource(R.string.simple_family_rotate_key_description)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        rotateKeyRequested = false
                        runFamilyAction {
                            ProvisioningRepository.rotateFamilyAccessKey()
                        }
                    },
                ) {
                    Text(stringResource(R.string.simple_family_rotate_key_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { rotateKeyRequested = false }) {
                    Text(stringResource(R.string.simple_family_cancel))
                }
            },
        )
    }
}

@Composable
private fun LoadingFamilyCard() {
    SimpleGlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = SimplePremiumDefaults.Emerald,
                strokeWidth = 2.dp,
            )
            Text(
                text = stringResource(R.string.simple_family_loading),
                style = MaterialTheme.typography.bodyLarge,
                color = SimplePremiumDefaults.TextMuted,
            )
        }
    }
}

@Composable
private fun OwnerFamilyCard(
    status: FamilyStatusResponse?,
    dateFormatter: DateFormat,
    isBusy: Boolean,
    onCopyCode: (String) -> Unit,
    onRename: (FamilyMemberSummary) -> Unit,
    onKick: (FamilyMemberSummary) -> Unit,
    onRotateKey: () -> Unit,
) {
    SimpleGlassCard(modifier = Modifier.fillMaxWidth()) {
        val familyAccessCode = status?.familyAccessCode ?: status?.accessCode
        SimpleSectionEyebrow(text = stringResource(R.string.simple_family_owner_title))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(
                    R.string.simple_family_slots,
                    status?.memberSlotsUsed ?: 0,
                    status?.memberSlots ?: 0,
                ),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            SimpleStatusPill(
                text = familyStatusText(status?.subscriptionStatus),
                active = status?.subscriptionStatus == RemoteSubscriptionStatus.ACTIVE,
            )
        }
        familyAccessCode?.let { accessCode ->
            Text(
                text = stringResource(R.string.simple_family_owner_key),
                style = MaterialTheme.typography.bodyMedium,
                color = SimplePremiumDefaults.TextMuted,
            )
            Text(
                text = accessCode,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            SimpleGlassActionButton(
                text = stringResource(R.string.simple_family_copy_key),
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Outlined.ContentCopy,
                onClick = { onCopyCode(accessCode) },
            )
            SimpleGlassActionButton(
                text = stringResource(R.string.simple_family_rotate_key),
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Outlined.Refresh,
                enabled = !isBusy,
                onClick = onRotateKey,
            )
        }
    }

    SimpleGlassCard(modifier = Modifier.fillMaxWidth()) {
        SimpleSectionEyebrow(text = stringResource(R.string.simple_family_owner_title))
        val members = status?.members.orEmpty()
        if (members.isEmpty()) {
            Text(
                text = stringResource(R.string.simple_family_no_members),
                style = MaterialTheme.typography.bodyMedium,
                color = SimplePremiumDefaults.TextMuted,
            )
        } else {
            members.forEach { member ->
                FamilyMemberRow(
                    member = member,
                    dateFormatter = dateFormatter,
                    isBusy = isBusy,
                    onRename = { onRename(member) },
                    onKick = { onKick(member) },
                )
            }
        }
    }
}

@Composable
private fun JoinFamilyCard(
    joinCode: String,
    onJoinCodeChange: (String) -> Unit,
    isBusy: Boolean,
    onJoin: () -> Unit,
) {
    SimpleGlassCard(modifier = Modifier.fillMaxWidth()) {
        SimpleSectionEyebrow(text = stringResource(R.string.simple_family_join_title))
        Text(
            text = stringResource(R.string.simple_family_join_description),
            style = MaterialTheme.typography.bodyMedium,
            color = SimplePremiumDefaults.TextMuted,
        )
        SimpleGlassTextField(
            value = joinCode,
            onValueChange = onJoinCodeChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.simple_family_join_placeholder)) },
            enabled = !isBusy,
        )
        SimplePremiumPrimaryButton(
            text = stringResource(R.string.simple_family_join_action),
            modifier = Modifier.fillMaxWidth(),
            enabled = !isBusy && joinCode.isNotBlank(),
            onClick = onJoin,
        )
    }
}

@Composable
private fun MemberFamilyCard(
    status: FamilyStatusResponse,
    dateFormatter: DateFormat,
    isBusy: Boolean,
    onLeave: () -> Unit,
) {
    SimpleGlassCard(modifier = Modifier.fillMaxWidth()) {
        SimpleSectionEyebrow(text = stringResource(R.string.simple_family_member_title))
        Text(
            text = stringResource(
                R.string.simple_family_member_owner,
                status.owner?.displayName.orEmpty(),
            ),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
        SimpleStatusPill(
            text = familyStatusText(status.subscriptionStatus),
            active = status.subscriptionStatus == RemoteSubscriptionStatus.ACTIVE,
        )
        val until = status.paidUntil ?: status.trialEndsAt
        if (until != null) {
            Text(
                text = dateFormatter.format(Date(until)),
                style = MaterialTheme.typography.bodyMedium,
                color = SimplePremiumDefaults.TextMuted,
            )
        }
        if (status.subscriptionStatus != RemoteSubscriptionStatus.ACTIVE) {
            Text(
                text = stringResource(R.string.simple_family_member_payment_blocked),
                style = MaterialTheme.typography.bodyMedium,
                color = SimplePremiumDefaults.TextMuted,
            )
        }
        SimpleGlassActionButton(
            text = stringResource(R.string.simple_family_leave_action),
            modifier = Modifier.fillMaxWidth(),
            enabled = !isBusy,
            icon = Icons.AutoMirrored.Outlined.Logout,
            onClick = onLeave,
        )
    }
}

@Composable
private fun FamilyMemberRow(
    member: FamilyMemberSummary,
    dateFormatter: DateFormat,
    isBusy: Boolean,
    onRename: () -> Unit,
    onKick: () -> Unit,
) {
    SimpleGlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = member.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOf(
                        member.deviceName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.simple_family_unknown_device),
                        dateFormatter.format(Date(member.joinedAt)),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = SimplePremiumDefaults.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SimpleGlassIconButton(
                    onClick = { if (!isBusy) onRename() },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.simple_family_rename),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
                SimpleGlassIconButton(
                    onClick = { if (!isBusy) onKick() },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PersonRemove,
                        contentDescription = stringResource(R.string.simple_family_kick),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun familyStatusText(status: RemoteSubscriptionStatus?): String =
    when (status) {
        RemoteSubscriptionStatus.ACTIVE -> stringResource(R.string.simple_family_status_active)
        RemoteSubscriptionStatus.TRIALING -> stringResource(R.string.simple_family_status_trial)
        RemoteSubscriptionStatus.EXPIRED,
        RemoteSubscriptionStatus.PAYMENT_REQUIRED,
        null,
        -> stringResource(R.string.simple_family_status_payment_required)
    }

@Preview(
    name = "FamilyAccessMemberPreview",
    showBackground = true,
    backgroundColor = 0xFF05070D,
    widthDp = 390,
    heightDp = 760,
)
@Composable
private fun FamilyAccessMemberPreview() {
    val previewStatus = FamilyStatusResponse(
        role = FamilyRole.MEMBER,
        canPay = false,
        owner = FamilyOwnerSummary(
            accountId = "owner-preview",
            displayName = "Виталик",
            subscriptionStatus = RemoteSubscriptionStatus.ACTIVE,
            paidUntil = 1_795_651_200_000L,
        ),
        subscriptionStatus = RemoteSubscriptionStatus.ACTIVE,
        paidUntil = 1_795_651_200_000L,
    )
    SimplePremiumTheme {
        SimplePremiumScreenBackground(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(R.string.simple_family_access_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                MemberFamilyCard(
                    status = previewStatus,
                    dateFormatter = DateFormat.getDateInstance(DateFormat.MEDIUM),
                    isBusy = false,
                    onLeave = {},
                )
            }
        }
    }
}
