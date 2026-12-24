package org.tbc.world.world;

/**
 * Runs a list of tasks that must not stop each other: a fault in one waits until the rest is done. The first fault
 * then goes on to the caller, with the others attached, so nothing passes in silence.
 */
final class EachOnItsOwn {
    private RuntimeException first;

    void run(Runnable task) {
        try {
            task.run();
        } catch (RuntimeException e) {
            if (first == null) {
                first = e;
            } else if (first != e) {
                first.addSuppressed(e);
            }
        }
    }

    void rethrow() {
        if (first != null) {
            throw first;
        }
    }
}
