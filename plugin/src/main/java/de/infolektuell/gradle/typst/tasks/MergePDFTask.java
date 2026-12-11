package de.infolektuell.gradle.typst.tasks;

import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.RegularFile;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;
import java.nio.file.Files;

@CacheableTask
public abstract class MergePDFTask extends DefaultTask {
    @InputFiles
    @PathSensitive(PathSensitivity.NONE)
    public abstract ListProperty<RegularFile> getDocuments();

    @OutputFile
    public abstract RegularFileProperty getMerged();

    @TaskAction
    protected void merge() {
        try (final var outFile = Files.newOutputStream(getMerged().get().getAsFile().toPath())) {
            final var utility = new PDFMergerUtility();
            utility.setDestinationStream(outFile);
            for (var d : getDocuments().get()) {
                utility.addSource(d.getAsFile());
            }
            utility.mergeDocuments(null);
        } catch (Exception ignored) {
            throw new RuntimeException("Failed to write merged pdf to file.");
        }
    }
}
