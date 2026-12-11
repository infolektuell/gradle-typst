package de.infolektuell.gradle.typst.extensions;

import org.gradle.api.Named;
import org.gradle.api.provider.MapProperty;

public interface DocumentHandler extends Named {
    MapProperty<String, String> getInputs();
}
