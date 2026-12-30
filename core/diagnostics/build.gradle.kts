plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:compatibility"))
    implementation(project(":core:session"))
    testImplementation(libs.junit)
}
