plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.nuvi.staylynf.core.sync"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 24
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:model"))
    implementation(project(":core:database"))
    implementation(project(":core:network"))

    api(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.junit)
}
