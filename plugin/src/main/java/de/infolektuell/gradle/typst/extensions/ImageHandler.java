package de.infolektuell.gradle.typst.extensions;

import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.provider.SetProperty;

public interface ImageHandler {
    DirectoryProperty getSource();
    DirectoryProperty getConverted();
    SetProperty<String> getPassthroughFormats();
    Property<String> getOutputFormat();
}
