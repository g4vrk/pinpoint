pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/")
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("io.pfaulabs.jakiri") version "0.5.4"
}

rootProject.name = "pinpoint"
