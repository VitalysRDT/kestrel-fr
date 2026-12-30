plugins {
    id("com.android.application") version "8.13.2"
    id("org.jetbrains.kotlin.android") version "2.2.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21"
}
android {
    namespace = "fr.altorbe.kestrel"
    compileSdk = 36
    defaultConfig {
        applicationId = "fr.altorbe.kestrel"
        minSdk = 31
        targetSdk = 36
        versionCode = providers.environmentVariable("KESTREL_BUILD").orNull?.toInt() ?: 1
        versionName = providers.environmentVariable("KESTREL_VERSION").orNull ?: "0.1.0"
        if (System.getenv("KESTREL_PREVIEW") == "true") applicationId = "fr.altorbe.kestrel.preview"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        debug { applicationIdSuffix = ".debug" }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { jvmToolchain(21); compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
    implementation("com.google.mlkit:genai-prompt:1.0.0")
    implementation("com.google.mlkit:genai-speech-recognition:1.0.0-beta1")
    implementation("com.google.mlkit:genai-text-to-speech:1.0.0-alpha2")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.1")
    testImplementation("junit:junit:4.13.2")
}

// Compile the shared planner contract from the source actually used by iOS.
// Android exposes only operations its accessibility executor can verify.
val iosPlanner = layout.projectDirectory.file("../../iOS/App/Planner/PlanPrompt.swift")
val commonRules = providers.fileContents(iosPlanner).asText.get().lines().map { it.trim() }
val sharedLines = listOf("The owner speaks French", "Words come from speech", "Add \"expect\"",
    "Steps run automatically", "- Finish the whole request", "- A new request replaces")
val actions = listOf("open","scroll","look","say","ask","answer","done","ignore")
val contract = sharedLines.map { prefix -> commonRules.single { it.startsWith(prefix) } } +
    actions.map { op -> commonRules.single { it.startsWith("{\"do\":\"$op\"") && it.contains("  ") } }
val commonText = contract.joinToString("\n").replace("\\(device)", "Android phone")
    .replace("picture","screen description").replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n")
android.defaultConfig.buildConfigField("String","IOS_PLANNER","\"$commonText\"")

// Full live planner. Resolve the default Swift interpolations from their source,
// so Android also builds on machines without a Swift toolchain.
val iosDir = layout.projectDirectory.dir("../../iOS/App")
fun swiftBlock(source:String, marker:String):String {
    require(marker in source)
    val raw = source.substringAfter(marker).substringAfter("\"\"\"\n")
    require("\n        \"\"\"" in raw)
    return raw.substringBefore("\n        \"\"\"").lines().joinToString("\n") { it.removePrefix("        ") }
}
val memoryRules = swiftBlock(providers.fileContents(iosDir.file("Planner/SharedMemory.swift")).asText.get(),
    "nonisolated static let rules =")
val typingRule = providers.fileContents(iosDir.file("TypingLayout.swift")).asText.get().lines()
    .single { "id == Self.defaultID ?" in it }.substringAfterLast(" + \"").removeSuffix("\"")
val liveRules = swiftBlock(providers.fileContents(iosPlanner).asText.get(), "static func rules(")
    .lines().joinToString("\n") { it.substringBefore("\\(folds ?").substringBefore("\\(extra.isEmpty ?") }
    .replace("\\(device)", "iPhone").replace("\\(typing)", typingRule).replace("\\(SharedMemory.rules)",memoryRules)
require("\\(" !in liveRules)
val javaLiteral = liveRules.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n")
android.defaultConfig.buildConfigField("String","IOS_LIVE_RULES","\"$javaLiteral\"")
