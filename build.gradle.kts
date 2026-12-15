import org.gradle.api.DefaultTask
import org.gradle.api.tasks.TaskAction
import org.gradle.internal.os.OperatingSystem
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.process.ExecOperations
import javax.inject.Inject

plugins {
    java
}

group = "de.neuland"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

tasks {
    withType<JavaCompile> {
        options.release = 25
        options.encoding = "UTF-8"
    }

    test {
        useJUnitPlatform()
    }

    jar {
        archiveBaseName = "PairingTimer"
        archiveVersion = ""
        manifest {
            attributes["Main-Class"] = "de.itoast.pairingtimer.App"
        }
    }
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("org.mockito:mockito-core:5.25.0")
}

// --- Packaging: jpackage app-image (data-model.md D4; contracts C4/C5) ---
// Registered only on the respective host OS (mirrors the old Maven profile
// activation). No installer tooling (no WiX, no pkgbuild) is required.

abstract class JpackageAppImage : DefaultTask() {

    @get:Inject
    abstract val execOperations: ExecOperations

    @TaskAction
    fun buildAppImage() {
        // Stage the plain jar into a dedicated input dir (jpackage requires
        // a dir containing only the app jar + resources).
        val stageDir = project.layout.buildDirectory.dir("jpackage-input/$name").get().asFile
        stageDir.deleteRecursively()
        stageDir.mkdirs()
        project.copy {
            from(project.layout.buildDirectory.file("libs/PairingTimer.jar"))
            into(stageDir)
        }

        // jpackage from the same JDK 25 toolchain used to compile.
        val jdkHome = project.javaToolchains.compilerFor {
            languageVersion = JavaLanguageVersion.of(25)
        }.get().metadata.installationPath.asFile
        val jpackageBin = jdkHome.toPath()
            .resolve("bin")
            .resolve(if (OperatingSystem.current().isWindows) "jpackage.exe" else "jpackage")
            .toFile()

        // Fresh output on every run (jpackage refuses to overwrite an
        // existing app image).
        //
        // jpackage places the image in a subdirectory of --dest named
        // after the app: Windows/Linux nest it (<dest>/PairingTimer/...),
        // but on macOS that subdirectory IS the bundle itself
        // (<dest>/PairingTimer.app — see AppImageBundler.createRoot).
        // macOS therefore packages into current/PairingTimer, so all
        // three platforms keep the uniform layout the contracts bind
        // (current/PairingTimer/PairingTimer.app, .exe, bin/PairingTimer).
        val isMacOs = OperatingSystem.current().isMacOsX
        val currentDir = project.layout.projectDirectory.dir("current").asFile
        val destDir = if (isMacOs) currentDir.resolve("PairingTimer") else currentDir
        destDir.resolve(if (isMacOs) "PairingTimer.app" else "PairingTimer").deleteRecursively()

        execOperations.exec {
            executable = jpackageBin.absolutePath
            args(
                "--type", "app-image",
                "--name", "PairingTimer",
                "--main-jar", "PairingTimer.jar",
                "--input", stageDir.absolutePath,
                "--dest", destDir.absolutePath,
            )
        }
    }
}

fun registerJpackageAppImage(taskName: String, taskDescription: String) {
    tasks.register(taskName, JpackageAppImage::class.java) {
        group = "distribution"
        description = taskDescription
        dependsOn(tasks.jar)
    }
}

if (OperatingSystem.current().isMacOsX) {
    registerJpackageAppImage(
        "packageMacApp",
        "Builds the macOS app bundle (current/PairingTimer/PairingTimer.app) with a bundled runtime via jpackage; macOS hosts only (contracts C4)",
    )
}

if (OperatingSystem.current().isWindows) {
    registerJpackageAppImage(
        "packageWindowsApp",
        "Builds the Windows portable app-image (current/PairingTimer/PairingTimer.exe) with a bundled runtime via jpackage; Windows hosts only (contracts C5)",
    )
}

if (OperatingSystem.current().isLinux) {
    registerJpackageAppImage(
        "packageLinuxApp",
        "Builds the Linux app-image (current/PairingTimer/bin/PairingTimer) with a bundled runtime via jpackage; Linux hosts only (contracts G7)",
    )
}
