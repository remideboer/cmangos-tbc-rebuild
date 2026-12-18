package org.tbc.world.living;

/** What a situation asks the world to do. The set is closed. */
public sealed interface Directive {
    record StartEvent(int eventId) implements Directive {}

    record StopEvent(int eventId) implements Directive {}

    record OfferQuest(int questId) implements Directive {}
}
