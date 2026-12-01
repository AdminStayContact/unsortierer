package de.qomen.unsortierer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;
import java.util.random.RandomGenerator;

/** Splits copies of stacks, fills available slots and shuffles the entire area. */
public final class ChaosShuffler {
    private ChaosShuffler() {}

    public interface StackCopy<T> {
        T withCount(T original, int count);
    }

    public static <T> List<T> scatter(List<T> input, T empty,
            ToIntFunction<T> count, StackCopy<T> copy, RandomGenerator random) {
        List<T> pieces = new ArrayList<>(input.size());
        List<Integer> splittable = new ArrayList<>();

        for (T stack : input) {
            int amount = count.applyAsInt(stack);
            if (amount > 0) {
                if (amount > 1) splittable.add(pieces.size());
                pieces.add(copy.withCount(stack, amount));
            }
        }

        while (pieces.size() < input.size() && !splittable.isEmpty()) {
            int candidate = random.nextInt(splittable.size());
            int index = splittable.get(candidate);
            T original = pieces.get(index);
            int amount = count.applyAsInt(original);
            // Mix tiny fragments with larger, uneven chunks.
            int upperBound = random.nextInt(3) == 0 ? amount - 1 : Math.min(8, amount - 1);
            int cut = 1 + random.nextInt(upperBound);
            pieces.set(index, copy.withCount(original, amount - cut));
            if (amount - cut == 1) {
                splittable.set(candidate, splittable.getLast());
                splittable.removeLast();
            }
            if (cut > 1) splittable.add(pieces.size());
            pieces.add(copy.withCount(original, cut));
        }

        while (pieces.size() < input.size()) pieces.add(empty);
        for (int i = pieces.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            T previous = pieces.get(i);
            pieces.set(i, pieces.get(j));
            pieces.set(j, previous);
        }
        return pieces;
    }
}
