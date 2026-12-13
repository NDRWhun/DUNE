// Writes every project's fully resolved dependency graph into Gradle lock files, so CI can check each library and
// Gradle plugin version against OSV (see the dependencies job in .github/workflows/build.yml):
// - gradle.lockfile in each project, with the libraries of all its configurations (app, tests and build tools)
// - buildscript-gradle.lockfile, with the Gradle plugins and their dependencies
//
// ./gradlew --init-script .github/scripts/lock-dependencies.init.gradle.kts resolveAndLockAll --write-locks
//
// The lock files are only written in CI and not committed. Regular builds don't use this script.

allprojects {
	buildscript.configurations.named("classpath") {
		resolutionStrategy.activateDependencyLocking()
	}

	dependencyLocking {
		lockAllConfigurations()
	}

	tasks.register("resolveAndLockAll") {
		notCompatibleWithConfigurationCache("Resolves the project's configurations when it runs")

		doFirst {
			require(gradle.startParameter.isWriteDependencyLocks) { "Run $path with --write-locks" }
		}

		doLast {
			val unresolved = configurations
				.filter { it.isCanBeResolved }
				.flatMap { configuration ->
					configuration.incoming.resolutionResult.allDependencies
						.filterIsInstance<org.gradle.api.artifacts.result.UnresolvedDependencyResult>()
						.map { "${configuration.name}: ${it.attempted.displayName}" }
				}

			// A dependency that could not be resolved would be missing from the scan
			check(unresolved.isEmpty()) {
				"$path could not resolve these dependencies:\n" + unresolved.distinct().joinToString("\n")
			}
		}
	}
}
