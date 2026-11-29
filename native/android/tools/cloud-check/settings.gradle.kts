// Checks that run without the Android SDK or Google Maven (for cloud containers). See README "Cloud check".
// Pass -PcheckRepo=http://127.0.0.1:18765/ to use the local retrying cache that run.sh starts.
pluginManagement {
    repositories {
        val repo = providers.gradleProperty("checkRepo").orNull
        if (repo != null) {
            maven { url = uri(repo + "plugins/"); isAllowInsecureProtocol = true }
            maven { url = uri(repo + "central/"); isAllowInsecureProtocol = true }
        } else {
            gradlePluginPortal()
            mavenCentral()
        }
    }
}
dependencyResolutionManagement {
    repositories {
        val repo = providers.gradleProperty("checkRepo").orNull
        if (repo != null) maven { url = uri(repo + "central/"); isAllowInsecureProtocol = true } else mavenCentral()
    }
}
rootProject.name = "cloud-check"
include(":core", ":ui")
