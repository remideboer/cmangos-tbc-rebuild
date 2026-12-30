package org.tbc.world;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JavaSourceTest {
    @Test
    void codeLinesWhenFileHasCommentsShouldLeaveOnlyCode() {
        assertEquals(List.of("class A {", "    int a; // counts", "    int b;", "}"), JavaSource.codeLines(List.of(
                "/**", " * Header.", " */", "class A {", "    // note", "    int a; // counts", "",
                "    /** One line. */", "    int b;", "}")));
    }

    @Test
    void typeHasJavadocWhenHeaderStandsAboveTypeShouldBeTrue() {
        assertTrue(JavaSource.typeHasJavadoc(List.of("package a;", "", "/**", " * Header.", " */", "public final class A {")));
        assertTrue(JavaSource.typeHasJavadoc(List.of("package a;", "/** Header. */", "@FunctionalInterface", "interface A {")));
    }

    @Test
    void typeHasJavadocWhenOnlyAFieldOrTheLicenceHasACommentShouldBeFalse() {
        assertFalse(JavaSource.typeHasJavadoc(List.of("package a;", "import b.C;", "", "public class A {", "    /** Field. */")));
        assertFalse(JavaSource.typeHasJavadoc(List.of("/** Licence. */", "package a;", "", "record A(int b) {}")));
        assertFalse(JavaSource.typeHasJavadoc(List.of("package a;", "/* No Javadoc. */", "class A {")));
    }
}
