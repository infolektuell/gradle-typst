package de.infolektuell.gradle.typst.attributes;

import org.gradle.api.Named;
import org.gradle.api.attributes.Attribute;

public interface DocumentFormat extends Named {
    Attribute<DocumentFormat> DOCUMENT_FORMAT_ATTRIBUTE = Attribute.of("typst.document.format", DocumentFormat.class);
    String PDF = "pdf";
    String PNG = "png";
    String SVG = "svg";
}
