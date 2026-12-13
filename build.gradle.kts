plugins {
	alias(libs.plugins.android.application) apply false
	alias(libs.plugins.android.library) apply false
	alias(libs.plugins.detekt)
	java
}

buildscript {
	dependencies {
		classpath(libs.kotlin.gradle)

		// The build tools' own libraries, see dependencyFixes below
		constraints {
			for (fix in libs.bundles.dependency.fixes.get()) {
				add("classpath", "${fix.module}:${fix.versionConstraint.requiredVersion}")
			}
		}
	}
}

// Minimum versions for libraries that come in through other dependencies, the build tools and lint, with known
// vulnerabilities fixed: the dependency-fixes bundle in gradle/libs.versions.toml. As constraints they only raise
// versions, and only of libraries that are in the dependency graph anyway. CI checks every resolved dependency for
// known vulnerabilities (the dependencies job in .github/workflows/build.yml).
val dependencyFixes = libs.bundles.dependency.fixes.get().map { "${it.module}:${it.versionConstraint.requiredVersion}" }

allprojects {
	val constraintHandler = dependencies.constraints

	configurations.configureEach {
		if (isCanBeDeclared) {
			for (fix in dependencyFixes) dependencyConstraints.add(constraintHandler.create(fix))
		}
	}
}

java {
	toolchain {
		languageVersion.set(JavaLanguageVersion.of(21))
	}
}

detekt {
	buildUponDefaultConfig = true
	ignoreFailures = true
	config.setFrom(files("$rootDir/detekt.yaml"))
	basePath = rootDir.absolutePath
	parallel = true

	source.setFrom(fileTree(projectDir) {
		include("**/*.kt", "**/*.kts")
		exclude("**/build/**")
	})
}

tasks.withType<io.gitlab.arturbosch.detekt.Detekt> {
	reports {
		sarif.required.set(true)
	}
}

tasks.withType<Test> {
	// Ensure Junit emits the full stack trace when a unit test fails through gradle
	useJUnit()

	testLogging {
		events(
			org.gradle.api.tasks.testing.logging.TestLogEvent.FAILED,
			org.gradle.api.tasks.testing.logging.TestLogEvent.STANDARD_ERROR,
			org.gradle.api.tasks.testing.logging.TestLogEvent.SKIPPED
		)
		exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
		showExceptions = true
		showCauses = true
		showStackTraces = true
	}
}
