package de.infolektuell.gradle.typst;

import de.infolektuell.gradle.typst.attributes.DocumentFormat;
import de.infolektuell.gradle.typst.attributes.DocumentName;
import de.infolektuell.gradle.typst.extensions.TypstExtension;
import de.infolektuell.gradle.typst.service.TypstDataStore;
import de.infolektuell.gradle.typst.tasks.ConvertImagesTask;
import de.infolektuell.gradle.typst.tasks.MergePDFTask;
import de.infolektuell.gradle.typst.tasks.TypstCompileTask;
import de.infolektuell.gradle.typst.tasks.TypstCompileTask.TypstDirectoryOutput;
import de.infolektuell.gradle.typst.tasks.TypstCompileTask.TypstFileOutput;
import de.infolektuell.gradle.typst.transforms.UnzipTransform;
import java.net.URI;
import javax.inject.Inject;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.artifacts.component.ModuleComponentIdentifier;
import org.gradle.api.artifacts.repositories.IvyArtifactRepository.MetadataSources;
import org.gradle.api.artifacts.type.ArtifactTypeDefinition;
import org.gradle.api.attributes.LibraryElements;
import org.gradle.api.component.SoftwareComponentFactory;
import org.gradle.api.file.ProjectLayout;
import org.gradle.api.file.RegularFile;
import org.gradle.api.model.ObjectFactory;
import org.gradle.api.plugins.BasePlugin;
import org.jspecify.annotations.NonNull;

@SuppressWarnings("UnstableApiUsage")
public abstract class GradleTypstPlugin implements Plugin<Project> {
        static final String PLUGIN_NAME = "de.infolektuell.typst";

