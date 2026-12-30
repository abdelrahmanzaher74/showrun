plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

application {
    mainClass = "io.github.abdelrahmanzaher74.showrun.fakerouter.FakeRouterKt"
}

dependencies {
    implementation(libs.sshd.core)
    runtimeOnly(libs.slf4j.nop)
}
