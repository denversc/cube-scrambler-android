import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins { alias(libs.plugins.kotlin.jvm) }

java {
  sourceCompatibility = JavaVersion.VERSION_25
  targetCompatibility = JavaVersion.VERSION_25
}

kotlin {
  compilerOptions {
    jvmTarget.set(JvmTarget.JVM_25)
  }
}

dependencies {
  testImplementation(libs.junit)
  testImplementation(libs.kotest.assertions.core)
}
