package de.infolektuell.gradle.typst.tasks

import de.infolektuell.gradle.typst.service.GithubClient
import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.problems.AdditionalData
import org.gradle.api.problems.Problems
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.inject.Inject

@Suppress("UnstableApiUsage")
@CacheableTask
abstract class DownloadTask @Inject constructor(private val problems: Problems) : DefaultTask() {
    interface LatestVersionProblemData : AdditionalData {
        var currentVersion: String
        var latestVersion: String
    }

    @get:Input
    abstract val asset: Property<GithubClient.Asset>

    @get:OutputFile
    abstract val target: RegularFileProperty

    private val problemGroup = problems.groups.dependencies.verification.group("Typst Problems")
    private val latestVersionWarnId = problemGroup.problemId("Not using latest Typst version")

    @TaskAction
    protected fun download() {
        val client = GithubClient()
        val latestTag = client.findLatestTag("typst", "typst")
        val asset = asset.get()
        if (asset.tag != latestTag) {
            problems.reporter.report(latestVersionWarnId) { spec ->
                    spec.details("You're not using the latest Typst version.")
                    spec.solution("Consider to update your project to the latest release by setting typst.version to $latestTag in the plugin extension.")
                    spec.additionalData(LatestVersionProblemData::class.java) { data ->
                        data.currentVersion = asset.tag
                        data.latestVersion = latestTag
                    }
            }
        }
        val target = target.get().asFile.toPath()
        Files.createDirectories(target.parent)
        val body = client.downloadAsset(asset)
        Files.copy(body, target, StandardCopyOption.REPLACE_EXISTING)
    }
}