    @Override
    public void apply(@NonNull Project project) {
        final var store = new TypstDataStore();
        final var extension = getObjects().newInstance(TypstExtension.class);
        project.getExtensions().add(TypstExtension.EXTENSION_NAME, extension);
        extension.getVersion().convention("v0.15.0");
        if (store.hasPackages()) extension.getLocalPackages().convention(getLayout().getProjectDirectory().dir(store.getPackageDir().toString()));

        project.getRepositories().exclusiveContent(content -> {
            content.forRepository(() -> project.getRepositories().ivy(repo -> {
                repo.setName("GitHub Release Assets");
                repo.setUrl(URI.create("https://github.com"));
                repo.metadataSources(MetadataSources::artifact);
                repo.patternLayout(l -> l.artifact("[organisation]/[artifact]/releases/download/[revision]/typst-[classifier](.[ext])"));
            }));
            content.filter(filter -> filter.includeModule("typst", "typst"));
        });
        project.getDependencies().artifactTypes(t -> {
            t.register("zip",
                ext -> ext.getAttributes().attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, getObjects().named(LibraryElements.class, "archive"))
            );
            t.register("tar.xz",
                ext -> ext.getAttributes().attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, getObjects().named(LibraryElements.class, "archive"))
            );
        });
        project.getDependencies().registerTransform(UnzipTransform.class, transform -> {
            transform.getFrom().attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, getObjects().named(LibraryElements.class, "archive"));
            transform.getTo().attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, getObjects().named(LibraryElements.class, "executable"));
        });
        final var buildScope = project.getConfigurations().dependencyScope("build");
        project.getDependencies().addProvider("build", extension.getVersion().map(store::getDependencyNotation));
        final var component = getComponentFactory().adhoc("typst");
        project.getComponents().add(component);

        extension.getSourceSets().configureEach(s -> {
            s.getRoot().convention(getLayout().getProjectDirectory().dir("src/" + s.getName()));
            s.getExcludePatterns().set(extension.getExcludePatterns());
            s.getDestinationDir().convention(getLayout().getBuildDirectory().dir("typst/" + s.getName()));
            s.getFonts().convention(s.getRoot().dir("fonts"));
                s.images(images -> {
                    images.getSource().convention(s.getRoot().dir("images"));
                    images.getConverted().convention(getLayout().getBuildDirectory().dir("generated/typst/images/" + s.getName()));
                    images.getPassthroughFormats().convention(extension.getVersion().map(store::getSupportedImageFormats));
                    images.getOutputFormat().convention("png");
                });
            final var relativizedImages = s.getImages().getConverted().map(d -> {
                final var r = getLayout().getProjectDirectory().getAsFile().toPath();
                final var c = d.getAsFile().toPath();
                return "/" + c.subpath(r.getNameCount(), c.getNameCount());
            });
                s.getInputs().put(s.getName() + "-converted-images", relativizedImages);
            s.format(format -> {
                format.getPng().getPpi().convention(144);
                format.getPng().getFilenameTemplate().convention("{p}-of-{t}.png");
                format.getSvg().getFilenameTemplate().convention("{p}-of-{t}.svg");
            });
        });

        final var buildTools = project.getConfigurations().resolvable("buildTools",
            config -> config.extendsFrom(buildScope.get())
        );
        final var typstTool = buildTools.map(
            c -> c.getIncoming().artifactView(v -> {
                v.componentFilter(f -> f instanceof ModuleComponentIdentifier && ((ModuleComponentIdentifier) f).getModule().equals("typst"));
                v.getAttributes().attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, getObjects().named(LibraryElements.class, "executable"));
            }).getFiles().getAsFileTree().matching(m -> m.include("**/" + store.getExecutableName())).getSingleFile()
        );
        project.getTasks().withType(TypstCompileTask.class).configureEach(task -> {
            task.getExecutable().convention(extension.getExecutable().orElse(getLayout().file(typstTool)));
            task.getPackagePath().set(extension.getLocalPackages());
            task.getPackageCachePath().set(store.getPackageCacheDir().toString());
            task.getRoot().convention(getLayout().getProjectDirectory().getAsFile().getAbsolutePath());
            task.getCreationTimestamp().convention(extension.getCreationTimestamp());
            task.getUseSystemFonts().convention(false);
        });

        extension.getSourceSets().all(s -> {
            final var convertImagesTask = project.getTasks().register(s.getConvertImagesTaskName(), ConvertImagesTask.class, task -> {
                task.getSource().convention(s.getImages().getSource().filter(d -> d.getAsFile().exists()));
                task.getTarget().convention(s.getImages().getConverted());
                task.getQuality().convention(100);
                task.getPassthroughFormats().convention(s.getImages().getPassthroughFormats());
                task.getOutputFormat().convention(s.getImages().getOutputFormat());
            });
            final var convertedImagesProvider = convertImagesTask.flatMap(ConvertImagesTask::getTarget);
            final var compilePdfTask = project.getTasks().register(s.getTaskName("compile", "pdf"), task -> {
                task.setGroup("Build");
                task.setDescription(String.format("Compiles the documents in the %s source set to PDF", s.getName()));
            });
            final var compilePngTask = project.getTasks().register(s.getTaskName("compile", "png"), task -> {
                task.setGroup("Build");
                task.setDescription(String.format("Compiles the documents in the %s source set to PDF", s.getName()));
            });
            final var compileSvgTask = project.getTasks().register(s.getTaskName("compile", "svg"), task -> {
                task.setGroup("Build");
                task.setDescription(String.format("Compiles the documents in the %s source set to SVG", s.getName()));
            });
            final var compileTask = project.getTasks().register(s.getTaskName("compile", ""), task -> {
                task.setGroup("build");
                task.setDescription("Compiles all typst documents in the " + s.getName() + " source set.");
            });
            final var pdfTasks = getObjects().mapProperty(String.class, RegularFile.class);
            s.getDocuments().all(document -> {
                final var typstSource = s.getRoot().file("typst/" + document.getName() + ".typ");
                final var pdfTask = project.getTasks().register(s.getTaskName("compile", document.getName(), "pdf"), TypstCompileTask.class, task -> {
                    final var format = s.getFormat().getPdf();
                    task.getTypstSource().convention(typstSource);
                    task.getPdfStandard().set(format.getStandard());
                    s.getIncludes().all(include -> {
                        task.getInputs().files(include.getFiles(), project.getTasks().named(include.getConvertImagesTaskName()));
                        task.getVariables().putAll(include.getInputs());
                        task.getFontDirectories().add(include.getFonts());
                    });
                    task.getInputs().files(s.getFiles(), convertedImagesProvider);
                    task.getVariables().putAll(s.getInputs());
                    task.getVariables().putAll(document.getInputs());
                    task.getFontDirectories().add(s.getFonts());
                    final var output = getObjects().newInstance(TypstFileOutput.class);
                    output.getOutputFile().convention(s.getDestinationDir().file("pdf/" + document.getName() + ".pdf"));
                    task.getTypstOutput().convention(output);
                });
                final var pdf = getLayout().file(pdfTask.map(t -> project.file(t.getOutputs().getFiles().getSingleFile())));
                pdfTasks.put(document.getName(), pdf);

                final var pngTask = project.getTasks().register(s.getTaskName("compile", document.getName(), "png"), TypstCompileTask.class, task -> {
                    final var format = s.getFormat().getPng();
                    task.getTypstSource().convention(typstSource);
                    task.getPpi().set(format.getPpi());
                    s.getIncludes().all(include -> {
                        task.getVariables().putAll(include.getInputs());
                        task.getFontDirectories().add(include.getFonts());
                        task.getInputs().files(include.getFiles(), project.getTasks().named(include.getConvertImagesTaskName()));
                    });
                    task.getVariables().putAll(s.getInputs());
                    task.getVariables().putAll(document.getInputs());
                    task.getFontDirectories().add(s.getFonts());
                    task.getInputs().files(s.getFiles(), convertedImagesProvider);
                    final var output = getObjects().newInstance(TypstDirectoryOutput.class);
                    output.getOutputDirectory().convention(s.getDestinationDir().dir("png/" + document.getName()));
                    output.getFileNameTemplate().convention(format.getFilenameTemplate());
                    task.getTypstOutput().convention(output);
                });
                final var svgTask = project.getTasks().register(s.getTaskName("compile", document.getName(), "svg"), TypstCompileTask.class, task -> {
                    final var format = s.getFormat().getSvg();
                    task.getTypstSource().convention(typstSource);
                    s.getIncludes().all(include -> {
                        task.getVariables().putAll(include.getInputs());
                        task.getFontDirectories().add(include.getFonts());
                        task.getInputs().files(include.getFiles(), project.getTasks().named(include.getConvertImagesTaskName()));
                    });
                    task.getVariables().putAll(s.getInputs());
                    task.getVariables().putAll(document.getInputs());
                    task.getFontDirectories().add(s.getFonts());
                    task.getInputs().files(s.getFiles(), convertedImagesProvider);
                    final var output = getObjects().newInstance(TypstDirectoryOutput.class);
                    output.getOutputDirectory().convention(s.getDestinationDir().dir("svg/" + document.getName()));
                    output.getFileNameTemplate().convention(format.getFilenameTemplate());
                    task.getTypstOutput().convention(output);
                });
                compilePdfTask.configure(
                    task -> task.dependsOn(pdfTask)
                );
                compilePngTask.configure(
                    task -> task.dependsOn(pngTask)
                );
                compileSvgTask.configure(
                    task -> task.dependsOn(svgTask)
                );
                compileTask.configure(
                    task -> task.dependsOn(pdfTask, pngTask, svgTask)
                );
                final var consumable = project.getConfigurations().consumable(s.getName() + document.getName() + "Document", c -> {
                    c.attributes(a -> {
                        a.attribute(DocumentName.DOCUMENT_NAME_ATTRIBUTE, getObjects().named(DocumentName.class, document.getName()));
                        a.attribute(DocumentFormat.DOCUMENT_FORMAT_ATTRIBUTE, getObjects().named(DocumentFormat.class, DocumentFormat.PDF));
                        a.attribute(ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE, "pdf");
                    });
                    c.outgoing(o -> {
                        o.artifact(pdfTask, a -> a.setType("pdf"));
                        o.getVariants().register("png", v -> {
                            v.attributes(a -> {
                                a.attribute(DocumentFormat.DOCUMENT_FORMAT_ATTRIBUTE, getObjects().named(DocumentFormat.class, DocumentFormat.PNG));
                                a.attribute(ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE, ArtifactTypeDefinition.DIRECTORY_TYPE);
                            });
                            v.artifact(pngTask, a -> a.setType(ArtifactTypeDefinition.DIRECTORY_TYPE));
                        });
                        o.getVariants().register("svg", v -> {
                            v.attributes(a -> {
                                a.attribute(DocumentFormat.DOCUMENT_FORMAT_ATTRIBUTE, getObjects().named(DocumentFormat.class, DocumentFormat.SVG));
                                a.attribute(ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE, ArtifactTypeDefinition.DIRECTORY_TYPE);
                            });
                            v.artifact(svgTask, a -> a.setType(ArtifactTypeDefinition.DIRECTORY_TYPE));
                        });
                    });
                });
                component.addVariantsFromConfiguration(consumable, v -> v.mapToMavenScope("runtime"));
            });
            final var documents = pdfTasks.zip(s.getFormat().getPdf().getMerge(),
                (tasks, names) -> names.stream().map(tasks::get).toList()
            );
            final var mergeTask = project.getTasks().register(s.getTaskName("merge", "pdf"), MergePDFTask.class, task -> {
                task.getDocuments().convention(documents);
                task.getMerged().convention(s.getDestinationDir().zip(s.getFormat().getPdf().getMerged().orElse(s.getName()), (dir, name) -> dir.dir("merged").file(name + ".pdf")));
            });
            final var mergedConsumable = project.getConfigurations().consumable(s.getName() + "Document", c -> {
                c.attributes(a -> {
                    a.attribute(DocumentName.DOCUMENT_NAME_ATTRIBUTE, getObjects().named(DocumentName.class, s.getName()));
                    a.attribute(DocumentFormat.DOCUMENT_FORMAT_ATTRIBUTE, getObjects().named(DocumentFormat.class, DocumentFormat.PDF));
                    a.attribute(ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE, "pdf");
                });
                c.getOutgoing().artifact(mergeTask, a -> a.setType("pdf"));
            });
            component.addVariantsFromConfiguration(mergedConsumable, v -> v.mapToMavenScope("runtime"));
            project.getPluginManager().withPlugin("base",
                p -> project.getTasks().named(BasePlugin.ASSEMBLE_TASK_NAME, it -> it.dependsOn(compileTask))
            );
        });
    }

    @Inject
    protected abstract ProjectLayout getLayout();

    @Inject
    protected abstract ObjectFactory getObjects();

    @Inject
    protected abstract SoftwareComponentFactory getComponentFactory();
}
