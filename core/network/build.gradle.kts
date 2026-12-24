// Explicit import: inside a Gradle Kotlin DSL build script the name `java`
// resolves to the JavaPluginExtension accessor, which shadows the `java`
// package. Importing the type directly is what makes this compile.
import java.util.Properties

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

// Supabase project config comes from local.properties (git-ignored) with
// safe defaults so the project builds before the backend is set up.
//
// Note the blank check. Properties.getProperty(key, default) only falls back to
// the default when the key is ABSENT -- a line reading `SUPABASE_URL=` gives an
// empty string instead, which is exactly what CI writes when the repository
// variables have not been set. That empty string then reached Retrofit, which
// throws IllegalArgumentException("Expected URL scheme 'http' or 'https'") while
// Hilt was still building the object graph, and the app died on launch before
// it could show its "connect your backend" screen.
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

/** The configured value, or [default] when the key is absent *or blank*. */
fun configured(key: String, default: String): String =
    localProps.getProperty(key)?.trim()?.takeIf { it.isNotEmpty() } ?: default

android {
    namespace = "com.velora.core.network"
    compileSdk = 36

    defaultConfig {
        minSdk = 24
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField(
            "String",
            "SUPABASE_URL",
            "\"${configured("SUPABASE_URL", "https://placeholder.supabase.co")}\""
        )
        buildConfigField(
            "String",
            "SUPABASE_ANON_KEY",
            "\"${configured("SUPABASE_ANON_KEY", "")}\""
        )
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:domain"))

    // api, not implementation: the service interfaces in this module expose
    // Retrofit's annotations and throw retrofit2.HttpException, the OkHttp
    // client is injected by the data layer (downloads, Realtime), and the Json
    // instance is provided through Hilt to the data layer.
    api(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    api(libs.okhttp)
    implementation(libs.okhttp.logging)
    api(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
