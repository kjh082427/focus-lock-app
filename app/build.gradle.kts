plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "app.focuslock"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.focuslock"
        minSdk = 34
        targetSdk = 35
        versionCode = 3
        versionName = "2.1"
        manifestPlaceholders["appLabel"] = "집중 잠금"
        buildConfigField("boolean", "DEV", "false")
        // 업데이트 흐름을 로컬 서버로 시험할 때만 -PupdateUrl=... 로 바꾼다.
        val updateUrl = (project.findProperty("updateUrl") as String?)
            ?: "https://api.github.com/repos/kjh082427/focus-lock-app/releases/latest"
        buildConfigField("String", "UPDATE_URL", "\"$updateUrl\"")
    }

    buildTypes {
        release {
            // 업데이트 설치 시 데이터가 유지되도록 debug 서명을 그대로 쓴다.
            // 주의: ~/.android/debug.keystore 를 반드시 백업할 것(잃으면 덮어쓰기 설치 불가).
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    buildTypes {
        // 개발자용: 처음 설정 없이 바로 열리고 캐시가 넉넉하다. 패키지가 달라 배포용과 나란히 설치된다.
        create("dev") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            manifestPlaceholders["appLabel"] = "집중 잠금 DEV"
            buildConfigField("boolean", "DEV", "true")
            matchingFallbacks += "debug"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    testOptions { unitTests.isIncludeAndroidResources = true }
    // Robolectric 마이그레이션 테스트가 스키마 JSON을 읽도록. 단위 테스트는 test가 아니라 debug assets를 쓴다(release APK에는 안 들어감).
    sourceSets { getByName("debug").assets.srcDir("$projectDir/schemas") }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    val room = "2.6.1"
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.room:room-runtime:$room")
    implementation("androidx.room:room-ktx:$room")
    ksp("androidx.room:room-compiler:$room")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.room:room-testing:$room")
}
