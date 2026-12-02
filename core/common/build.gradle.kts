plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(libs.kotlinx.serialization.core)
    testImplementation(libs.junit)
}

kotlin {
    jvmToolchain(21)
}
