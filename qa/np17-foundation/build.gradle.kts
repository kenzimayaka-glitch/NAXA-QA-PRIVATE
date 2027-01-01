import java.security.MessageDigest
plugins {
    id("com.android.application") version "9.7.0-alpha03"
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.20-Beta1"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.5.20-Beta1"
}
android {
    namespace = "sample.preview"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        targetSdk = 35
    }
    testOptions { unitTests.isIncludeAndroidResources = true }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    androidTestImplementation("androidx.test:runner:1.8.0-alpha04")
    androidTestImplementation("androidx.test.ext:junit:1.4.0-alpha04")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.14.0-alpha03")
    implementation("androidx.compose.material:material-icons-extended:1.7.8")
    testImplementation("androidx.compose.ui:ui-test-junit4:1.14.0-alpha03")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.14.0-alpha03")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("androidx.test:core:1.8.0-alpha04")
    implementation(platform("androidx.compose:compose-bom-alpha:2026.12.01"))
    implementation("androidx.activity:activity-compose:1.14.0-alpha03")
    implementation("androidx.navigation3:navigation3-runtime:1.3.0-alpha07")
    implementation("androidx.navigation3:navigation3-ui:1.3.0-alpha07")
    implementation("androidx.compose.material3:material3:1.6.0-alpha03")
    implementation("androidx.compose.material3.adaptive:adaptive:1.4.0-alpha03")
    implementation("androidx.compose.material:material-icons-extended:1.7.8")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.12.0-rc01")
    implementation("androidx.savedstate:savedstate:1.6.0-rc01")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    listOf("animation:animation","animation:animation-core","animation:animation-graphics","ui:ui","foundation:foundation","runtime:runtime","runtime:runtime-saveable").forEach {
        implementation("androidx.compose.$it:1.14.0-alpha03")
    }
}
tasks.register("versions") {
    doLast {
        configurations.getByName("releaseRuntimeClasspath").resolvedConfiguration.resolvedArtifacts.sortedBy { it.name }.forEach {
            val hash = MessageDigest.getInstance("SHA-256").digest(it.file.readBytes()).joinToString("") { b -> "%02x".format(b) }
            println("DEP ${it.moduleVersion.id} $hash")
        }
    }
}

tasks.withType<Test>().configureEach {
    javaLauncher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(21)) })
    maxHeapSize = "2600m"
    testLogging { showStandardStreams=true; events("passed","failed","skipped"); exceptionFormat=org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
}
