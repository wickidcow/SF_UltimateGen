import org.gradle.api.tasks.bundling.AbstractArchiveTask

plugins {
    java
}

group = "com.wickidcow"
version = "0.1.0-SNAPSHOT"

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

repositories {
    mavenCentral()
    val paper = maven("https://repo.papermc.io/repository/maven-public/")
    exclusiveContent {
        forRepositories(paper)
        filter { includeGroup("io.papermc.paper") }
    }
}

val paperApi = providers.gradleProperty("paperApiVersion").orElse("1.21.11-R0.1-SNAPSHOT")
val legacyJar = providers.gradleProperty("slimefunJar").orElse(".deps/Slimefun-Legacy.jar")

dependencies {
    compileOnly("io.papermc.paper:paper-api:${paperApi.get()}")
    compileOnly(files(legacyJar.get()))
    compileOnly("com.google.code.findbugs:jsr305:3.0.2")
    compileOnly("commons-lang:commons-lang:2.6")
    testImplementation("org.junit.jupiter:junit-jupiter:5.12.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.12.2")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(21)
    options.compilerArgs.addAll(listOf("-Xlint:deprecation", "-Xlint:removal"))
}

tasks.test {
    useJUnitPlatform()
}

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}

tasks.withType<AbstractArchiveTask>().configureEach {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}
