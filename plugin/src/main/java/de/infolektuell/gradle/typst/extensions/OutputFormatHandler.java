package de.infolektuell.gradle.typst.extensions;

import org.gradle.api.Action;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Nested;

public abstract class OutputFormatHandler {
    public sealed interface OutputFormat permits PDF, PNG, SVG {
        Property<Boolean> getEnabled();
    }

    public non-sealed interface PDF extends OutputFormat {
        Property<String> getStandard();
        Property<String> getMerged();
        ListProperty<String> getMerge();
    }

    public non-sealed interface PNG extends OutputFormat {
        Property<Integer> getPpi();
        Property<String> getFilenameTemplate();
    }

    public non-sealed interface SVG extends OutputFormat {
        Property<String> getFilenameTemplate();
    }

    @Nested
    public abstract PDF getPdf();

    public void pdf(Action<PDF> action) {
        action.execute(getPdf());
    }

    @Nested
    public abstract PNG getPng();

    public void png(Action<PNG> action) {
        action.execute(getPng());
    }

    @Nested
    public abstract SVG getSvg();

    public void svg(Action<SVG> action) {
        action.execute(getSvg());
    }
}
