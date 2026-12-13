plugins {
	alias(libs.plugins.aboutlibraries)
	alias(libs.plugins.android.application)
	alias(libs.plugins.kotlin.compose)
	alias(libs.plugins.kotlin.serialization)
}

java {
	toolchain {
		languageVersion.set(JavaLanguageVersion.of(21))
	}
}

// Kotlin compiler options (Kotlin support is built into the Android Gradle Plugin)
kotlin {
	jvmToolchain(21)

	compilerOptions {
		jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
		jvmDefault.set(org.jetbrains.kotlin.gradle.dsl.JvmDefaultMode.NO_COMPATIBILITY)
	}
}

android {
	namespace = "org.jellyfin.androidtv"

	compileSdk {
		fromVersionCatalog(libs.versions.android.compileSdk)
	}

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
		resValues = true
	}

	compileOptions {
		isCoreLibraryDesugaringEnabled = true
		sourceCompatibility = JavaVersion.VERSION_21
		targetCompatibility = JavaVersion.VERSION_21
	}

	// Release signing key, for local builds: the environment variables DUNE_KEYSTORE_FILE, DUNE_KEYSTORE_PASSWORD and
	// optionally DUNE_KEY_ALIAS. Without them, release builds stay unsigned. CI builds unsigned APKs, and its release
	// job signs them outside Gradle with the same settings (.github/scripts/sign-apk.sh).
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

		// The key of the test app (the candidate build type), from DUNE_TEST_KEYSTORE_FILE and
		// DUNE_TEST_KEYSTORE_PASSWORD. Without them it is signed with the debug key.
		val testKeystoreFile = project.getProperty("dune.test.keystore.file")
		if (testKeystoreFile != null) {
			create("test") {
				storeFile = file(testKeystoreFile)
				storePassword = project.getProperty("dune.test.keystore.password")
				keyAlias = "dune-test"
				keyPassword = project.getProperty("dune.test.keystore.password")
			}
		}
	}

	buildTypes {
		release {
			isMinifyEnabled = false

			signingConfig = signingConfigs.findByName("release")

			// Set flavored application name
			resValue("string", "app_name", "@string/app_name_release")

			buildConfigField("boolean", "DEVELOPMENT", "false")
		}

		debug {
			// Use different application id to run release and debug at the same time
			applicationIdSuffix = ".debug"

			// Set flavored application name
			resValue("string", "app_name", "@string/app_name_debug")

			buildConfigField("boolean", "DEVELOPMENT", (defaultConfig.versionCode!! < 100).toString())
		}

		// A release build for testing on a TV before a release: it installs next to the released app as "DUNE Test",
		// with its own sign-in and settings
		create("candidate") {
			initWith(getByName("release"))
			applicationIdSuffix = ".test"
			signingConfig = signingConfigs.findByName("test") ?: signingConfigs.getByName("debug")
			resValue("string", "app_name", "DUNE Test")
			matchingFallbacks += listOf("release")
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

	packaging {
		jniLibs {
			// Keep the native libraries compressed in the APK and unpacked on install, as with minSdk 21. With
			// minSdk 23 or higher AGP stores them uncompressed by default, which makes this APK, with the libraries
			// for four ABIs, about 12 MB larger.
			useLegacyPackaging = true
		}
	}

	lint {
		lintConfig = file("$rootDir/android-lint.xml")
		abortOnError = false
		checkDependencies = true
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

			// The tests in the servertest package need a new Jellyfin server and run on their own, when its address
			// is given in DUNE_SERVERTESTS_URL or -Pdune.servertests.url (the server-tests job in
			// .github/workflows/build.yml)
			val serverTestsUrl = project.getProperty("dune.servertests.url")
			if (serverTestsUrl == null) {
				it.exclude("**/servertest/**")
			} else {
				it.include("**/servertest/**")
				it.systemProperty("dune.servertests.url", serverTestsUrl)
			}
		}
	}
}

androidComponents {
	// Configure output file names for APKs, e.g. Dune.androidtv-0.1.2.apk
	onVariants { variant ->
		variant.outputs.forEach { output ->
			output.outputFileName.set(output.versionName.map { versionName -> "Dune.androidtv-$versionName.apk" })
		}
	}
}

dependencies {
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
	implementation(libs.androidx.cardview)
	implementation(libs.androidx.startup)
	implementation(libs.bundles.androidx.compose)
	// Compose's tooling, with the activity Android Studio uses to run previews, only in debug builds
	debugImplementation(libs.androidx.compose.ui.tooling)
	implementation(libs.androidx.compose.material)
	implementation(libs.androidx.compose.material.icons.core)
	implementation(libs.androidx.compose.material3)
	implementation(libs.androidx.tv.material)
	implementation(libs.androidx.palette)

	// Dependency Injection
	implementation(libs.bundles.koin)

	// Media players
	implementation(libs.androidx.media3.exoplayer)
	implementation(libs.androidx.media3.datasource.okhttp)
	implementation(libs.androidx.media3.exoplayer.hls)
	implementation(libs.androidx.media3.ui)
	implementation(libs.androidx.media3.ui.compose)
	implementation(libs.jellyfin.androidx.media3.ffmpeg.decoder)
	implementation(libs.libass.media3)

	// Markdown
	implementation(libs.bundles.markwon)

	// Image utility
	implementation(libs.bundles.coil)

	// Crash Reporting
	implementation(libs.bundles.acra)

	// Licenses
	implementation(libs.aboutlibraries)

	// Logging
	implementation(libs.timber)
	implementation(libs.slf4j.timber)

	// Network
	implementation(libs.okhttp)

	coreLibraryDesugaring(libs.android.desugar)

	// Testing
	testImplementation(libs.kotest.runner.junit5)
	testImplementation(libs.kotest.assertions)
	testImplementation(libs.mockk)
	testImplementation(libs.kotlinx.coroutines.test)

	// Screenshot tests (Roborazzi on Robolectric, JUnit 4 tests run by the JUnit Platform)
	testImplementation(libs.roborazzi)
	testImplementation(libs.robolectric)
	testImplementation(libs.androidx.compose.ui.test.junit4)
	testImplementation(libs.junit4)
	testRuntimeOnly(libs.junit.vintage.engine)
	debugImplementation(libs.androidx.compose.ui.test.manifest)
}
