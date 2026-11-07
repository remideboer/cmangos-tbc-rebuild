package org.tbc.world.entity;

import java.util.Collection;
import java.util.function.Predicate;

/** Unit aura holders. A companion body can observe adds, refreshes, and removals. */
public final class AuraList extends java.util.ArrayList<Unit.Aura> {
    private Runnable afterChange;

    public void onChange(Runnable afterChange) {
        this.afterChange = afterChange;
    }

    private void changed() {
        if (afterChange != null) {
            afterChange.run();
        }
    }

    @Override
    public boolean add(Unit.Aura aura) {
        boolean added = super.add(aura);
        changed();
        return added;
    }

    @Override
    public void add(int index, Unit.Aura aura) {
        super.add(index, aura);
        changed();
    }

    @Override
    public boolean addAll(Collection<? extends Unit.Aura> c) {
        boolean added = super.addAll(c);
        if (added) {
            changed();
        }
        return added;
    }

    @Override
    public boolean addAll(int index, Collection<? extends Unit.Aura> c) {
        boolean added = super.addAll(index, c);
        if (added) {
            changed();
        }
        return added;
    }

    @Override
    public Unit.Aura set(int index, Unit.Aura aura) {
        Unit.Aura previous = super.set(index, aura);
        changed();
        return previous;
    }

    @Override
    public Unit.Aura remove(int index) {
        Unit.Aura removed = super.remove(index);
        changed();
        return removed;
    }

    @Override
    public boolean remove(Object o) {
        boolean removed = super.remove(o);
        if (removed) {
            changed();
        }
        return removed;
    }

    @Override
    public boolean removeIf(Predicate<? super Unit.Aura> filter) {
        boolean removed = super.removeIf(filter);
        if (removed) {
            changed();
        }
        return removed;
    }

    @Override
    public void clear() {
        if (isEmpty()) {
            return;
        }
        super.clear();
        changed();
    }
}
