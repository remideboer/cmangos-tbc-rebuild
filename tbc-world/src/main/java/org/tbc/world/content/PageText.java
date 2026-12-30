package org.tbc.world.content;

/** One page of a book, letter or sign, and the number of the next ({@code page_text}). */
public record PageText(int id, String text, int nextPage) {}
