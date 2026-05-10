import org.gradle.api.GradleException
import org.gradle.api.file.DuplicatesStrategy
import org.gradle.api.tasks.Sync
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import java.io.ByteArrayInputStream
import java.io.FileInputStream
import java.util.Base64
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.parcelize")
    id("com.google.devtools.ksp")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.github.triplet.play")
    alias(libs.plugins.spotless)
}

fun getProps(propName: String): String {
    val propsInEnv = System.getenv("LOCAL_PROPERTIES")
    if (propsInEnv != null) {
        val props = Properties()
        props.load(ByteArrayInputStream(Base64.getDecoder().decode(propsInEnv)))
        val value = props.getProperty(propName)
        if (value != null) {
            return value
        }
    }
    val propsFile = rootProject.file("local.properties")
    if (propsFile.exists()) {
        val props = Properties()
        props.load(FileInputStream(propsFile))
        val value = props.getProperty(propName)
        if (value != null) {
            return value
        }
    }
    return ""
}

fun getVersionProps(propName: String): String {
    val propsFile = rootProject.file("version.properties")
    if (propsFile.exists()) {
        val props = Properties()
        props.load(FileInputStream(propsFile))
        val value = props.getProperty(propName)
        if (value != null) {
            return value
        }
    }
    return ""
}

fun escapeBuildConfigString(value: String): String = value
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

val provisioningBaseUrl = getProps("PROVISIONING_BASE_URL")
val libboxAar = file("libs/libbox.aar")
val libboxLegacyAar = file("libs/libbox-legacy.aar")

fun requiresProvisioningBaseUrlForRequestedTasks(): Boolean {
    val taskNames = gradle.startParameter.taskNames.map { it.lowercase() }
    if (taskNames.isEmpty()) {
        return false
    }
    return taskNames.any { taskName ->
        taskName == "assemble" ||
            taskName == "build" ||
            taskName.contains("release") ||
            taskName.contains("restoreonly") ||
            taskName.contains("restore-only") ||
            taskName.contains("publish")
    }
}

fun requiresLibboxForRequestedTasks(): Boolean {
    val taskNames = gradle.startParameter.taskNames.map { it.lowercase() }
    if (taskNames.isEmpty()) {
        return false
    }
    return taskNames.any { taskName ->
        taskName == "assemble" ||
            taskName == "build" ||
            taskName.contains("assemble") ||
            taskName.contains("bundle") ||
            taskName.contains("compile") ||
            taskName.contains("install") ||
            taskName.contains("test")
    }
}

fun missingLibboxMessage(): String {
    val missing = listOf(libboxAar, libboxLegacyAar)
        .filterNot { it.exists() }
        .joinToString { it.name }
    return "Missing libbox dependency: $missing. Run scripts/fetch-libbox.ps1 on Windows or scripts/fetch-libbox.sh on macOS/Linux before building."
}

