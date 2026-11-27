import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
}

// ---------------------------------------------------------------------------
// 发布签名：把 keystore.properties 放在工程根目录（不要提交到 git），内容形如：
//   storeFile=../cubeassist-release.jks
//   storePassword=你的密码
//   keyAlias=cubeassist
//   keyPassword=你的密码
// 文件存在时 release 构建会自动签名；不存在时 release 构建产出未签名 APK。
// ---------------------------------------------------------------------------
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) {
        FileInputStream(keystorePropsFile).use { load(it) }
    }
}

android {
    namespace = "com.cubeassist"
    // 实测用 compileSdk 35 编译通过（AGP 8.7.2）。
    // 依赖要求的最低编译版本：material 1.11 → 34、appcompat 1.6.1 → 33，所以 34/35 都可以。
    compileSdk = 35

    defaultConfig {
        applicationId = "com.cubeassist"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        if (keystorePropsFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // 求解器是通过反射调用的（cs.min2phase.Search），若开启混淆必须保留该类名，
            // proguard-rules.pro 里已经加了 -keep。这里默认不混淆，最省事。
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (keystorePropsFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        viewBinding = false
    }

    packaging {
        resources {
            excludes += setOf("META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*")
        }
    }
}

dependencies {
    implementation("androidx.core:core:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")

    // 摄像头：CameraX。只用 Preview + ImageCapture，不依赖 OpenCV。
    val camerax = "1.3.4"
    implementation("androidx.camera:camera-core:$camerax")
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-view:$camerax")

    // 求解器（二选一，详见 docs/03-最小可行改造.md）：
    // A) 把上游工程的 app/src/main/java/cs 目录复制过来（源码方式，默认推荐）
    // B) 把 Kociemba 官方的 twophase.jar 放到 app/libs/ 并取消下面这行注释
    // implementation(files("libs/twophase.jar"))

    testImplementation("junit:junit:4.13.2")
}