plugins {
    id("com.android.library")
    `maven-publish`
}

group = "com.github.HassamTalha"
version = "1.0.0"

android {
    namespace = "com.hassamtalha.backgroundcheck"
    compileSdk = 37

    defaultConfig {
        minSdk = 24
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    publishing {
        singleVariant("release") { withSourcesJar() }
    }
}

kotlin {
    explicitApi()
}

// No dependencies: whatever your app uses, this cannot clash with it.
dependencies {
    compileOnly("androidx.annotation:annotation:1.9.1")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}

publishing {
    publications {
        register<MavenPublication>("release") {
            artifactId = "background-check"
            afterEvaluate { from(components["release"]) }
        }
    }
}
