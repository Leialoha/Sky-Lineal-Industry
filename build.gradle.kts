plugins {
    `java-library`
    `maven-publish`
    idea
    id("net.neoforged.moddev")
    id("dev.leialoha.publish")
}

val minecraftVersion = sc.current.version
val modId = property("mod_id") as String
val neoVersion = property("neo_version") as String
val javaVersion = (property("java_version") as String).toInt()

version = "${property("mod_version")}+$minecraftVersion"
group = property("mod_group_id") as String
base.archivesName = modId

java.toolchain.languageVersion = JavaLanguageVersion.of(javaVersion)

val generatedResources = rootProject.file("src/generated/resources")

sourceSets.main {
    resources {
        srcDir(generatedResources)
        exclude("**/*.bbmodel")
        exclude("src/generated/**/.cache")
    }
}

val gametest = sourceSets.create("gametest") {
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
}

val localRuntime = configurations.create("localRuntime")
configurations.runtimeClasspath { extendsFrom(localRuntime) }
configurations.named("gametestImplementation") { extendsFrom(configurations.implementation.get()) }
configurations.named("gametestRuntimeClasspath") { extendsFrom(localRuntime) }

val gametestServer = sourceSets.create("gametestServer") {
    runtimeClasspath += sourceSets.main.get().output + gametest.output
}
configurations.named("gametestServerRuntimeOnly") {
    extendsFrom(configurations.getByName("gametestImplementation"), configurations.getByName("gametestRuntimeOnly"), localRuntime)
}
configurations.named("gametestServerRuntimeClasspath") { exclude(group = "maven.modrinth", module = "curios") }

repositories {
    exclusiveContent {
        forRepository {
            maven("https://api.modrinth.com/maven") { name = "Modrinth" }
        }
        filter { includeGroup("maven.modrinth") }
    }
}

if (sc.current.parsed >= "26.3") {
    configurations.configureEach {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.lwjgl" && requested.name == "lwjgl-freetype") useVersion("3.4.3-mojang-2.15.0")
        }
    }
}

neoForge {
    version = neoVersion
    addModdingDependenciesTo(gametest)
    addModdingDependenciesTo(gametestServer)
    addModdingDependenciesTo(sourceSets.test.get())

    runs {
        register("client") {
            client()
            sourceSet = gametest
        }
        register("server") {
            server()
            programArgument("--nogui")
        }
        register("gameTestServer") {
            type = "gameTestServer"
            sourceSet = gametestServer
        }
        register("gameTestClient") {
            client()
            sourceSet = gametestServer
            gameDirectory = project.file("run/testClient")
            systemProperty("testkit.client", "true")
            systemProperty("testkit.client.progress", "true")
            systemProperty("testkit.client.failureScreenshots", "true")
            providers.gradleProperty("tests").orNull?.let { systemProperty("testkit.client.tests", it) }
            systemProperty("testkit.client.report", project.file("build/test-results/gameTestClient/TEST-gameTestClient.xml").absolutePath)
            programArguments.addAll("--width", "854", "--height", "480")
        }
        register("data") {
            clientData()
            programArguments.addAll("--mod", modId, "--all", "--output", generatedResources.absolutePath,
                "--existing", rootProject.file("src/main/resources").absolutePath)
        }
        configureEach {
            systemProperty("neoforge.enabledGameTestNamespaces", modId)
            systemProperty("forge.logging.markers", "REGISTRIES")
            logLevel = org.slf4j.event.Level.DEBUG
        }
    }

    mods {
        register(modId) {
            sourceSet(sourceSets.main.get())
            sourceSet(gametest)
        }
    }
}

val lwjglVersion = property("lwjgl_version") as String
val lwjglNatives = run {
    val os = System.getProperty("os.name").lowercase()
    val arm = System.getProperty("os.arch").contains("aarch64")
    when {
        os.contains("win") -> if (arm) "natives-windows-arm64" else "natives-windows"
        os.contains("mac") -> if (arm) "natives-macos-arm64" else "natives-macos"
        else -> if (arm) "natives-linux-arm64" else "natives-linux"
    }
}

