// Type-checks the Compose UI against Compose Multiplatform desktop artifacts (same Material 3 API,
// all on Maven Central). AppNavHost is checked against small Navigation stubs; AppNav and AppShell
// are replaced by stubs (AppShell's scaffold code is checked as generated AppShellCheck.kt). Not
// checked here: the Android-only files outside ui/ (platform/, MainActivity…).
plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
    kotlin("plugin.compose")
}
val app = rootDir.resolve("../../app/src/main/java/app/homemanager")
kotlin {
    jvmToolchain(21)
    compilerOptions {
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi",
            "androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "androidx.compose.ui.ExperimentalComposeUiApi",
        )
    }
}
sourceSets {
    main {
        kotlin.exclude("**/navigation/AppNav.kt", "**/navigation/AppShell.kt")
        kotlin.setSrcDirs(listOf("data", "logic", "sync", "ui").map { app.resolve(it) } + listOf(file("stubs"), layout.buildDirectory.dir("generated").get().asFile))
    }
}
val cmp = "1.8.2"
configurations.all {
    // Google-Maven-only pieces; the stubs cover the little the app's code touches.
    exclude(group = "androidx.annotation")
    exclude(group = "androidx.collection")
    exclude(group = "androidx.lifecycle")
    exclude(group = "androidx.savedstate")
    exclude(group = "org.jetbrains.androidx.lifecycle")
}
dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    implementation(platform("io.github.jan-tennert.supabase:bom:3.6.0"))
    implementation("io.github.jan-tennert.supabase:auth-kt")
    implementation("io.github.jan-tennert.supabase:postgrest-kt")
    implementation("io.github.jan-tennert.supabase:storage-kt")
    implementation("io.github.jan-tennert.supabase:functions-kt")
    implementation("org.jetbrains.compose.runtime:runtime-desktop:$cmp")
    implementation("org.jetbrains.compose.runtime:runtime-saveable-desktop:$cmp")
    implementation("org.jetbrains.compose.ui:ui-desktop:$cmp")
    implementation("org.jetbrains.compose.foundation:foundation-desktop:$cmp")
    implementation("org.jetbrains.compose.material3:material3-desktop:$cmp")
    implementation("org.jetbrains.compose.material3:material3-adaptive-navigation-suite-desktop:$cmp")
    implementation("org.jetbrains.compose.material3.adaptive:adaptive-desktop:1.1.2")
    implementation("org.jetbrains.compose.material3.adaptive:adaptive-layout-desktop:1.1.2")
    implementation("org.jetbrains.compose.material3.adaptive:adaptive-navigation-desktop:1.1.2")
    implementation("org.jetbrains.compose.material:material-icons-extended-desktop:1.7.3")
    implementation("com.google.zxing:core:3.5.3")
    implementation("io.coil-kt.coil3:coil-compose:3.3.0")
}
