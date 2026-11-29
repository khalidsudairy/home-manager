// Compiles data/, logic/ and sync/ (models, payroll, store, seed, Supabase sync) on the JVM and runs app/src/test.
plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
}
val app = rootDir.resolve("../../app/src")
kotlin { jvmToolchain(21) }
sourceSets {
    main { kotlin.setSrcDirs(listOf("data", "logic", "sync").map { app.resolve("main/java/app/homemanager/$it") }) }
    test {
        kotlin.setSrcDirs(listOf(app.resolve("test/java")))
        resources.setSrcDirs(listOf(app.resolve("test/resources")))
    }
}
dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    implementation(platform("io.github.jan-tennert.supabase:bom:3.6.0"))
    implementation("io.github.jan-tennert.supabase:auth-kt")
    implementation("io.github.jan-tennert.supabase:postgrest-kt")
    implementation("io.github.jan-tennert.supabase:storage-kt")
    implementation("io.github.jan-tennert.supabase:functions-kt")
    implementation("io.ktor:ktor-client-okhttp:3.4.3")
    implementation("com.google.zxing:core:3.5.3")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}
tasks.test {
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
