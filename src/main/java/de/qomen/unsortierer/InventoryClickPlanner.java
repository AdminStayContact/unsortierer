package de.qomen.unsortierer;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/** Ordinary vanilla clicks. Every batch starts and finishes with an empty cursor. */
public final class InventoryClickPlanner {
    public interface Stacks<T> {
        int count(T stack);
        boolean sameItem(T first, T second);
        T copy(T stack, int count);
        T empty();
    }
    public enum Operation { PICKUP, SWAP }
    public record Click(int slot, int button, Operation operation) {
        public Click(int slot, int button) { this(slot, button, Operation.PICKUP); }
    }
    public record Batch<T>(List<Click> clicks, List<T> after) { }
    public record Plan<T>(List<T> initial, List<Batch<T>> batches) { }

    private InventoryClickPlanner() { }

    public static <T> Plan<T> plan(List<T> input, Stacks<T> stacks, RandomGenerator random, int hotbarBufferIndex) {
        return plan(input, stacks, random, hotbarBufferIndex, true);
    }

    /** Reorders whole stacks without splitting or merging them. */
    public static <T> Plan<T> permutation(List<T> input, Stacks<T> stacks, RandomGenerator random, int hotbarBufferIndex) {
        return plan(input, stacks, random, hotbarBufferIndex, false);
    }

    private static <T> Plan<T> plan(List<T> input, Stacks<T> stacks, RandomGenerator random, int hotbarBufferIndex, boolean splitStacks) {
        List<T> state = new ArrayList<>(snapshot(input, stacks));
        List<T> initial = snapshot(input, stacks);
        List<Batch<T>> batches = new ArrayList<>();
        while (splitStacks) {
            List<Integer> empty = new ArrayList<>();
            List<Integer> splittable = new ArrayList<>();
            for (int i = 0; i < state.size(); i++) {
                int count = stacks.count(state.get(i));
                if (count == 0) empty.add(i);
                else if (count > 1) splittable.add(i);
            }
            if (empty.isEmpty() || splittable.isEmpty()) break;
            int from = splittable.get(random.nextInt(splittable.size()));
            int to = empty.get(random.nextInt(empty.size()));
            T original = state.get(from);
            int amount = stacks.count(original);
            int upper = random.nextInt(3) == 0 ? amount - 1 : Math.min(8, amount - 1);
            int cut = 1 + random.nextInt(upper);
            List<Click> clicks = transfer(from, to, cut);
            state.set(from, stacks.copy(original, amount - cut));
            state.set(to, stacks.copy(original, cut));
            batches.add(new Batch<>(List.copyOf(clicks), snapshot(state, stacks)));
        }

        for (int i = state.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            if (i == j) continue;
            T a = state.get(i), b = state.get(j);
            int ca = stacks.count(a), cb = stacks.count(b);
            if (ca == 0 && cb == 0) continue;
            if (ca == cb && stacks.sameItem(a, b)) continue;
            // Hotbar swaps bypass merge and bundle-click behavior. The buffer is
            // restored within the same transaction, even when it is in this area.
            List<Click> clicks = hotbarBufferIndex == i ? List.of(swap(j))
                    : hotbarBufferIndex == j ? List.of(swap(i))
                    : List.of(swap(i), swap(j), swap(i));
            state.set(i, b);
            state.set(j, a);
            batches.add(new Batch<>(List.copyOf(clicks), snapshot(state, stacks)));
        }
        return new Plan<>(initial, List.copyOf(batches));
    }

    private static Click swap(int index) { return new Click(index, 0, Operation.SWAP); }

    private static List<Click> transfer(int from, int to, int amount) {
        List<Click> clicks = new ArrayList<>(amount + 2);
        clicks.add(new Click(from, 0));
        for (int n = 0; n < amount; n++) clicks.add(new Click(to, 1));
        clicks.add(new Click(from, 0));
        return clicks;
    }

    private static <T> List<T> snapshot(List<T> values, Stacks<T> stacks) {
        List<T> result = new ArrayList<>(values.size());
        for (T stack : values) result.add(stacks.count(stack) == 0 ? stacks.empty()
                : stacks.copy(stack, stacks.count(stack)));
        return List.copyOf(result);
    }
}
