package de.infolektuell.gradle.typst.attributes;

import org.gradle.api.Named;
import org.gradle.api.attributes.Attribute;

public interface DocumentName extends Named {
    Attribute<DocumentName> DOCUMENT_NAME_ATTRIBUTE = Attribute.of("typst.document.name", DocumentName.class);
}
