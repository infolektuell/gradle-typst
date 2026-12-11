package de.infolektuell.gradle.typst.extensions;

import org.gradle.api.NamedDomainObjectContainer;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Nested;

public abstract class TypstExtension {
    public static final String EXTENSION_NAME = "typst";

    @Nested
    public abstract NamedDomainObjectContainer<SourceSetHandler> getSourceSets();
    public abstract RegularFileProperty getExecutable();
    public abstract Property<String> getVersion();
    public abstract Property<String> getCreationTimestamp();
    public abstract DirectoryProperty getLocalPackages();
    public abstract ListProperty<String> getExcludePatterns();
}
