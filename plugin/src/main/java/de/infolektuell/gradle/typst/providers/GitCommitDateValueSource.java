package de.infolektuell.gradle.typst.providers;

import org.gradle.api.provider.Property;
import org.gradle.api.provider.ValueSource;
import org.gradle.api.provider.ValueSourceParameters;
import org.gradle.process.ExecOperations;
import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import javax.inject.Inject;

public abstract class GitCommitDateValueSource implements ValueSource<String, GitCommitDateValueSource.Parameters> {
    public interface Parameters extends ValueSourceParameters {
        Property<String> getRevision();
    }

    @Override
    public String obtain() {
        final var s = new ByteArrayOutputStream();
        getExecOperations().exec(spec -> {
            spec.executable("git");
            spec.args("--no-pager", "show", "-s", "--format=%ct", getParameters().getRevision().getOrElse("HEAD"));
            spec.setStandardOutput(s);
        });
        return s.toString(Charset.defaultCharset()).trim();
    }

    @Inject
    protected abstract ExecOperations getExecOperations();
}
