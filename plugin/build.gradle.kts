import org.gradle.plugin.compatibility.compatibility

plugins {
    kotlin("jvm") version "2.5.0"
    signing
    id("com.gradle.plugin-publish") version "2.2.1"
}

val releaseVersion = releaseVersion()
val releaseNotes = releaseNotes()
version = releaseVersion.get()

gradlePlugin {
    website = "https://github.com/infolektuell/gradle-typst"
    vcsUrl = "https://github.com/infolektuell/gradle-typst.git"
    plugins.register("typstPlugin") {
        id = "de.infolektuell.typst"
        displayName = "Typst Plugin"
        description = releaseNotes.get()
        tags = listOf("Typst", "PDF", "typesetting")
        implementationClass = "de.infolektuell.gradle.typst.GradleTypstPlugin"
        compatibility {
            features {
                configurationCache = true
            }
        }
    }
}

signing {
    // Get credentials from env variables for better CI compatibility
    val signingKeyId = providers.gradleProperty("signingKeyId").orNull
    val signingKey = providers.gradleProperty("signingKey").orNull
    val signingPassword = providers.gradleProperty("signingPassword").orNull
    useInMemoryPgpKeys(signingKeyId, signingKey, signingPassword)
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(17)
}


dependencies {
    implementation("org.tukaani:xz:1.10")
    implementation("org.json:json:20250517")
    implementation("org.apache.pdfbox:pdfbox:3.0.5")

    // Use JUnit Jupiter for testing.
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.3")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// Add a source set for the functional test suite
val functionalTestSourceSet = sourceSets.create("functionalTest") {
    compileClasspath += sourceSets.main.get().output
}

configurations["functionalTestImplementation"].extendsFrom(configurations["testImplementation"])
configurations["functionalTestRuntimeOnly"].extendsFrom(configurations["testRuntimeOnly"])

// Add a task to run the functional tests
val functionalTest = tasks.register("functionalTest", Test::class) {
    description = "Runs the plugin's functional tests"
    testClassesDirs = functionalTestSourceSet.output.classesDirs
    classpath = functionalTestSourceSet.runtimeClasspath
    useJUnitPlatform()
}

gradlePlugin.testSourceSets.add(functionalTestSourceSet)

tasks.named<Task>("check") {
    // Run the functional tests as part of `check`
    dependsOn(functionalTest)
}

tasks.named<Test>("test") {
    // Use JUnit Jupiter for unit tests.
    useJUnitPlatform()
}

fun releaseVersion(): Provider<String> {
    val releaseVersionFile = rootProject.layout.projectDirectory.file("release/version.txt")
    return providers.fileContents(releaseVersionFile).asText.map(String::trim)
}

fun releaseNotes(): Provider<String> {
    val releaseNotesFile = rootProject.layout.projectDirectory.file("release/changes.md")
    return providers.fileContents(releaseNotesFile).asText.map(String::trim)
}
