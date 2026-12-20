package org.tbc.launcher;

/** Latest three lights. */
public record StatusSnapshot(StatusView mysql, StatusView auth, StatusView world) {
}
