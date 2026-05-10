package io.nekohasekai.sfa.provisioning

import io.nekohasekai.sfa.BuildConfig
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

sealed class ProvisioningBackendException(
    open val statusCode: Int,
    message: String,
) : Exception(message)

class ProvisioningUnauthorizedException(
    message: String,
) : ProvisioningBackendException(HttpURLConnection.HTTP_UNAUTHORIZED, message)

class ProvisioningForbiddenException(
    message: String,
) : ProvisioningBackendException(HttpURLConnection.HTTP_FORBIDDEN, message)

class ProvisioningHttpException(
    override val statusCode: Int,
    message: String,
) : ProvisioningBackendException(statusCode, message)

class ProvisioningBackendClient(
    private val baseUrl: String = BuildConfig.PROVISIONING_BASE_URL,
) {
    private companion object {
        const val DEFAULT_TIMEOUT_MILLIS = 15_000
        const val CHECKOUT_READ_TIMEOUT_MILLIS = 35_000
    }

    private val json = Json {
        ignoreUnknownKeys = true
    }

    fun isConfigured(): Boolean = baseUrl.isNotBlank()

    suspend fun bootstrap(request: BootstrapRequest): BootstrapResponse =
        parseBootstrapResponse(
            requestRaw(
                method = "POST",
                url = "$baseUrl/v1/mobile/bootstrap",
                body = buildBootstrapPayload(request),
            ),
        )

    suspend fun restore(request: RestoreRequest): BootstrapResponse =
        parseBootstrapResponse(
            requestRaw(
                method = "POST",
                url = "$baseUrl/v1/mobile/restore",
                body = buildRestorePayload(request),
            ),
        )

    suspend fun subscriptionStatus(sessionToken: String): SubscriptionStatusResponse =
        parseSubscriptionStatusResponse(
            requestRaw(
                method = "POST",
                url = "$baseUrl/v1/mobile/subscription/status",
                body = "{}",
                bearerToken = sessionToken,
            ),
        )

    suspend fun familyStatus(sessionToken: String): FamilyStatusResponse =
        parseFamilyStatusResponse(
            requestRaw(
                method = "GET",
                url = "$baseUrl/v1/mobile/family/status",
                bearerToken = sessionToken,
            ),
        )

    suspend fun joinFamily(sessionToken: String, request: FamilyJoinRequest): BootstrapResponse =
        parseBootstrapResponse(
            requestRaw(
                method = "POST",
                url = "$baseUrl/v1/mobile/family/join",
                body = buildFamilyJoinPayload(request),
                bearerToken = sessionToken,
            ),
        )

    suspend fun leaveFamily(sessionToken: String): FamilyStatusResponse =
        parseFamilyStatusResponse(
            requestRaw(
                method = "POST",
                url = "$baseUrl/v1/mobile/family/leave",
                body = "{}",
                bearerToken = sessionToken,
            ),
        )

    suspend fun rotateFamilyAccessKey(sessionToken: String): FamilyStatusResponse =
        parseFamilyStatusResponse(
            requestRaw(
                method = "POST",
                url = "$baseUrl/v1/mobile/family/key/rotate",
                body = "{}",
                bearerToken = sessionToken,
            ),
        )

    suspend fun setFamilyMemberDisplayName(
        sessionToken: String,
        memberId: String,
        request: FamilySetDisplayNameRequest,
    ): FamilyStatusResponse =
        parseFamilyStatusResponse(
            requestRaw(
                method = "POST",
                url = "$baseUrl/v1/mobile/family/members/$memberId/display-name",
                body = buildFamilyDisplayNamePayload(request),
                bearerToken = sessionToken,
            ),
        )

    suspend fun kickFamilyMember(sessionToken: String, memberId: String): FamilyStatusResponse =
        parseFamilyStatusResponse(
            requestRaw(
                method = "POST",
                url = "$baseUrl/v1/mobile/family/members/$memberId/kick",
                body = "{}",
                bearerToken = sessionToken,
            ),
        )

    suspend fun billingPlans(sessionToken: String): BillingPlansResponse =
        parseBillingPlansResponse(
            requestRaw(
                method = "GET",
                url = "$baseUrl/v1/mobile/billing/plans",
                bearerToken = sessionToken,
            ),
        )

    suspend fun subscriptionManagement(sessionToken: String): SubscriptionManagementResponse =
        parseSubscriptionManagementResponse(
            requestRaw(
                method = "GET",
                url = "$baseUrl/v1/mobile/billing/subscription",
                bearerToken = sessionToken,
            ),
        )

    suspend fun disableAutoRenew(sessionToken: String): SubscriptionManagementResponse =
        parseSubscriptionManagementResponse(
            requestRaw(
                method = "POST",
                url = "$baseUrl/v1/mobile/billing/auto-renew/disable",
                body = "{}",
                bearerToken = sessionToken,
            ),
        )

    suspend fun previewBillingPromo(
        sessionToken: String,
        request: PromoPreviewRequest,
    ): BillingPromoPreviewResponse =
        parseBillingPromoPreviewResponse(
            requestRaw(
                method = "POST",
                url = "$baseUrl/v1/mobile/billing/promo-preview",
                body = buildPromoPreviewPayload(request),
                bearerToken = sessionToken,
            ),
        )

    suspend fun createTelegramBotLink(sessionToken: String): TelegramBotLinkResponse =
        parseTelegramBotLinkResponse(
            requestRaw(
                method = "POST",
                url = "$baseUrl/v1/mobile/telegram/bot-link",
                body = "{}",
                bearerToken = sessionToken,
            ),
        )

    suspend fun createTelegramSupportBotLink(sessionToken: String): TelegramBotLinkResponse =
        parseTelegramBotLinkResponse(
            requestRaw(
                method = "POST",
                url = "$baseUrl/v1/mobile/support/bot-link",
                body = "{}",
                bearerToken = sessionToken,
            ),
        )

    suspend fun createCheckout(sessionToken: String, request: CheckoutRequest = CheckoutRequest()): CheckoutResponse =
        parseCheckoutResponse(
            requestRaw(
                method = "POST",
                url = "$baseUrl/v1/mobile/billing/checkout",
                body = buildCheckoutPayload(request),
                bearerToken = sessionToken,
                readTimeoutMillis = CHECKOUT_READ_TIMEOUT_MILLIS,
            ),
        )

    suspend fun fetchManagedProfile(url: String, sessionToken: String): String =
        requestRaw("GET", absoluteUrl(url), bearerToken = sessionToken)

    private fun requestRaw(
        method: String,
        url: String,
        body: String? = null,
        bearerToken: String? = null,
        readTimeoutMillis: Int = DEFAULT_TIMEOUT_MILLIS,
    ): String {
        require(baseUrl.isNotBlank()) {
            "Set PROVISIONING_BASE_URL in local.properties before using auto provisioning."
        }

        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = DEFAULT_TIMEOUT_MILLIS
            readTimeout = readTimeoutMillis
            doInput = true
            setRequestProperty("Accept", "application/json")
            bearerToken?.let { setRequestProperty("Authorization", "Bearer $it") }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
        }

        if (body != null) {
            connection.outputStream.use { stream ->
                stream.write(body.toByteArray(StandardCharsets.UTF_8))
            }
        }

        val responseCode = connection.responseCode
        val inputStream = if (responseCode in 200..299) connection.inputStream else connection.errorStream
        val content = inputStream?.use {
            BufferedReader(InputStreamReader(it, StandardCharsets.UTF_8)).readText()
        }.orEmpty()
        if (responseCode !in 200..299) {
            val message = runCatching { parseErrorResponse(content).error }
                .getOrElse { content.ifBlank { "Backend request failed ($responseCode)" } }
            throw when (responseCode) {
                HttpURLConnection.HTTP_UNAUTHORIZED -> ProvisioningUnauthorizedException(message)
                HttpURLConnection.HTTP_FORBIDDEN -> ProvisioningForbiddenException(message)
                else -> ProvisioningHttpException(responseCode, message)
            }
        }
        return content
    }

    private fun absoluteUrl(url: String): String = if (url.startsWith("http://") || url.startsWith("https://")) {
        url
    } else {
        "$baseUrl${if (url.startsWith("/")) "" else "/"}$url"
    }

    private fun buildBootstrapPayload(request: BootstrapRequest): String = buildJsonObject {
        put("installId", request.installId)
        put("deviceHash", request.deviceHash)
        request.appVersion?.let { put("appVersion", it) }
        request.deviceName?.let { put("deviceName", it) }
        request.referralPromoCode?.takeIf { it.isNotBlank() }?.let { put("referralPromoCode", it) }
    }.toString()

    private fun buildRestorePayload(request: RestoreRequest): String = buildJsonObject {
        put("recoveryCode", request.recoveryCode)
        put("installId", request.installId)
        put("deviceHash", request.deviceHash)
        request.deviceName?.let { put("deviceName", it) }
    }.toString()

    private fun buildFamilyJoinPayload(request: FamilyJoinRequest): String = buildJsonObject {
        put("familyAccessCode", request.familyAccessCode)
        put("accessCode", request.familyAccessCode)
        request.deviceName?.let { put("deviceName", it) }
    }.toString()

    private fun buildFamilyDisplayNamePayload(request: FamilySetDisplayNameRequest): String = buildJsonObject {
        put("displayName", request.displayName)
    }.toString()

    private fun buildCheckoutPayload(request: CheckoutRequest): String = buildJsonObject {
        request.provider?.let { put("provider", it) }
        request.planId?.let { put("planId", it) }
        request.payerEmail?.takeIf { it.isNotBlank() }?.let { put("payerEmail", it) }
        put("origin", request.origin.name.lowercase())
        request.discountPromoCode?.takeIf { it.isNotBlank() }?.let { put("discountPromoCode", it) }
        if (request.autoRenew) {
            put("autoRenew", true)
        }
    }.toString()

    private fun buildPromoPreviewPayload(request: PromoPreviewRequest): String = buildJsonObject {
        put("discountPromoCode", request.discountPromoCode)
    }.toString()

    private fun parseBootstrapResponse(content: String): BootstrapResponse {
        val jsonObject = json.parseToJsonElement(content).jsonObject
        return BootstrapResponse(
            accountId = jsonObject.requireString("accountId"),
            sessionToken = jsonObject.requireString("sessionToken"),
            recoveryCode = jsonObject.requireString("recoveryCode"),
            remoteProfileUrl = jsonObject.requireString("remoteProfileUrl"),
            profileName = jsonObject.requireString("profileName"),
            subscriptionStatus = jsonObject.requireSubscriptionStatus("subscriptionStatus"),
            trialEndsAt = jsonObject.optionalLong("trialEndsAt"),
            paidUntil = jsonObject.optionalLong("paidUntil"),
            priceRub = jsonObject.requireInt("priceRub"),
            canUseDiscountPromoCode = jsonObject.optionalBoolean("canUseDiscountPromoCode") ?: false,
        )
    }

    private fun parseSubscriptionStatusResponse(content: String): SubscriptionStatusResponse {
        val jsonObject = json.parseToJsonElement(content).jsonObject
        return SubscriptionStatusResponse(
            accountId = jsonObject.requireString("accountId"),
            subscriptionStatus = jsonObject.requireSubscriptionStatus("subscriptionStatus"),
            trialEndsAt = jsonObject.optionalLong("trialEndsAt"),
            paidUntil = jsonObject.optionalLong("paidUntil"),
            priceRub = jsonObject.requireInt("priceRub"),
            profileName = jsonObject.requireString("profileName"),
            hasRecoveryCode = jsonObject.optionalBoolean("hasRecoveryCode") ?: true,
            familyRole = jsonObject.optionalFamilyRole("familyRole") ?: FamilyRole.NONE,
            familyOwnerAccountId = jsonObject.optionalString("familyOwnerAccountId"),
            familyOwnerDisplayName = jsonObject.optionalString("familyOwnerDisplayName"),
            familyMembersUsed = jsonObject.optionalInt("familyMembersUsed") ?: 0,
            familyMemberSlots = jsonObject.optionalInt("familyMemberSlots") ?: 0,
            canPay = jsonObject.optionalBoolean("canPay") ?: true,
            canUseDiscountPromoCode = jsonObject.optionalBoolean("canUseDiscountPromoCode") ?: false,
        )
    }

    private fun parseFamilyStatusResponse(content: String): FamilyStatusResponse {
        val jsonObject = json.parseToJsonElement(content).jsonObject
        val owner = jsonObject["owner"]?.jsonObject?.let { ownerJson ->
            FamilyOwnerSummary(
                accountId = ownerJson.requireString("accountId"),
                displayName = ownerJson.requireString("displayName"),
                subscriptionStatus = ownerJson.requireSubscriptionStatus("subscriptionStatus"),
                trialEndsAt = ownerJson.optionalLong("trialEndsAt"),
                paidUntil = ownerJson.optionalLong("paidUntil"),
            )
        }
        val members = jsonObject["members"]?.jsonArray?.map { element ->
            val memberJson = element.jsonObject
            FamilyMemberSummary(
                memberId = memberJson.requireString("memberId"),
                accountId = memberJson.requireString("accountId"),
                deviceId = memberJson.optionalString("deviceId"),
                displayName = memberJson.requireString("displayName"),
                deviceName = memberJson.optionalString("deviceName"),
                joinedAt = memberJson.requireLong("joinedAt"),
                lastSeenAt = memberJson.optionalLong("lastSeenAt"),
            )
        }.orEmpty()
        return FamilyStatusResponse(
            role = jsonObject.optionalFamilyRole("role") ?: FamilyRole.NONE,
            canPay = jsonObject.optionalBoolean("canPay") ?: true,
            owner = owner,
            members = members,
            memberSlotsUsed = jsonObject.optionalInt("memberSlotsUsed") ?: members.size,
            memberSlots = jsonObject.optionalInt("memberSlots") ?: 0,
            familyAccessCode = jsonObject.optionalString("familyAccessCode") ?: jsonObject.optionalString("accessCode"),
            accessCode = jsonObject.optionalString("accessCode") ?: jsonObject.optionalString("familyAccessCode"),
            subscriptionStatus = jsonObject.optionalSubscriptionStatus("subscriptionStatus"),
            trialEndsAt = jsonObject.optionalLong("trialEndsAt"),
            paidUntil = jsonObject.optionalLong("paidUntil"),
        )
    }

    internal fun parseSubscriptionManagementResponse(content: String): SubscriptionManagementResponse {
        val jsonObject = json.parseToJsonElement(content).jsonObject
        val autoRenew = jsonObject.optionalJsonObject("autoRenew")?.let { recurringJson ->
            RecurringSubscriptionSummary(
                status = recurringJson.requireRecurringSubscriptionStatus("status"),
                provider = recurringJson.requireString("provider"),
                customerEmail = recurringJson.requireString("customerEmail"),
                nextChargeAt = recurringJson.optionalLong("nextChargeAt"),
                nextAmountRub = recurringJson.optionalInt("nextAmountRub"),
                nextPlanId = recurringJson.optionalString("nextPlanId"),
                disabledAt = recurringJson.optionalLong("disabledAt"),
            )
        }
        return SubscriptionManagementResponse(
            accountId = jsonObject.requireString("accountId"),
            subscriptionStatus = jsonObject.requireSubscriptionStatus("subscriptionStatus"),
            trialEndsAt = jsonObject.optionalLong("trialEndsAt"),
            paidUntil = jsonObject.optionalLong("paidUntil"),
            priceRub = jsonObject.requireInt("priceRub"),
            canPay = jsonObject.optionalBoolean("canPay") ?: true,
            autoRenew = autoRenew,
        )
    }

    private fun parseCheckoutResponse(content: String): CheckoutResponse {
        val jsonObject = json.parseToJsonElement(content).jsonObject
        return CheckoutResponse(
            paymentId = jsonObject.requireString("paymentId"),
            provider = jsonObject.requireString("provider"),
            amountRub = jsonObject.requireInt("amountRub"),
            kind = when ((jsonObject.optionalString("kind") ?: "url").lowercase()) {
                "telegram_stars" -> CheckoutKind.TELEGRAM_STARS
                else -> CheckoutKind.URL
            },
            paymentUrl = jsonObject.optionalString("paymentUrl"),
        )
    }

    private fun parseBillingPlansResponse(content: String): BillingPlansResponse {
        val jsonObject = json.parseToJsonElement(content).jsonObject
        val plans = jsonObject["plans"]?.jsonArray?.map { element ->
            val planJson = element.jsonObject
            BillingPlan(
                planId = planJson.requireString("planId"),
                title = planJson.requireString("title"),
                months = planJson.requireInt("months"),
                priceRub = planJson.requireInt("priceRub"),
                monthlyEquivalentRub = planJson.requireInt("monthlyEquivalentRub"),
                badgeText = planJson.optionalString("badgeText"),
                isRecommended = planJson.optionalBoolean("isRecommended") ?: false,
                sortOrder = planJson.requireInt("sortOrder"),
            )
        }.orEmpty()
        val providers = jsonObject["providers"]?.jsonArray?.map { element ->
            val providerJson = element.jsonObject
            CheckoutProvider(
                provider = providerJson.requireString("provider"),
                title = providerJson.requireString("title"),
                checkoutKind = when (providerJson.requireString("checkoutKind").lowercase()) {
                    "telegram_stars" -> CheckoutKind.TELEGRAM_STARS
                    else -> CheckoutKind.URL
                },
                recommended = providerJson.optionalBoolean("recommended") ?: false,
            )
        }.orEmpty()
        return BillingPlansResponse(
            plans = plans,
            providers = providers,
            canUseDiscountPromoCode = jsonObject.optionalBoolean("canUseDiscountPromoCode") ?: false,
        )
    }

    private fun parseBillingPromoPreviewResponse(content: String): BillingPromoPreviewResponse {
        val jsonObject = json.parseToJsonElement(content).jsonObject
        val plans = jsonObject["plans"]?.jsonArray?.map { element ->
            val planJson = element.jsonObject
            BillingPlanPromoPreview(
                planId = planJson.requireString("planId"),
                originalPriceRub = planJson.requireInt("originalPriceRub"),
                discountAmountRub = planJson.requireInt("discountAmountRub"),
                finalPriceRub = planJson.requireInt("finalPriceRub"),
                originalMonthlyEquivalentRub = planJson.requireInt("originalMonthlyEquivalentRub"),
                finalMonthlyEquivalentRub = planJson.requireInt("finalMonthlyEquivalentRub"),
            )
        }.orEmpty()
        return BillingPromoPreviewResponse(
            discountPromoCode = jsonObject.requireString("discountPromoCode"),
            discountPercent = jsonObject.requireInt("discountPercent"),
            plans = plans,
        )
    }

    private fun parseTelegramBotLinkResponse(content: String): TelegramBotLinkResponse {
        val jsonObject = json.parseToJsonElement(content).jsonObject
        return TelegramBotLinkResponse(
            startUrl = jsonObject.requireString("startUrl"),
            expiresAt = jsonObject["expiresAt"]?.jsonPrimitive?.content?.toLongOrNull()
                ?: error("Invalid provisioning field: expiresAt"),
        )
    }

    private fun parseErrorResponse(content: String): ErrorResponse {
        val jsonObject = json.parseToJsonElement(content).jsonObject
        return ErrorResponse(
            error = jsonObject.requireString("error"),
        )
    }

    private fun JsonObject.requireString(name: String): String =
        this[name]?.jsonPrimitive?.content
            ?: error("Missing provisioning field: $name")

    private fun JsonObject.requireInt(name: String): Int =
        this[name]?.jsonPrimitive?.content?.toIntOrNull()
            ?: error("Invalid provisioning field: $name")

    private fun JsonObject.requireLong(name: String): Long =
        this[name]?.jsonPrimitive?.content?.toLongOrNull()
            ?: error("Invalid provisioning field: $name")

    private fun JsonObject.optionalInt(name: String): Int? =
        this[name]?.jsonPrimitive?.content?.toIntOrNull()

    private fun JsonObject.optionalLong(name: String): Long? =
        this[name]?.jsonPrimitive?.let { primitive ->
            if (primitive.isString && primitive.content == "null") {
                null
            } else {
                primitive.content.toLongOrNull()
            }
        }

    private fun JsonObject.optionalBoolean(name: String): Boolean? =
        this[name]?.jsonPrimitive?.content?.toBooleanStrictOrNull()

    private fun JsonObject.optionalString(name: String): String? =
        this[name]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() && it != "null" }

    private fun JsonObject.optionalJsonObject(name: String): JsonObject? =
        this[name]?.takeIf { it != JsonNull }?.jsonObject

    private fun JsonObject.optionalSubscriptionStatus(name: String): RemoteSubscriptionStatus? =
        this[name]?.jsonPrimitive?.content?.let { status ->
            when (status.lowercase()) {
                "trialing" -> RemoteSubscriptionStatus.TRIALING
                "active" -> RemoteSubscriptionStatus.ACTIVE
                "expired" -> RemoteSubscriptionStatus.EXPIRED
                "payment_required" -> RemoteSubscriptionStatus.PAYMENT_REQUIRED
                else -> null
            }
        }

    private fun JsonObject.requireSubscriptionStatus(name: String): RemoteSubscriptionStatus =
        when (requireString(name).lowercase()) {
            "trialing" -> RemoteSubscriptionStatus.TRIALING
            "active" -> RemoteSubscriptionStatus.ACTIVE
            "expired" -> RemoteSubscriptionStatus.EXPIRED
            "payment_required" -> RemoteSubscriptionStatus.PAYMENT_REQUIRED
            else -> error("Unknown provisioning status: ${requireString(name)}")
        }

    private fun JsonObject.requireRecurringSubscriptionStatus(name: String): RecurringSubscriptionStatus =
        when (requireString(name).lowercase()) {
            "pending_activation" -> RecurringSubscriptionStatus.PENDING_ACTIVATION
            "active" -> RecurringSubscriptionStatus.ACTIVE
            "disabled" -> RecurringSubscriptionStatus.DISABLED
            "failed" -> RecurringSubscriptionStatus.FAILED
            else -> error("Unknown recurring subscription status: ${requireString(name)}")
        }

    private fun JsonObject.optionalFamilyRole(name: String): FamilyRole? =
        this[name]?.jsonPrimitive?.content?.let { role ->
            when (role.lowercase()) {
                "owner" -> FamilyRole.OWNER
                "member" -> FamilyRole.MEMBER
                "none" -> FamilyRole.NONE
                else -> null
            }
        }
}
