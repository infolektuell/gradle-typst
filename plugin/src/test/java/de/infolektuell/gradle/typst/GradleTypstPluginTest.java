package de.infolektuell.gradle.typst;

import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import static org.junit.jupiter.api.Assertions.assertNotNull;

public class GradleTypstPluginTest {
    @Test
    @DisplayName("plugin registers dsl extension")
    void registersExtension() {
        // Create a test project and apply the plugin
        final var project = ProjectBuilder.builder().build();
        project.getPlugins().apply(GradleTypstPlugin.PLUGIN_NAME);

        // Verify the result
        assertNotNull(project.getExtensions().findByName("typst"));
    }
}
