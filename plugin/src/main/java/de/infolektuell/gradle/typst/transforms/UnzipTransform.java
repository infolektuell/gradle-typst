package de.infolektuell.gradle.typst.transforms;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import javax.inject.Inject;
import org.gradle.api.artifacts.transform.InputArtifact;
import org.gradle.api.artifacts.transform.TransformAction;
import org.gradle.api.artifacts.transform.TransformOutputs;
import org.gradle.api.artifacts.transform.TransformParameters;
import org.gradle.api.file.ArchiveOperations;
import org.gradle.api.file.FileSystemLocation;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.work.DisableCachingByDefault;
import org.jspecify.annotations.NonNull;
import org.tukaani.xz.XZInputStream;

@DisableCachingByDefault(because = "Extracting an archive is not worth caching")
public abstract class UnzipTransform implements TransformAction<TransformParameters.None> {
    @InputArtifact
    @PathSensitive(PathSensitivity.NONE)
    public abstract Provider<FileSystemLocation> getInput();

    @Override
    public void transform(@NonNull TransformOutputs outputs) {
        final String archiveName = getInput().get().getAsFile().getName();
        final String extension = archiveName.substring(archiveName.lastIndexOf('.') + 1);
        switch (extension) {
            case "zip" -> {
                final Path executable = getArchiveOperations().zipTree(getInput()).matching(m -> m.include("**/typst", "**/typst.exe")).getSingleFile().toPath();
                try {
                    Files.copy(executable, outputs.file(executable.getFileName()).toPath(), StandardCopyOption.REPLACE_EXISTING);
                } catch (Exception ignored) {}
            }
            case "xz" -> {
                try (final var xz = new XZInputStream(Files.newInputStream(getInput().get().getAsFile().toPath()))) {
                    final var tarFile = Files.createTempFile("typst", ".tar");
                    Files.copy(xz, tarFile, StandardCopyOption.REPLACE_EXISTING);
                    final Path executable = getArchiveOperations().tarTree(tarFile).matching(m -> m.include("**/typst", "**/typst.exe")).getSingleFile().toPath();
                    try {
                        Files.copy(executable, outputs.file(executable.getFileName()).toPath(), StandardCopyOption.REPLACE_EXISTING);
                    } catch (Exception ignored) {}
                } catch (Exception ignored) {
                    throw new RuntimeException("Couldn't extract xz archive");
                }
            }
            default -> {}
        }
    }

    @Inject
    protected abstract ArchiveOperations getArchiveOperations();
}
