plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":core:common"))
    testImplementation(libs.junit)
}

kotlin {
    jvmToolchain(21)
}
