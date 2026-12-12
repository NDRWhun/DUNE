plugins {
	id("com.android.application")
	kotlin("android")
	alias(libs.plugins.kotlin.serialization)
	alias(libs.plugins.kotlin.compose)
	alias(libs.plugins.aboutlibraries)
}

java {
	toolchain {
		languageVersion.set(JavaLanguageVersion.of(21))
	}
}

android {
	namespace = "org.jellyfin.androidtv"
	compileSdk = libs.versions.android.compileSdk.get().toInt()

	defaultConfig {
		minSdk = libs.versions.android.minSdk.get().toInt()
		targetSdk = libs.versions.android.targetSdk.get().toInt()

		// Release version
		applicationId = "dune.enhanced.tv"
		versionName = project.getVersionName()
		versionCode = getVersionCode(versionName!!)
	}

	buildFeatures {
		buildConfig = true
		viewBinding = true
		compose = true
		dataBinding = true
	}

	compileOptions {
		isCoreLibraryDesugaringEnabled = true
		sourceCompatibility = JavaVersion.VERSION_21
		targetCompatibility = JavaVersion.VERSION_21
	}

	// Configure Kotlin compiler options
	kotlin {
		jvmToolchain(21)
	}

	tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
		compilerOptions {
			jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
			freeCompilerArgs.add("-Xjvm-default=all")
		}
	}

	// Release signing key. CI passes it in through environment variables (see .github/workflows/build.yml):
	// DUNE_KEYSTORE_FILE, DUNE_KEYSTORE_PASSWORD and optionally DUNE_KEY_ALIAS. Without them, release builds stay unsigned.
	signingConfigs {
		val keystoreFile = project.getProperty("dune.keystore.file")
		if (keystoreFile != null) {
			create("release") {
				storeFile = file(keystoreFile)
				storePassword = project.getProperty("dune.keystore.password")
				keyAlias = project.getProperty("dune.key.alias") ?: "dune"
				keyPassword = project.getProperty("dune.keystore.password")
			}
		}
	}

	buildTypes {
		val release by getting {
			isMinifyEnabled = false

			signingConfig = signingConfigs.findByName("release")

			// Set flavored application name
			resValue("string", "app_name", "@string/app_name_release")

			buildConfigField("boolean", "DEVELOPMENT", "false")
		}

		val debug by getting {
			// Use different application id to run release and debug at the same time
			applicationIdSuffix = ".debug"

			// Set flavored application name
			resValue("string", "app_name", "@string/app_name_debug")

			buildConfigField("boolean", "DEVELOPMENT", (defaultConfig.versionCode!! < 100).toString())
		}
	}

	// Define a build flavor for the enhanced version that can be installed alongside the original
	flavorDimensions += listOf("variant")
	productFlavors {
		create("standard") {
			dimension = "variant"
			// Uses default applicationId
		}

		create("enhanced") {
			dimension = "variant"
			applicationId = "Dune.enhanced.tv"

			// The version comes from defaultConfig (JELLYFIN_VERSION, set by CI from the git tag)

			// Set app name for the enhanced version
			resValue("string", "app_name_release", "DUNE")

			// Add required string resources that are referenced in XML files
			resValue("string", "app_id", applicationId!!)
			resValue("string", "app_search_suggest_authority", "${applicationId}.content")
			resValue("string", "app_search_suggest_intent_data", "content://${applicationId}.content/intent")
		}
	}

	lint {
		lintConfig = file("$rootDir/android-lint.xml")
		abortOnError = false
		sarifReport = true
		checkDependencies = true
	}

	// Configure output file names for APKs, e.g. Dune.androidtv-0.1.2.apk
	applicationVariants.all {
		val variant = this
		variant.outputs.all {
			val output = this as com.android.build.gradle.internal.api.BaseVariantOutputImpl
			output.outputFileName = "Dune.androidtv-${variant.versionName}.apk"
		}
	}

	// The screenshot tests of the home looks only run with -Pscreenshots (the screenshots job in CI), and then
	// nothing else runs. They need the app resources; the other unit tests don't, and skip them.
	val screenshotTests = project.hasProperty("screenshots")
	testOptions.unitTests.isIncludeAndroidResources = screenshotTests

	testOptions.unitTests.all {
		if (screenshotTests) {
			// The screenshot tests are JUnit 4 tests. They are picked by file name instead of with --tests,
			// because kotest fails on the specs that a --tests filter leaves out.
			it.useJUnitPlatform { excludeEngines("kotest") }
			it.include("**/*ScreenshotTests*")
			it.systemProperty("roborazzi.test.record", "true")
			it.systemProperty("robolectric.graphicsMode", "NATIVE")
			it.maxHeapSize = "2g"
		} else {
			it.useJUnitPlatform()
			it.exclude("**/*ScreenshotTest*")
		}
	}
}

