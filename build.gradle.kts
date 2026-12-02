import net.minecrell.pluginyml.bukkit.BukkitPluginDescription
import java.text.SimpleDateFormat
import java.util.Date

plugins {
    id("java-library")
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