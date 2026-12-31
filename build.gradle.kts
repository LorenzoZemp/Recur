import org.gradle.api.artifacts.result.UnresolvedDependencyResult

buildscript {
    configurations.classpath { resolutionStrategy.activateDependencyLocking() }
}

// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}

// The root script classpath is already resolved when this block runs.
subprojects {
    buildscript.configurations.named("classpath") {
        resolutionStrategy.activateDependencyLocking()
    }
}

allprojects {
    dependencyLocking {
        lockAllConfigurations()
        lockMode.set(LockMode.STRICT)
    }
}

tasks.register("verifyLocks") {
    // AGP creates the androidApis configuration lazily during resource processing.
    dependsOn(":app:parseDebugLocalResources")

    doLast {
        check(file("settings-gradle.lockfile").isFile) { "Missing settings-gradle.lockfile" }
        val errors = mutableListOf<String>()
        for (p in allprojects) {
            for (c in p.configurations.filter { it.isCanBeResolved }) {
                c.incoming.resolutionResult.allDependencies
                    .filterIsInstance<UnresolvedDependencyResult>()
                    .forEach { errors += "${p.path} ${c.name} ${it.attempted}: ${it.failure.message}" }
            }
        }
        if (errors.isNotEmpty()) throw GradleException(errors.joinToString("\n"))
    }
}
