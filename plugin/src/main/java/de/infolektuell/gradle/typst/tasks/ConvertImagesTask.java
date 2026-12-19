package de.infolektuell.gradle.typst.tasks;

import java.nio.file.Files;
import org.gradle.api.DefaultTask;
import org.gradle.api.Task;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.FileSystemOperations;
import org.gradle.api.file.FileType;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.problems.ProblemId;
import org.gradle.api.problems.Problems;
import org.gradle.api.provider.Property;
import org.gradle.api.provider.SetProperty;
import org.gradle.api.tasks.*;
import org.gradle.process.ExecOperations;
import org.gradle.work.ChangeType;
import org.gradle.work.FileChange;
import org.gradle.work.Incremental;
import org.gradle.work.InputChanges;
import org.gradle.workers.WorkAction;
import org.gradle.workers.WorkParameters;
import org.gradle.workers.WorkerExecutor;
import java.io.ByteArrayOutputStream;
import javax.inject.Inject;

@SuppressWarnings("UnstableApiUsage")
@CacheableTask
public abstract class ConvertImagesTask extends DefaultTask implements Task {
    protected abstract static class MagickAction implements WorkAction<MagickAction.Params> {
        public interface Params extends WorkParameters {
            RegularFileProperty getSource();
            RegularFileProperty getTarget();
            Property<String> getFormat();
            Property<Integer> getQuality();
        }

        @Inject
        public MagickAction() { super(); }
        @Override
        public void execute() {
            getExecOperations().exec(spec -> {
                spec.executable("magick");
                spec.args(getParameters().getSource().get());
                spec.args("-format", getParameters().getFormat().get());
                spec.args("-quality", getParameters().getQuality().get());
                spec.args(getParameters().getTarget().get());
            });
        }

        @Inject
        protected abstract ExecOperations getExecOperations();
    }

    @Incremental
    @InputDirectory
    @PathSensitive(PathSensitivity.RELATIVE)
    @Optional
    public abstract DirectoryProperty getSource();

    @Input
    public abstract Property<String> getOutputFormat();

    @Input
    public abstract Property<Integer> getQuality();

    @Input
    public abstract SetProperty<String> getPassthroughFormats();

    @OutputDirectory
    public abstract DirectoryProperty getTarget();

    @TaskAction
    protected void convert(InputChanges inputs) {
        if (!getSource().isPresent()) return;
        getSource().get().getAsFileTree().visit(file -> {
            if (file.isDirectory()) {
                try {
                    Files.createDirectories(getTarget().dir(file.getRelativePath().getPathString()).get().getAsFile().toPath());
                } catch (Exception ignored) {}
            }
        });

        final boolean magickRuns = checkMagick();
        boolean needsMagick = false;
        final var supportedFormats = getPassthroughFormats().get();
        final var queue = getExecutor().noIsolation();
        for (FileChange change : inputs.getFileChanges(getSource())) {
            if (change.getFileType().equals(FileType.DIRECTORY))
                continue;
            final String fileExtension = change.getNormalizedPath()
                .substring(change.getNormalizedPath().lastIndexOf('.') + 1);
            final String fileName =
                change.getNormalizedPath().substring(0, change.getNormalizedPath().lastIndexOf('.') + 1)
                    + getOutputFormat().get();
            final var targetFile = getTarget().file(fileName);
            if (change.getChangeType().equals(ChangeType.REMOVED)) {
                getFileSystemOperations().delete(spec -> spec.delete(targetFile));
                continue;
            }
            needsMagick = needsMagick || !supportedFormats.contains(fileExtension);
            if (!magickRuns || !needsMagick) {
                getFileSystemOperations().copy(spec -> {
                    spec.from(change.getFile());
                    spec.into(targetFile.get().getAsFile().getParent());
                });
                continue;
            }
            queue.submit(MagickAction.class, params -> {
                params.getSource().set(change.getFile());
                params.getTarget().set(targetFile);
                params.getFormat().set(getOutputFormat());
                params.getQuality().set(getQuality());
            });
        }
        if (needsMagick && !magickRuns) {
            getProblems().getReporter().report(missingMagickError, spec -> {
                spec.details("ImageMagick couldn't be executed, files will be copied instead of converted.");
                spec.solution("Please install ImageMagick on your machine and test if it works correctly.");
            });
        }
    }

    @Inject
    protected abstract ExecOperations getExecOperations();

    @Inject
    protected abstract FileSystemOperations getFileSystemOperations();

    @Inject
    protected abstract Problems getProblems();

    @Inject
    protected abstract WorkerExecutor getExecutor();

    private final ProblemId missingMagickError = getProblems().getGroups().getTransformation().getResourceTransformation().group("images").problemId("Magick not found");

    private boolean checkMagick() {
        try {
            final var s = new ByteArrayOutputStream();
            getExecOperations().exec(spec -> {
                spec.executable("magick");
                spec.args("--version");
                spec.setStandardOutput(s);
            });
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }
}
