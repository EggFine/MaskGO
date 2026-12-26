pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id in setOf("com.android.application", "com.android.library")) {
                useModule("com.android.tools.build:gradle:9.5.2")
            }
        }
    }
    plugins {
        id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "MaskGO"
include(":app")

// Use the exact submodule by default. For local development, pass -PshadowUiPath=../shadow-ui.
val shadowUi = providers.gradleProperty("shadowUiPath").orNull?.let { file(it) }
    ?: file("vendor/shadow-ui").takeIf { it.resolve("settings.gradle.kts").isFile }
    ?: file("../shadow-ui")
check(shadowUi.resolve("settings.gradle.kts").isFile) {
    "Missing shadow-ui. Run git submodule update --init --recursive or set -PshadowUiPath=..."
}
includeBuild(shadowUi) {
    dependencySubstitution {
        substitute(module("com.eggfine.shadow:shadow-ui")).using(project(":"))
    }
}
