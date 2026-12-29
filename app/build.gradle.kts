import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.options.Option

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
}

val buildTimeSourceRaw = providers.gradleProperty("cubeScramblerBuildTime").orElse("0").get().trim()
val buildTimeInstant: Instant =
  when {
    buildTimeSourceRaw.isEmpty() ->
      throw GradleException(
        "cubeScramblerBuildTime must not be blank; expected 'now', epoch millis, or ISO-8601 instant",
      )
    buildTimeSourceRaw == "now" -> Instant.now()
    else ->
      buildTimeSourceRaw.toLongOrNull()?.let(Instant::ofEpochMilli)
        ?: try {
          Instant.parse(buildTimeSourceRaw)
        } catch (e: DateTimeParseException) {
          throw GradleException(
            "Invalid cubeScramblerBuildTime '$buildTimeSourceRaw'; expected 'now', " +
              "a 64-bit signed epoch millisecond integer, or an ISO-8601 instant (e.g. 2026-12-27T06:20:06Z)",
            e,
          )
        }
  }
val formattedBuildTimeUtc: String =
  DateTimeFormatter.ofPattern("MMM d, yyyy HH:mm 'UTC'", Locale.US)
    .withZone(ZoneOffset.UTC)
    .format(buildTimeInstant)

android {
  namespace = "com.cubescrambler.app"
  compileSdk {
    version =
      release(37) {
        minorApiLevel = 1
      }
  }

  defaultConfig {
    applicationId = "com.cubescrambler.app"
    minSdk = 37
    targetSdk = 37
    versionCode = 2_002_001
    versionName = "2.2.1-dev2"
    buildConfigField("String", "BUILD_TIME_UTC", "\"$formattedBuildTimeUtc\"")

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        "proguard-rules.pro",
      )
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
  }

  buildFeatures {
    compose = true
    buildConfig = true
  }

  lint {
    warningsAsErrors = true
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  jvmToolchain {
    languageVersion.set(JavaLanguageVersion.of(25))
    vendor.set(JvmVendorSpec.ADOPTIUM)
  }
}

dependencies {
  implementation(project(":cube"))

  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.datastore.preferences)

  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)

  testImplementation(libs.junit)
  testImplementation(libs.kotest.assertions.core)
  testImplementation(libs.kotlinx.coroutines.test)

  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.kotest.assertions.core)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)

  debugImplementation(libs.androidx.compose.ui.tooling)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
}

abstract class ExportReleaseMetadataTask : DefaultTask() {
  @get:Input abstract val appVersionName: Property<String>

  @get:Input abstract val appVersionCode: Property<Int>

  @get:Input
  @get:Option(
    option = "release-metadata-forbid-dev",
    description = "Require versionName to match strict X.Y.Z semver with no pre-release suffix.",
  )
  abstract val forbidDev: Property<Boolean>

  @get:Internal
  @get:Option(
    option = "release-metadata-output-file",
    description = "Append key=value metadata to this file instead of printing to stdout.",
  )
  abstract val outputFile: Property<String>

  init {
    forbidDev.convention(false)
  }

  @TaskAction
  fun exportMetadata() {
    val versionName = appVersionName.get()
    val versionCode = appVersionCode.get()

    if (versionName.isBlank() || versionName.contains('\r') || versionName.contains('\n')) {
      throw GradleException("versionName must be non-blank and single-line; got: $versionName")
    }
    val semverMatch =
      Regex("""^(\d+)\.(\d+)\.(\d+)(?:-.+)?$""").matchEntire(versionName)
        ?: throw GradleException(
          "versionName must match X.Y.Z or X.Y.Z-<suffix>; got: $versionName",
        )
    if (forbidDev.get() && !Regex("""^\d+\.\d+\.\d+$""").matches(versionName)) {
      throw GradleException(
        "versionName must match X.Y.Z (no -dev or pre-release suffix); got: $versionName",
      )
    }
    if (versionCode <= 0) {
      throw GradleException("versionCode must be a positive integer; got: $versionCode")
    }
    val major = semverMatch.groupValues[1].toLong()
    val minor = semverMatch.groupValues[2].toLong()
    val patch = semverMatch.groupValues[3].toLong()
    if (minor >= 1_000L || patch >= 1_000L) {
      throw GradleException(
        "versionName minor and patch components must be < 1000 for versionCode formula; got: $versionName",
      )
    }
    val expectedVersionCode = major * 1_000_000L + minor * 1_000L + patch
    if (versionCode.toLong() != expectedVersionCode) {
      throw GradleException(
        "versionCode ($versionCode) does not match versionName ($versionName); " +
          "expected $expectedVersionCode (major * 1_000_000 + minor * 1_000 + patch)",
      )
    }

    val payload = "version=$versionName\nversion-code=$versionCode\n"
    val rawPath = outputFile.orNull
    if (!rawPath.isNullOrBlank()) {
      val path = Path.of(rawPath)
      path.parent?.let { Files.createDirectories(it) }
      Files.writeString(
        path,
        payload,
        StandardCharsets.UTF_8,
        StandardOpenOption.CREATE,
        StandardOpenOption.APPEND,
      )
    } else {
      print(payload)
    }
  }
}

tasks.register<ExportReleaseMetadataTask>("exportReleaseMetadata") {
  group = "help"
  description = "Exports release versionName and versionCode for CI."
  outputs.upToDateWhen { false }
  appVersionName.set(requireNotNull(android.defaultConfig.versionName))
  appVersionCode.set(requireNotNull(android.defaultConfig.versionCode))
}