android {
    namespace = "io.nekohasekai.sfa"
    compileSdk = 36

    ndkVersion = "28.0.13004108"

    System.getenv("ANDROID_NDK_HOME")?.let { ndkPath = it }

    ksp {
        arg("room.incremental", "true")
        arg("room.schemaLocation", "${projectDir}/schemas")
    }

    defaultConfig {
        applicationId = "app.simplebox.vpn"
        minSdk = 21
        targetSdk = 35
        versionCode = getVersionProps("VERSION_CODE").toInt()
        versionName = getVersionProps("VERSION_NAME")
        base.archivesName.set("Westline-VPN-${versionName}")
        buildConfigField(
            "String",
            "PROVISIONING_BASE_URL",
            "\"${escapeBuildConfigString(provisioningBaseUrl)}\"",
        )
    }

    signingConfigs {
        create("release") {
            storeFile = file("westline-release.keystore")
            storePassword = getProps("KEYSTORE_PASS")
            keyAlias = getProps("ALIAS_NAME")
            keyPassword = getProps("ALIAS_PASS")
        }
    }

    buildTypes {
        debug {
            if (getProps("KEYSTORE_PASS").isNotEmpty()) {
                signingConfig = signingConfigs.getByName("release")
            }
            buildConfigField("boolean", "ALLOW_TRIAL", "true")
            buildConfigField("boolean", "RESTORE_ONLY_VARIANT", "false")
        }
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
            vcsInfo.include = false
            buildConfigField("boolean", "ALLOW_TRIAL", "true")
            buildConfigField("boolean", "RESTORE_ONLY_VARIANT", "false")
        }
        create("restoreOnly") {
            initWith(getByName("debug"))
            matchingFallbacks += listOf("debug")
            if (getProps("KEYSTORE_PASS").isNotEmpty()) {
                signingConfig = signingConfigs.getByName("release")
            }
            buildConfigField("boolean", "ALLOW_TRIAL", "false")
            buildConfigField("boolean", "RESTORE_ONLY_VARIANT", "true")
        }
    }

    dependenciesInfo {
        includeInApk = false
    }

    lint {
        // Advanced/Xposed/root code is outside the current Westline simple release surface.
        // Keep a baseline for old upstream issues so new simple-flow lint errors still fail CI.
        baseline = file("lint-baseline.xml")
        // Westline is currently shipped as a Russian product. Upstream legacy
        // locales remain in the tree, so new Russian copy should not block lint.
        disable += "MissingTranslation"
    }

    flavorDimensions += "vendor"
    productFlavors {
        create("play") {
            minSdk = 23
        }
        create("other") {
            minSdk = 23
        }
        create("otherLegacy") {
            minSdk = 21
        }
    }

    sourceSets {
        getByName("play") {
            java.directories.add("src/minApi23/java")
            aidl.directories.add("src/minApi23/aidl")
        }
        getByName("other") {
            java.directories.addAll(listOf("src/minApi23/java", "src/github/java"))
            aidl.directories.add("src/minApi23/aidl")
        }
        getByName("otherLegacy") {
            java.directories.addAll(listOf("src/minApi21/java", "src/github/java"))
            aidl.directories.add("src/minApi23/aidl")
        }
    }

    splits {
        abi {
            isEnable = true
            isUniversalApk = true
            reset()
            include("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    androidResources {
        generateLocaleConfig = true
    }

    buildFeatures {
        viewBinding = true
        aidl = true
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }

    applicationVariants.configureEach {
        outputs.configureEach {
            val output = this as com.android.build.gradle.internal.api.BaseVariantOutputImpl
            var fileName = output.outputFileName
            fileName = fileName.replace("-otherLegacy-restoreOnly", "-restore-only-legacy-android-5")
            fileName = fileName.replace("-other-restoreOnly", "-restore-only")
            fileName = fileName.replace("-restoreOnly", "-restore-only")
            fileName = fileName.replace("-release", "")
            fileName = fileName.replace("-debug", "")
            fileName = fileName.replace("-play", "-play")
            fileName = fileName.replace("-otherLegacy", "-legacy-android-5")
            fileName = fileName.replace("-other", "")
            fileName = fileName.replace("-legacy-android-5-universal-restore-only.apk", "-restore-only-legacy-android-5-universal.apk")
            fileName = fileName.replace("-legacy-android-5-arm64-v8a-restore-only.apk", "-restore-only-legacy-android-5-arm64-v8a.apk")
            fileName = fileName.replace("-legacy-android-5-armeabi-v7a-restore-only.apk", "-restore-only-legacy-android-5-armeabi-v7a.apk")
            fileName = fileName.replace("-legacy-android-5-x86-restore-only.apk", "-restore-only-legacy-android-5-x86.apk")
            fileName = fileName.replace("-legacy-android-5-x86_64-restore-only.apk", "-restore-only-legacy-android-5-x86_64.apk")
            fileName = fileName.replace("-universal-restore-only.apk", "-restore-only-universal.apk")
            fileName = fileName.replace("-arm64-v8a-restore-only.apk", "-restore-only-arm64-v8a.apk")
            fileName = fileName.replace("-armeabi-v7a-restore-only.apk", "-restore-only-armeabi-v7a.apk")
            fileName = fileName.replace("-x86-restore-only.apk", "-restore-only-x86.apk")
            fileName = fileName.replace("-x86_64-restore-only.apk", "-restore-only-x86_64.apk")
            output.outputFileName = fileName
        }
    }
}

androidComponents {
    beforeVariants(selector().withBuildType("restoreOnly")) { variantBuilder ->
        val vendorFlavor = variantBuilder.productFlavors.find { it.first == "vendor" }?.second
        if (vendorFlavor == "play") {
            variantBuilder.enable = false
        }
    }
    beforeVariants(selector().all()) { variantBuilder ->
        if (requiresLibboxForRequestedTasks() && (!libboxAar.exists() || !libboxLegacyAar.exists())) {
            throw GradleException(missingLibboxMessage())
        }

        val vendorFlavor = variantBuilder.productFlavors.find { it.first == "vendor" }?.second
        val isPublishableNonPlay =
            vendorFlavor in listOf("other", "otherLegacy") &&
                variantBuilder.buildType in listOf("release", "restoreOnly")
        if (isPublishableNonPlay && provisioningBaseUrl.isBlank() && requiresProvisioningBaseUrlForRequestedTasks()) {
            throw GradleException(
                "PROVISIONING_BASE_URL is required for publishable ${variantBuilder.name} APK builds. " +
                    "Set it in local.properties or LOCAL_PROPERTIES before building release/restoreOnly non-play APKs.",
            )
        }
    }
}

dependencies {
    // libbox
    "playImplementation"(files(libboxAar))
    "otherImplementation"(files(libboxAar))
    "otherLegacyImplementation"(files(libboxLegacyAar))

    // API level specific versions
    val lifecycleVersion23 = "2.10.0"
    val roomVersion23 = "2.8.4"
    val workVersion23 = "2.11.1"
    val cameraVersion23 = "1.5.3"
    val browserVersion23 = "1.9.0"

    val lifecycleVersion21 = "2.9.4"
    val roomVersion21 = "2.7.2"
    val workVersion21 = "2.10.5"
    val cameraVersion21 = "1.4.2"
    val browserVersion21 = "1.9.0"

    // Common dependencies (no API level difference)
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("com.google.android.material:material:1.13.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.1")
    implementation("androidx.navigation:navigation-fragment-ktx:2.9.7")
    implementation("androidx.navigation:navigation-ui-ktx:2.9.7")
    implementation("com.google.zxing:core:3.5.4")
    implementation("androidx.coordinatorlayout:coordinatorlayout:1.3.0")
    implementation("androidx.preference:preference-ktx:1.2.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.10.0")
    implementation("com.blacksquircle.ui:editorkit:2.2.0")
    implementation("com.blacksquircle.ui:language-json:2.2.0")
    implementation("com.android.tools.smali:smali-dexlib2:3.0.9") {
        exclude(group = "com.google.guava", module = "guava")
    }
    implementation("com.google.guava:guava:33.5.0-android")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")

    // API 23+ dependencies (play/other)
    "playImplementation"("androidx.lifecycle:lifecycle-livedata-ktx:$lifecycleVersion23")
    "playImplementation"("androidx.lifecycle:lifecycle-viewmodel-ktx:$lifecycleVersion23")
    "playImplementation"("androidx.lifecycle:lifecycle-process:$lifecycleVersion23")
    "playImplementation"("androidx.room:room-runtime:$roomVersion23")
    "playImplementation"("androidx.work:work-runtime-ktx:$workVersion23")
    "playImplementation"("androidx.camera:camera-view:$cameraVersion23")
    "playImplementation"("androidx.camera:camera-lifecycle:$cameraVersion23")
    "playImplementation"("androidx.camera:camera-camera2:$cameraVersion23")
    "playImplementation"("androidx.browser:browser:$browserVersion23")
    "playImplementation"("androidx.security:security-crypto:1.0.0")
    "playAnnotationProcessor"("androidx.room:room-compiler:$roomVersion23")
    "kspPlay"("androidx.room:room-compiler:$roomVersion23")

    "otherImplementation"("androidx.lifecycle:lifecycle-livedata-ktx:$lifecycleVersion23")
    "otherImplementation"("androidx.lifecycle:lifecycle-viewmodel-ktx:$lifecycleVersion23")
    "otherImplementation"("androidx.lifecycle:lifecycle-process:$lifecycleVersion23")
    "otherImplementation"("androidx.room:room-runtime:$roomVersion23")
    "otherImplementation"("androidx.work:work-runtime-ktx:$workVersion23")
    "otherImplementation"("androidx.camera:camera-view:$cameraVersion23")
    "otherImplementation"("androidx.camera:camera-lifecycle:$cameraVersion23")
    "otherImplementation"("androidx.camera:camera-camera2:$cameraVersion23")
    "otherImplementation"("androidx.browser:browser:$browserVersion23")
    "otherImplementation"("androidx.security:security-crypto:1.0.0")
    "kspOther"("androidx.room:room-compiler:$roomVersion23")

    // API 21 dependencies (otherLegacy)
    "otherLegacyImplementation"("androidx.lifecycle:lifecycle-livedata-ktx:$lifecycleVersion21")
    "otherLegacyImplementation"("androidx.lifecycle:lifecycle-viewmodel-ktx:$lifecycleVersion21")
    "otherLegacyImplementation"("androidx.lifecycle:lifecycle-process:$lifecycleVersion21")
    "otherLegacyImplementation"("androidx.room:room-runtime:$roomVersion21")
    "otherLegacyImplementation"("androidx.work:work-runtime-ktx:$workVersion21")
    "otherLegacyImplementation"("androidx.camera:camera-view:$cameraVersion21")
    "otherLegacyImplementation"("androidx.camera:camera-lifecycle:$cameraVersion21")
    "otherLegacyImplementation"("androidx.camera:camera-camera2:$cameraVersion21")
    "otherLegacyImplementation"("androidx.browser:browser:$browserVersion21")
    "kspOtherLegacy"("androidx.room:room-compiler:$roomVersion21")

    // Play Store specific
    "playImplementation"("com.google.android.play:app-update-ktx:2.1.0")
    "playImplementation"("com.google.android.gms:play-services-mlkit-barcode-scanning:18.3.1")

    // Shizuku (play and other flavors, API 23+ only)
    val shizukuVersion = "12.2.0"
    "playImplementation"("dev.rikka.shizuku:api:$shizukuVersion")
    "playImplementation"("dev.rikka.shizuku:provider:$shizukuVersion")
    "otherImplementation"("dev.rikka.shizuku:api:$shizukuVersion")
    "otherImplementation"("dev.rikka.shizuku:provider:$shizukuVersion")

    // libsu for ROOT package query (all flavors)
    val libsuVersion = "6.0.0"
    "playImplementation"("com.github.topjohnwu.libsu:core:$libsuVersion")
    "playImplementation"("com.github.topjohnwu.libsu:service:$libsuVersion")
    "otherImplementation"("com.github.topjohnwu.libsu:core:$libsuVersion")
    "otherImplementation"("com.github.topjohnwu.libsu:service:$libsuVersion")
    "otherLegacyImplementation"("com.github.topjohnwu.libsu:core:$libsuVersion")
    "otherLegacyImplementation"("com.github.topjohnwu.libsu:service:$libsuVersion")

    // Compose dependencies - API 23+ (play/other)
    val composeBom23 = platform("androidx.compose:compose-bom:2026.02.00")
    val activityVersion23 = "1.12.4"
    val lifecycleComposeVersion23 = "2.10.0"

    "playImplementation"(composeBom23)
    "playImplementation"("androidx.compose.material3:material3")
    "playImplementation"("androidx.compose.material3.adaptive:adaptive")
    "playImplementation"("androidx.compose.ui:ui")
    "playImplementation"("androidx.compose.ui:ui-tooling-preview")
    "playImplementation"("androidx.compose.material:material-icons-extended")
    "playImplementation"("androidx.activity:activity-compose:$activityVersion23")
    "playImplementation"("androidx.navigation:navigation-compose:2.9.7")
    "playImplementation"("androidx.lifecycle:lifecycle-viewmodel-compose:$lifecycleComposeVersion23")
    "playImplementation"("androidx.compose.runtime:runtime-livedata")

    "otherImplementation"(composeBom23)
    "otherImplementation"("androidx.compose.material3:material3")
    "otherImplementation"("androidx.compose.material3.adaptive:adaptive")
    "otherImplementation"("androidx.compose.ui:ui")
    "otherImplementation"("androidx.compose.ui:ui-tooling-preview")
    "otherImplementation"("androidx.compose.material:material-icons-extended")
    "otherImplementation"("androidx.activity:activity-compose:$activityVersion23")
    "otherImplementation"("androidx.navigation:navigation-compose:2.9.7")
    "otherImplementation"("androidx.lifecycle:lifecycle-viewmodel-compose:$lifecycleComposeVersion23")
    "otherImplementation"("androidx.compose.runtime:runtime-livedata")

    // Compose dependencies - API 21 (otherLegacy)
    val composeBom21 = platform("androidx.compose:compose-bom:2025.01.00")
    val activityVersion21 = "1.11.0"
    val lifecycleComposeVersion21 = "2.9.4"

    "otherLegacyImplementation"(composeBom21)
    "otherLegacyImplementation"("androidx.compose.material3:material3")
    "otherLegacyImplementation"("androidx.compose.material3.adaptive:adaptive")
    "otherLegacyImplementation"("androidx.compose.ui:ui")
    "otherLegacyImplementation"("androidx.compose.ui:ui-tooling-preview")
    "otherLegacyImplementation"("androidx.compose.material:material-icons-extended")
    "otherLegacyImplementation"("androidx.activity:activity-compose:$activityVersion21")
    "otherLegacyImplementation"("androidx.navigation:navigation-compose:2.9.7")
    "otherLegacyImplementation"("androidx.lifecycle:lifecycle-viewmodel-compose:$lifecycleComposeVersion21")
    "otherLegacyImplementation"("androidx.compose.runtime:runtime-livedata")

    // Debug/Test dependencies
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    androidTestImplementation(platform("androidx.compose:compose-bom:2026.02.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")

    // Common Compose-related libraries
    implementation("sh.calvin.reorderable:reorderable:3.0.0")
    implementation("com.github.jeziellago:compose-markdown:0.5.8")
    implementation("org.kodein.emoji:emoji-kt:2.3.0")

    // Xposed API for self-hooking VPN hide module
    compileOnly("de.robv.android.xposed:api:82")
    compileOnly(project(":libxposed-api"))
}

val playCredentialsJSON = rootProject.file("service-account-credentials.json")
if (playCredentialsJSON.exists()) {
    play {
        serviceAccountCredentials.set(playCredentialsJSON)
        defaultToAppBundles.set(true)
        val version = getVersionProps("VERSION_NAME")
        track.set(
            if (version.contains("alpha") || version.contains("beta")/* || version.contains("rc")*/) {
                "beta"
            } else {
                "production"
            }
        )
    }
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

spotless {
    kotlin {
        target("src/**/*.kt")
        ktlint(libs.versions.ktlint.get())
            .editorConfigOverride(mapOf(
                "ktlint_standard_backing-property-naming" to "disabled",
                "ktlint_standard_filename" to "disabled",
                "ktlint_standard_max-line-length" to "disabled",
                "ktlint_standard_property-naming" to "disabled",
            ))
    }
    java {
        target("src/**/*.java")
        googleJavaFormat()
    }
}
