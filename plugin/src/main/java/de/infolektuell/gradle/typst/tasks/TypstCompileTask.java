package de.infolektuell.gradle.typst.tasks;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.inject.Inject;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.Directory;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.FileSystemOperations;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.problems.ProblemId;
import org.gradle.api.problems.Problems;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.provider.SetProperty;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputDirectory;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.Nested;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;
import org.gradle.process.ExecOperations;

@SuppressWarnings("UnstableApiUsage")
@CacheableTask
public abstract class TypstCompileTask extends DefaultTask {
    public sealed interface TypstOutput permits TypstFileOutput, TypstDirectoryOutput {}
    public non-sealed interface TypstFileOutput extends TypstOutput {
        @OutputFile
        RegularFileProperty getOutputFile();
    }

    public non-sealed interface TypstDirectoryOutput extends TypstOutput {
        @OutputDirectory
        DirectoryProperty getOutputDirectory();

        @Input
        Property<String> getFileNameTemplate();
    }

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getExecutable();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getTypstSource();

    @Input
    public abstract Property<String> getRoot();

    @Input
    public abstract MapProperty<String, String> getVariables();

    @Optional
    @Input
    public abstract Property<String> getCreationTimestamp();

    @Optional
    @Input
    public abstract Property<Integer> getPpi();

    @Optional
    @Input
    public abstract Property<String> getPdfStandard();

    @Input
    public abstract Property<Boolean> getUseSystemFonts();

    @InputFiles
    @PathSensitive(PathSensitivity.RELATIVE)
    public abstract SetProperty<Directory> getFontDirectories();

    @Optional
    @InputDirectory
    @PathSensitive(PathSensitivity.RELATIVE)
    public abstract DirectoryProperty getPackagePath();

    @Optional
    @Input
    public abstract Property<String> getPackageCachePath();

    @Nested
    public abstract Property<TypstOutput> getTypstOutput();

    @TaskAction
    protected void compile() {
        final var output = getTypstOutput().get();
            if (output instanceof TypstDirectoryOutput) {
                final Path outDir = ((TypstDirectoryOutput) output).getOutputDirectory().get().getAsFile().toPath();
            getFileSystemOperations().delete( spec ->spec.delete(outDir));
                try {
            Files.createDirectories(outDir);
                } catch (Exception ignored) {}
                } else if (output instanceof TypstFileOutput) {
            try {
                final Path outDir = ((TypstFileOutput) output).getOutputFile().get().getAsFile().getParentFile().toPath();
                Files.createDirectories(outDir);
            } catch (Exception ignored) {
            }
        }

        final var out = new ByteArrayOutputStream();
        final var err = new ByteArrayOutputStream();
        final var typstResult = getExecOperations().exec(spec -> {
            spec.executable(getExecutable().get());
            spec.args("compile");
            spec.args("--root", getRoot().get());
            getFontDirectories().get().forEach(it -> spec.args("--font-path", it));
            if (!getUseSystemFonts().getOrElse(false)) {
                spec.args("--ignore-system-fonts");
            }
            getVariables().get().forEach((k, v) -> spec.args("--input", k + "=" + v));
            if (getCreationTimestamp().isPresent()) {
                spec.args("--creation-timestamp", getCreationTimestamp().get());
            }
            if (getPackagePath().isPresent()) {
                spec.args("--package-path", getPackagePath().get());
            }
            if (getPackageCachePath().isPresent()) {
                spec.args("--package-cache-path", getPackageCachePath().get());
            }
            if (getPpi().isPresent()) {
                spec.args("--ppi", getPpi().get().toString());
            }
            if (getPdfStandard().isPresent()) {
                spec.args("--pdf-standard", getPdfStandard().get());
            }
            spec.args("--diagnostic-format", "short");
            spec.args(getTypstSource().get());
            if (output instanceof TypstFileOutput) {
                spec.args(((TypstFileOutput) output).getOutputFile().get());
            } else if (output instanceof TypstDirectoryOutput) {
                spec.args(((TypstDirectoryOutput) output).getOutputDirectory().get().file(((TypstDirectoryOutput) output).getFileNameTemplate().get()));
            }

            spec.setStandardOutput(out);
            spec.setErrorOutput(err);
            spec.setIgnoreExitValue(true);
        });
        final String errorMessage = err.toString().trim();
        if (!errorMessage.isEmpty()) {
            getProblems().getReporter().report(typstWarning,
                spec -> spec.details(errorMessage)
            );
        }
        if (typstResult.getExitValue() != 0) {
            throw getProblems().getReporter().throwing(new RuntimeException(errorMessage), typstFailure,
                spec -> spec.details(errorMessage)
            );
        }
    }

    @Inject
    protected abstract FileSystemOperations getFileSystemOperations();

    @Inject
    protected abstract ExecOperations getExecOperations();

    @Inject
    protected abstract Problems getProblems();

    private final ProblemId typstWarning = getProblems().getGroups().getCompilation().group("Typst").problemId("Compiler Warnings");
    private final ProblemId typstFailure = getProblems().getGroups().getCompilation().group("Typst").problemId("Compiler Failure");
}