val versionTxt by tasks.registering {
	val path = layout.buildDirectory.asFile.get().resolve("version.txt")

	doLast {
		val versionString = "v${android.defaultConfig.versionName}=${android.defaultConfig.versionCode}"
		logger.info("Writing [$versionString] to $path")
		path.writeText("$versionString\n")
	}
}

// Simple task to build the enhanced version
tasks.register("buildEnhanced") {
	group = "build"
	description = "Builds the enhanced version with package ID: Dune.enhanced.tv"
	dependsOn("assembleEnhancedRelease")
	doLast {
		println("\nBuilding Enhanced version with:")
		println("Package ID: Dune.enhanced.tv")
		println("Version: ${android.defaultConfig.versionName}")
		println("App Name: DUNE")
		println("Filename: Dune.androidtv-${android.defaultConfig.versionName}.apk")
		println("The APK will be available in: app/build/outputs/apk/enhanced/release/")
	}
}



dependencies {
	implementation("androidx.compose.material:material:1.5.0")
	// Jellyfin
	implementation(projects.playback.core)
	implementation(projects.playback.jellyfin)
	implementation(projects.playback.media3.exoplayer)
	implementation(projects.playback.media3.session)
	implementation(projects.preference)
	implementation(libs.jellyfin.sdk) {
		// Change version if desired
		val sdkVersion = findProperty("sdk.version")?.toString()
		when (sdkVersion) {
			"local" -> version { strictly("latest-SNAPSHOT") }
			"snapshot" -> version { strictly("master-SNAPSHOT") }
			"unstable-snapshot" -> version { strictly("openapi-unstable-SNAPSHOT") }
		}
	}

	// Kotlin
	implementation(libs.kotlinx.coroutines)
	implementation(libs.kotlinx.serialization.json)
	implementation(kotlin("reflect"))

	// Android(x)
	implementation(libs.androidx.core)
	implementation(libs.androidx.activity)
	implementation(libs.androidx.fragment)
	implementation(libs.androidx.fragment.compose)
	implementation(libs.androidx.leanback.core)
	implementation(libs.androidx.leanback.preference)
	implementation(libs.androidx.preference)
	implementation(libs.androidx.appcompat)
	implementation(libs.androidx.tvprovider)
	implementation(libs.androidx.constraintlayout)
	implementation(libs.androidx.recyclerview)
	implementation(libs.androidx.work.runtime)
	implementation(libs.bundles.androidx.lifecycle)
	implementation(libs.androidx.window)
	implementation(libs.androidx.cardview)
	implementation(libs.androidx.startup)
	implementation(libs.bundles.androidx.compose)
	implementation("androidx.tv:tv-material:1.0.0")
	implementation("androidx.palette:palette:1.0.0")
	implementation("androidx.compose.material3:material3:1.2.1")
	implementation("androidx.compose.material:material-icons-extended")

	// Dependency Injection
	implementation(libs.bundles.koin)

	// Media players
	implementation(libs.androidx.media3.exoplayer)
	implementation(libs.androidx.media3.datasource.okhttp)
	implementation(libs.androidx.media3.exoplayer.hls)
	implementation(libs.androidx.media3.ui)
	implementation(libs.jellyfin.androidx.media3.ffmpeg.decoder)
	implementation(libs.libass.media3)

	// Markdown
	implementation(libs.bundles.markwon)

	// Logging
	implementation(libs.timber)
	implementation(libs.slf4j.timber)

	// Image utility
	implementation(libs.bundles.coil)
	implementation("com.github.bumptech.glide:glide:4.16.0")

	// GIF support
	implementation("pl.droidsonroids.gif:android-gif-drawable:1.2.28")

	// Crash Reporting
	implementation(libs.bundles.acra)

	// Licenses
	implementation(libs.aboutlibraries)

	// Logging
	implementation(libs.timber)
	implementation(libs.slf4j.timber)

	// Network
	implementation("com.squareup.okhttp3:okhttp:4.11.0")
    implementation(libs.androidx.foundation.android)

	coreLibraryDesugaring(libs.android.desugar)

	// Testing
	testImplementation(libs.kotest.runner.junit5)
	testImplementation(libs.kotest.assertions)
	testImplementation(libs.mockk)

	// Screenshot tests (Roborazzi on Robolectric, JUnit 4 tests run by the JUnit Platform)
	testImplementation("io.github.takahirom.roborazzi:roborazzi:1.52.0")
	testImplementation("org.robolectric:robolectric:4.16")
	testImplementation("androidx.compose.ui:ui-test-junit4:1.8.0")
	testImplementation("junit:junit:4.13.2")
	testRuntimeOnly("org.junit.vintage:junit-vintage-engine:5.13.4")
	debugImplementation("androidx.compose.ui:ui-test-manifest:1.8.0")
}
