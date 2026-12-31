pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://maven.kikugie.dev/releases") { name = "KikuGie Releases" }
    }
}

plugins {
    id("dev.kikugie.stonecutter") version "0.9.8"
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

val minecraftVersions = listOf("26.3", "26.4")

stonecutter {
    create(rootProject) {
        versions(*minecraftVersions.toTypedArray())
        vcsVersion = "26.3"
    }
}

if (file("testkit/settings.gradle.kts").exists()) {
    includeBuild("testkit") {
        dependencySubstitution {
            for (version in minecraftVersions) {
                substitute(module("dev.silentsean.mod:testkit-$version")).using(project(":$version"))
            }
        }
    }
}

rootProject.name = "sky-lineal-industry"
