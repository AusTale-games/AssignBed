/**
 * NOTE: This is entirely optional and basics can be done in `settings.gradle`.
 */

import org.gradle.api.tasks.JavaExec

repositories {
    // Any external repositories besides: MavenLocal, MavenCentral, HytaleMaven, and CurseMaven
}

dependencies {
    // Any external dependency you also want to include
}

tasks.named<JavaExec>("runServer") {
    doFirst {
        val argsList = (args ?: emptyList()).toMutableList()
        val modsIndex = argsList.indexOfFirst { it.startsWith("--mods=") }
        if (modsIndex == -1) {
            return@doFirst
        }

        val modsArg = argsList[modsIndex]
        val modsValue = modsArg.removePrefix("--mods=")
        val quoted = modsValue.startsWith("\"") && modsValue.endsWith("\"")
        val paths = modsValue.trim('"').split(",").filter { it.isNotBlank() }
        if (paths.isEmpty()) {
            return@doFirst
        }

        val resourcesPath = project.layout.projectDirectory
            .dir("src/main/resources")
            .asFile
            .canonicalPath
        val newPaths = listOf(resourcesPath) + paths.drop(1)
        val newValue = newPaths.joinToString(",")

        argsList[modsIndex] = if (quoted) {
            "--mods=\"$newValue\""
        } else {
            "--mods=$newValue"
        }
        args = argsList
    }
}
