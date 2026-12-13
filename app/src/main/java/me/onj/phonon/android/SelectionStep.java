package me.onj.phonon.android;

import java.util.List;

final class SelectionStep {
    private SelectionStep() { }

    static <T> T adjacent(List<T> choices, T current, int direction) {
        int index = choices.indexOf(current);
        if (index < 0 || choices.size() < 2) return null;
        return choices.get(Math.floorMod(index + direction, choices.size()));
    }
}
