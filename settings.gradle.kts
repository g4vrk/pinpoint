pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/")
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("io.pfaulabs.jakiri") version "0.7.0"
}

rootProject.name = "pinpoint"
