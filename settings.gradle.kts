pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/")
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("io.pfaulabs.jakiri") version "0.10.1"
}

rootProject.name = "pinpoint"