dependencies {
    implementation("maven.modrinth:iris:${property("iris_version")}")
    localRuntime("maven.modrinth:iris:${property("iris_version")}")
    implementation("maven.modrinth:curios:${property("curios_version")}")
    localRuntime("maven.modrinth:sodium:${property("sodium_version")}")
    localRuntime("maven.modrinth:jei:${property("jei_version")}")
    localRuntime("maven.modrinth:mezzconfig:${property("mezzconfig_version")}")

    "gametestImplementation"("dev.silentsean.mod:testkit-$minecraftVersion")

    testImplementation(platform("org.junit:junit-bom:${property("junit_version")}"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("org.lwjgl:lwjgl:$lwjglVersion")
    testImplementation("org.lwjgl:lwjgl-shaderc:$lwjglVersion")
    testRuntimeOnly("org.lwjgl:lwjgl:$lwjglVersion:$lwjglNatives")
    testRuntimeOnly("org.lwjgl:lwjgl-shaderc:$lwjglVersion:$lwjglNatives")
}

interface MinecraftArtifactsLock : BuildService<BuildServiceParameters.None>

val minecraftArtifactsLock = gradle.sharedServices.registerIfAbsent("sliMinecraftArtifactsLock", MinecraftArtifactsLock::class) {
    maxParallelUsages = 1
}

tasks.named("createMinecraftArtifacts") {
    dependsOn("stonecutterGenerate")
    usesService(minecraftArtifactsLock)
}

val minecraftJar = layout.buildDirectory.file("moddev/artifacts/minecraft-patched-$neoVersion.jar")
val versionSources = file("src")
val mainJava = sourceSets.main.get().java.srcDirs.first { !it.startsWith(versionSources) }
val mainResources = sourceSets.main.get().resources.srcDirs.first { !it.startsWith(versionSources) && it != generatedResources }

tasks.named<Test>("test") {
    useJUnitPlatform()
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    dependsOn("createMinecraftArtifacts", "stonecutterGenerate")
    inputs.file(minecraftJar)
    inputs.dir(File(mainResources, "assets/$modId/shaders"))
    systemProperty("sli.minecraftJar", minecraftJar.get().asFile.absolutePath)
    systemProperty("sli.shaderRoot", File(mainResources, "assets").absolutePath)
    systemProperty("sli.javaSources", mainJava.absolutePath)
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

val metadataProperties = mapOf(
    "minecraft_version" to minecraftVersion,
    "minecraft_version_range" to property("minecraft_version_range") as String,
    "neo_version" to neoVersion,
    "java_version" to javaVersion.toString(),
    "mod_id" to modId,
    "mod_name" to property("mod_name") as String,
    "mod_license" to property("mod_license") as String,
    "mod_version" to property("mod_version") as String,
)

val generateModMetadata = tasks.register<ProcessResources>("generateModMetadata") {
    val properties = metadataProperties
    inputs.properties(properties)
    expand(properties)
    from(rootProject.file("src/main/templates"))
    into(layout.buildDirectory.dir("generated/sources/modMetadata"))
}
sourceSets.main { resources.srcDir(generateModMetadata) }
neoForge.ideSyncTask(generateModMetadata)

tasks.withType<ProcessResources>().matching { it.name == "processResources" }.configureEach {
    val properties = metadataProperties
    inputs.properties(properties)
    filesMatching("*.mixins.json") { expand(properties) }
}

publishing {
    publications {
        register<MavenPublication>("mavenJava") {
            from(components["java"])
        }
    }
    repositories {
        maven(rootProject.layout.projectDirectory.dir("repo"))
    }
}

modUpdate {
    serverURL = property("mod_update_url") as String
    modID = modId
    modVersion = property("mod_version") as String
    changelogFile = rootProject.file("changelog.md")
    releaseType = property("mod_release_type") as String
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = javaVersion
}

idea {
    module {
        isDownloadSources = true
        isDownloadJavadoc = true
    }
}

if (rootProject.file("testkit/settings.gradle.kts").exists()) {
    tasks.named("check") {
        dependsOn(tasks.named("compileGametestJava"))
    }
}

tasks.matching { it.name == "runGameTestClient" }.configureEach {
    val dir = file("run/testClient")
    doFirst {
        File(dir, "screenshots").deleteRecursively()
        val config = File(dir, "config/fml.toml")
        config.parentFile.mkdirs()
        config.writeText("earlyWindowControl = false\n")
    }
}
