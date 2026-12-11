package de.infolektuell.gradle.typst.extensions;

import java.util.Locale;
import java.util.regex.Pattern;
import org.gradle.api.Action;
import org.gradle.api.Named;
import org.gradle.api.NamedDomainObjectContainer;
import org.gradle.api.NamedDomainObjectSet;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.FileTree;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.Nested;

public abstract class SourceSetHandler implements Named {
    @Nested
    public abstract NamedDomainObjectContainer<DocumentHandler> getDocuments();

    @Nested
    public abstract NamedDomainObjectSet<SourceSetHandler> getIncludes();

    public void includes(Action<NamedDomainObjectSet<SourceSetHandler>> action) {
        action.execute(getIncludes());
    }

    public abstract DirectoryProperty getRoot();
    public abstract ListProperty<String> getExcludePatterns();
    public Provider<FileTree> getFiles() { return getRoot().zip(getExcludePatterns(), (r, x) -> r.getAsFileTree().matching(spec -> spec.exclude(x))); }
    public abstract DirectoryProperty getDestinationDir();
    public abstract MapProperty<String, String> getInputs();
    public abstract DirectoryProperty getFonts();

    @Nested
    public abstract ImageHandler getImages();

    public void images(Action<ImageHandler> action) {
        action.execute(getImages());
    }

    @Nested
    public abstract OutputFormatHandler getFormat();

    public void format(Action<OutputFormatHandler> action) {
        action.execute(getFormat());
    }

    public SourceSetHandler addSourceSet(SourceSetHandler s) {
        getIncludes().add(s);
        return this;
    }

    public SourceSetHandler addSourceSet(Provider<SourceSetHandler> s) {
        getIncludes().addLater(s);
        return this;
    }

    public String getConvertImagesTaskName() { return getTaskName("convert", "images"); }
    public String getTaskName(String verb, String format) { return verb + capitalize(getName()) + "Typst" + capitalize(format); }
    public String getTaskName(String verb, String document, String format) { return verb + capitalize(getName()) + capitalize(document) + capitalize(format) + "Typst"; }
    private String capitalize(String value) {
        return Pattern.compile("^[a-z]")
        .matcher(value).replaceFirst(r -> r.group().toUpperCase(Locale.ROOT));
    }
}
