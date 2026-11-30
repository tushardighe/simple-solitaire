import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
}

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
    testImplementation(libs.junit)
}

tasks.test {
    maxHeapSize = "2g"
}

/**
 * Rewrites the bundled list of winnable deals (PRD 5.5). The result depends only on the code in
 * this repository, so running it again gives the same file:
 *
 *     gradlew :engine:generateDeals
 */
tasks.register<JavaExec>("generateDeals") {
    group = "solitaire"
    description = "Solves seeded shuffles and writes the winnable ones to deals.txt."
    classpath = sourceSets["test"].runtimeClasspath
    mainClass = "app.simplesolitaire.engine.tools.GenerateDealsKt"
    maxHeapSize = "3g"
    args(layout.projectDirectory.file("src/main/resources/app/simplesolitaire/engine/deals.txt").asFile.path)
}
