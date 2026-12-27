package org.tbc.world.scripting;

/** One source file; {@code name} is its path below the script directory. */
public record ScriptFile(String name, String source) {
}
