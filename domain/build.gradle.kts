import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

// :app finds this build by the name "com.micon:domain".
group = "com.micon"

// Java 17 bytecode, the same level as the Android app.
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    // "api": Flow is part of the SpeechToText interface, so :app sees it too.
    api(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.kotlin.test)
}

// The lesson files live in the app's assets. The tests read them from there,
// so every lesson file is checked on any machine, without Android.
val coursesDir = layout.projectDirectory.dir("../app/src/main/assets/courses")

tasks.test {
    useJUnitPlatform()
    inputs.dir(coursesDir).withPropertyName("courses")
    systemProperty("micon.coursesDir", coursesDir.asFile.absolutePath)
}
