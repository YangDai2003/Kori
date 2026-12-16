import org.gradle.internal.os.OperatingSystem
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.serialization)
    alias(libs.plugins.room)
    alias(libs.plugins.ksp)
}

val os: OperatingSystem = OperatingSystem.current()
val arch: String = System.getProperty("os.arch")
val isAarch64: Boolean = arch.contains("aarch64")

val platform =
    when {
        os.isWindows -> "win"
        os.isMacOsX -> "mac"
        else -> "linux"
    } + if (isAarch64) "-aarch64" else ""

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

kotlin {
    targets.configureEach {
        compilations.configureEach {
            compileTaskProvider.get().compilerOptions {
                freeCompilerArgs.add("-Xexpect-actual-classes")
            }
        }
    }

    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
    }

    android {
        namespace = "org.yangdai.kori"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
        androidResources {
            enable = true
        }
        withHostTest {}
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    sourceSets {
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.core.ktx)
            implementation(libs.androidx.biometric.compose)
            implementation(libs.androidx.documentfile)
            implementation(libs.androidx.browser)
            implementation(libs.androidx.glance)
            implementation(libs.androidx.glance.appwidget)
            implementation(libs.androidx.webkit)
        }
        commonMain.dependencies {
            implementation(libs.material.icons.extended)
            implementation(libs.components.resources)
            implementation(libs.ui.tooling.preview)
            implementation(libs.compose.material3)
            implementation(libs.androidx.window.core)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.androidx.navigation3.ui)
            implementation(libs.androidx.navigationevent.compose)
            implementation(libs.androidx.lifecycle.viewmodel.navigation3)

            implementation(libs.compose.adaptive)
            implementation(libs.compose.adaptive.navigation3)
            implementation(libs.compose.adaptive.layout)

            implementation(libs.androidx.room.runtime)
            implementation(libs.androidx.room.paging)
            implementation(libs.androidx.dataStore)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.androidx.sqlite.bundled)

            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.koin.compose.viewmodel.navigation)

            implementation(libs.coil.compose)
            implementation(libs.koog.agents)
            implementation(libs.koog.agents.additions)
            implementation(libs.kotlinx.datetime)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.ui.test)
        }
        iosMain.dependencies {}
        jvmMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
            implementation(libs.compose.material)
            implementation(libs.kotlinx.coroutines.swing)
            //noinspection UseTomlInstead,NewerVersionAvailable
            implementation("org.openjfx:javafx-base:${libs.versions.javafx.get()}:$platform")
            //noinspection NewerVersionAvailable,UseTomlInstead
            implementation("org.openjfx:javafx-graphics:${libs.versions.javafx.get()}:$platform")
            //noinspection NewerVersionAvailable,UseTomlInstead
            implementation("org.openjfx:javafx-controls:${libs.versions.javafx.get()}:$platform")
            //noinspection NewerVersionAvailable,UseTomlInstead
            implementation("org.openjfx:javafx-media:${libs.versions.javafx.get()}:$platform")
            //noinspection NewerVersionAvailable,UseTomlInstead
            implementation("org.openjfx:javafx-web:${libs.versions.javafx.get()}:$platform")
            //noinspection NewerVersionAvailable,UseTomlInstead
            implementation("org.openjfx:javafx-swing:${libs.versions.javafx.get()}:$platform")
        }
    }
}

compose {
    resources {
        publicResClass = true
    }
    dependencyCompatibility {
        // Coil 3.6.3 声明了较旧的 Skiko，Gradle 已解析到 Compose 使用的版本
        exclude("io.coil-kt.coil3")
    }
}

composeCompiler {
    reportsDestination = layout.buildDirectory.dir("compose_compiler")
    metricsDestination = layout.buildDirectory.dir("compose_compiler")
}

dependencies {
    androidRuntimeClasspath(libs.ui.tooling)
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspJvm", libs.androidx.room.compiler)
    add("kspIosSimulatorArm64", libs.androidx.room.compiler)
    add("kspIosArm64", libs.androidx.room.compiler)
}

room {
    schemaDirectory("$projectDir/schemas")
}
