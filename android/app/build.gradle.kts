plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// 버전은 gradle.properties의 muplVersion(x.y.z) 한 곳에서만 정한다. 규칙은 README "Versioning".
val muplVersion: String = providers.gradleProperty("muplVersion").get()
val muplVersionCode: Int = run {
    val parts = Regex("""(\d+)\.(\d+)\.(\d+)""").matchEntire(muplVersion)?.destructured?.toList()?.map(String::toInt)
        ?: error("muplVersion must be x.y.z, got '$muplVersion'")
    val (x, y, z) = parts
    require(y < 100 && z < 100) { "muplVersion $muplVersion: y and z must be < 100 for versionCode" }
    x * 10000 + y * 100 + z
}

// 앱 안 언어 선택 목록: values-*/strings.xml 폴더에서 자동으로 만든다 (번역 기여자는 폴더만 추가).
// 폴더 이름(ko, pt-rBR, b+sr+Latn) → BCP 47 태그(ko, pt-BR, sr-Latn). values/ 는 영어(resources.properties).
val supportedLocales: List<String> = listOf("en") + file("src/main/res").listFiles().orEmpty()
    .filter { it.isDirectory && it.name.startsWith("values-") && File(it, "strings.xml").isFile }
    .mapNotNull { dir ->
        val q = dir.name.removePrefix("values-")
        when {
            q.startsWith("b+") -> q.removePrefix("b+").replace('+', '-')
            Regex("""[a-z]{2,3}""").matches(q) -> q
            Regex("""[a-z]{2,3}-r[A-Z]{2}""").matches(q) -> q.replace("-r", "-")
            else -> null // values-night 등 언어가 아닌 qualifier
        }
    }
    .sorted()

android {
    namespace = "org.mupl.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "org.mupl.app"
        minSdk = 26
        targetSdk = 37
        versionCode = muplVersionCode
        versionName = muplVersion
        buildConfigField(
            "String[]", "SUPPORTED_LOCALES",
            supportedLocales.joinToString(prefix = "{", postfix = "}") { "\"$it\"" },
        )
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // 개인 설치용: release도 debug 키로 서명. 배포 시 별도 keystore로 교체.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        // values-*/strings.xml 폴더에서 지원 언어 목록(locales_config)을 자동 생성.
        // 번역 기여자는 폴더 하나만 추가하면 Android 13+ 앱별 언어 설정에 나타난다.
        generateLocaleConfig = true
    }

    lint {
        // 일부만 번역된 언어도 받는다: 빠진 키는 영어(values/)로 대체된다.
        // 기본 언어에 없는 키(ExtraTranslation)와 형식 오류는 그대로 오류.
        warning += "MissingTranslation"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.compose.ui.tooling.preview)

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.datasource.okhttp)
    implementation(libs.media3.extractor)

    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.coil.compose)
    implementation(libs.coil.okhttp)

    testImplementation(libs.junit)
}
