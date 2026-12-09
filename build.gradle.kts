import net.minecrell.pluginyml.bukkit.BukkitPluginDescription
import java.text.SimpleDateFormat
import java.util.Date

plugins {
    id("java-library")
    id("maven-publish")
    id("de.eldoria.plugin-yml.paper") version "0.9.0"
    id("com.gradleup.shadow") version "9.4.2"
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.codemc.io/repository/maven-releases/")
    maven("https://repo.codemc.io/repository/maven-snapshots/")
}

dependencies {
    compileOnly(libs.paper.api)
    compileOnly(libs.log4j.core)

    // `api`: Discord4J types appear in Hexalon's public API (me.gamingto12.api), so plugins that
    // compile against Hexalon need them on their classpath too.
    api(libs.discord4j.core)
    implementation(libs.bstats)
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.launcher)
    testImplementation(libs.paper.api)
}

// Paper already provides SLF4J; shipping a second copy would only add weight.
configurations.runtimeClasspath {
    exclude(group = "org.slf4j")
}

paper {
    name = "Hexalon"
    version = project.version.toString()
    main = "me.gamingto12.hexalon.Hexalon"
    load = BukkitPluginDescription.PluginLoadOrder.POSTWORLD
    apiVersion = "26.2"
    author = "gamingto12"
    description = "Discord bridge plugin"
    website = "https://gamingto12.me"
    permissions {
        register("hexalon.admin") {
            description = "Plugin for using administrative features"
            default = BukkitPluginDescription.Permission.Default.OP
        }
    }
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}
// ---- Public API artifact -------------------------------------------------------------------------------
// Other plugins compile against `me.gamingto12:hexalon-api` (me.gamingto12.api, plus Discord4J and the helpers below
// as dependencies) or, without Hexalon on the server, shade `me.gamingto12:hexalon-minecraft-api` (only
// me.gamingto12.api.minecraft). It is published to the website's Maven repository by the release workflow.

val apiJar by tasks.registering(Jar::class) {
    description = "Jar containing only the public API (me.gamingto12.api)"
    archiveBaseName.set("hexalon-api")
    from(sourceSets.main.get().output) {
        include("me/gamingto12/api/**")
        exclude("me/gamingto12/api/BuildInfo*") // internal: refers to the plugin's main class
        exclude("me/gamingto12/api/minecraft/**") // published separately as hexalon-minecraft-api
    }
}

val minecraftApiJar by tasks.registering(Jar::class) {
    description = "Jar containing only the Minecraft helpers (me.gamingto12.api.minecraft)"
    archiveBaseName.set("hexalon-minecraft-api")
    from(sourceSets.main.get().output) {
        include("me/gamingto12/api/minecraft/**")
    }
}

val minecraftApiSourcesJar by tasks.registering(Jar::class) {
    description = "Sources of the Minecraft helpers"
    archiveBaseName.set("hexalon-minecraft-api")
    archiveClassifier.set("sources")
    from(sourceSets.main.get().allJava) {
        include("me/gamingto12/api/minecraft/**")
    }
}

val apiSourcesJar by tasks.registering(Jar::class) {
    description = "Sources of the public API, so IDEs can show them"
    archiveBaseName.set("hexalon-api")
    archiveClassifier.set("sources")
    from(sourceSets.main.get().allJava) {
        include("me/gamingto12/api/**")
        exclude("me/gamingto12/api/BuildInfo.java")
        exclude("me/gamingto12/api/minecraft/**")
    }
}

