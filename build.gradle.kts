import org.gradle.api.tasks.bundling.AbstractArchiveTask
import org.gradle.api.attributes.java.TargetJvmVersion

plugins {
    java
}

group = "com.wickidcow"
version = providers.gradleProperty("projectVersion").get()
require(Regex("3\\.0\\.[0-9]+").matches(version.toString())) {
    "Expected UltimateGenerators 3.0.X release version"
}

tasks.jar {
    archiveFileName.set("SF_UltimateGenerator${project.version}.jar")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

repositories {
    mavenCentral()
    maven("https://libraries.minecraft.net/") {
        content { includeGroup("com.mojang") }
    }
    val paper = maven("https://repo.papermc.io/repository/maven-public/")
    exclusiveContent {
        forRepositories(paper)
        filter {
            includeGroup("io.papermc.paper")
            includeGroup("net.md-5")
        }
    }
}

val paperApi = providers.gradleProperty("paperApiVersion").orElse("1.21.11-R0.1-SNAPSHOT")
val legacyJar = providers.gradleProperty("slimefunJar").orElse(".deps/Slimefun-Legacy.jar")

dependencies {
    compileOnly("io.papermc.paper:paper-api:${paperApi.get()}") {
        // The 26.x API itself uses Java 25; emitted addon bytecode remains Java 21.
        if (paperApi.get().startsWith("26.")) {
            attributes { attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 25) }
        }
    }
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

// Test-only native probe: not on the addon classpath or in the production jar.
val compileRuntimeProbe = tasks.register<JavaCompile>("compileRuntimeProbe") {
    source(fileTree("src/runtimeProbe/java") { include("**/*.java") })
    classpath = sourceSets.main.get().compileClasspath
    destinationDirectory.set(layout.buildDirectory.dir("classes/runtimeProbe"))
    javaCompiler.set(javaToolchains.compilerFor {
        languageVersion.set(JavaLanguageVersion.of(25))
    })
}

tasks.register<Jar>("runtimeProbeJar") {
    dependsOn(compileRuntimeProbe)
    from(compileRuntimeProbe.flatMap { it.destinationDirectory })
    from("src/runtimeProbe/resources")
    destinationDirectory.set(layout.buildDirectory.dir("runtime-probe"))
    archiveFileName.set("UltimateGeneratorsRuntimeProbe.jar")
}

// Test-only active-fuel witness. Never included in the distributable addon.
val compileFuelWitness = tasks.register<JavaCompile>("compileFuelWitness") {
    source(fileTree("src/fuelWitness/java") { include("**/*.java") })
    classpath = sourceSets.main.get().compileClasspath
    destinationDirectory.set(layout.buildDirectory.dir("classes/fuelWitness"))
    javaCompiler.set(javaToolchains.compilerFor {
        languageVersion.set(JavaLanguageVersion.of(25))
    })
}

tasks.register<Jar>("fuelWitnessJar") {
    dependsOn(compileFuelWitness)
    from(compileFuelWitness.flatMap { it.destinationDirectory })
    from("src/fuelWitness/resources")
    destinationDirectory.set(layout.buildDirectory.dir("fuel-witness"))
    archiveFileName.set("UltimateGeneratorsFuelWitness.jar")
}
