import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Pure Kotlin: the browse tree, search, voice requests and resumption are tested on the plain JVM.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
}

dependencies {
    testImplementation(libs.junit)
}
