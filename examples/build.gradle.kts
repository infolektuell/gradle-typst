import de.infolektuell.gradle.typst.providers.GitHashValueSource
import de.infolektuell.gradle.typst.providers.GitCommitDateValueSource

plugins {
    base
    id("de.infolektuell.typst")
}

val gitHashProvider = providers.of(GitHashValueSource::class) {
    parameters {
        length = 8
        revision = "main"
    }
}
version = gitHashProvider.get()

val timestamp = providers.of(GitCommitDateValueSource::class) {
    parameters {
        revision = "main"
    }
}

typst {
    version = "v0.14.0"
    creationTimestamp = timestamp.get()
}

val common = typst.sourceSets.register("common") {
    inputs.put("gitHash", project.version.toString())
}

val main = typst.sourceSets.register("main") {
    addSourceSet(common)
    documents.register("document")
    format {
        pdf.merge = listOf("document")
        png.enabled = true
        svg.enabled = true
    }
}