publishing {
    publications {
        create<MavenPublication>("api") {
            artifactId = "hexalon-api"
            artifact(apiJar)
            artifact(apiSourcesJar)

            pom {
                name.set("Hexalon API")
                description.set("Public API of the Hexalon Discord bridge for Paper")
                url.set("https://github.com/gamingto12/Hexalon")
                licenses {
                    license {
                        name.set("GNU General Public License v3.0")
                        url.set("https://www.gnu.org/licenses/gpl-3.0.txt")
                    }
                }
                // Discord4J types appear in the API, so consumers need it at compile time. Paper is deliberately
                // not declared: every plugin project already has it.
                withXml {
                    val dependencies = asNode().appendNode("dependencies")
                    val dependency = dependencies.appendNode("dependency")
                    dependency.appendNode("groupId", "com.discord4j")
                    dependency.appendNode("artifactId", "discord4j-core")
                    dependency.appendNode("version", libs.versions.discord4j.get())
                    dependency.appendNode("scope", "compile")
                    // The Minecraft helpers live in their own artifact; hexalon-api brings it along.
                    val minecraft = dependencies.appendNode("dependency")
                    minecraft.appendNode("groupId", project.group.toString())
                    minecraft.appendNode("artifactId", "hexalon-minecraft-api")
                    minecraft.appendNode("version", project.version.toString())
                    minecraft.appendNode("scope", "compile")
                }
            }
        }

        create<MavenPublication>("minecraftApi") {
            artifactId = "hexalon-minecraft-api"
            artifact(minecraftApiJar)
            artifact(minecraftApiSourcesJar)

            pom {
                name.set("Hexalon Minecraft API")
                description.set("Paper command and listener helpers from Hexalon. No Discord dependency; meant to be shaded and relocated.")
                url.set("https://github.com/gamingto12/Hexalon")
                licenses {
                    license {
                        name.set("GNU General Public License v3.0")
                        url.set("https://www.gnu.org/licenses/gpl-3.0.txt")
                    }
                }
                // Paper is not declared: every plugin project already has it.
            }
        }
    }

    repositories {
        maven {
            name = "website"
            // Overridden in CI to point at the checked-out website repository.
            url = uri(providers.gradleProperty("mavenRepoDir").orElse(layout.buildDirectory.dir("maven-repo").map { it.asFile.path }))
        }
    }
}

val buildNumberFile = layout.projectDirectory.file("build-number.properties").asFile

fun readBuildNumber(): Int {
    if (!buildNumberFile.exists()) return 1
    return buildNumberFile.readLines()
        .firstOrNull { it.startsWith("buildNumber=") }
        ?.substringAfter("=")
        ?.trim()
        ?.toIntOrNull()
        ?.plus(1)
        ?: 1
}

val buildAuthor: String = (findProperty("buildAuthor") ?: "gamingto12").toString()
val buildNumber: Int    = readBuildNumber()
val buildDate: String   = SimpleDateFormat("M/dd/yyyy 'at' h:mm:ss aa zzz").format(Date())
val buildVersion: String = version.toString()
val buildPropertiesMap = mapOf(
    "buildAuthor" to buildAuthor,
    "buildNumber" to buildNumber,
    "buildVersion" to buildVersion,
    "buildDate" to buildDate
)

tasks {
    withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
    }

    test {
        useJUnitPlatform()
    }

    jar {
        enabled = false
    }

    shadowJar {
        archiveFileName.set("Hexalon.jar")
        finalizedBy("incrementBuildNumber")

        mergeServiceFiles()

        // Discord4J and Reactor stay under their original package names on purpose, so that other
        // plugins compiling against Hexalon's API see the very same classes at runtime.
        // Netty is the exception: Paper ships its own copy, so ours is moved aside to avoid clashes.
        relocate("io.netty", "me.gamingto12.hexalon.libs.netty")
        relocate("org.bstats", "me.gamingto12.hexalon.libs.bstats")

        // Native transports are not needed (Netty falls back to NIO) and make up much of the size.
        exclude("META-INF/native/**")
        exclude("META-INF/maven/**", "META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/DEPENDENCIES")
        exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA")
        exclude("META-INF/versions/*/module-info.class", "module-info.class")
    }

    assemble {
        dependsOn(shadowJar)
    }

    processResources {
        inputs.properties(buildPropertiesMap)

        filesMatching("build.properties") {
            expand(buildPropertiesMap)
        }

        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    }
}

tasks.register("incrementBuildNumber") {
    description = "Writes the incremented build number back to build-number.properties for the next build"

    // Capture everything needed as local vals so the doLast lambda is a pure
    // closure over plain values and never references `project`.
    val outputFile = buildNumberFile
    val nextNumber = buildNumber

    outputs.file(outputFile)

    doLast {
        outputFile.parentFile.mkdirs()
        outputFile.writeText("buildNumber=$nextNumber\n")
    }
}