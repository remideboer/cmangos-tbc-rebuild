package org.tbc.world.content;

/** Reads a text from a row, with an empty text for NULL. */
final class SqlText {

    private SqlText() {
    }

    static String nz(String s) {
        return s == null ? "" : s;
    }
}
