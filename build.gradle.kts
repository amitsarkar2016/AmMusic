plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.ksp) apply false
}

tasks.register("cleanBuildCache") {
    doLast {
        file(project.layout.buildDirectory).deleteRecursively()
    }
}
