package de.qomen.unsortierer;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

class ChaosShufflerTest {
    private record Stack(String variant, int count, int max) {}
    private static final Stack EMPTY = new Stack("empty", 0, 64);

    private static List<Stack> scatter(List<Stack> input, long seed) {
        return ChaosShuffler.scatter(input, EMPTY, Stack::count,
                (stack, count) -> new Stack(stack.variant(), count, stack.max()), new Random(seed));
    }

    private static Map<String, Integer> totals(List<Stack> input) {
        Map<String, Integer> totals = new HashMap<>();
        for (Stack stack : input) if (stack.count() > 0) totals.merge(stack.variant(), stack.count(), Integer::sum);
        return totals;
    }

    @Test
    void conservesEveryVariantAndFillsEveryPossibleSlotAcrossTenThousandInventories() {
        Random fixtures = new Random(381902);
        int[] sizes = {0, 1, 9, 27, 36, 54};
        for (int scenario = 0; scenario < 10_000; scenario++) {
            int size = sizes[fixtures.nextInt(sizes.length)];
            List<Stack> input = new ArrayList<>();
            for (int slot = 0; slot < size; slot++) {
                int max = new int[]{1, 16, 64}[fixtures.nextInt(3)];
                input.add(fixtures.nextBoolean() ? EMPTY
                        : new Stack("item-" + fixtures.nextInt(6) + ":data-" + fixtures.nextInt(9) + ":" + max,
                                1 + fixtures.nextInt(max), max));
            }
            List<Stack> snapshot = List.copyOf(input);
            List<Stack> result = scatter(input, fixtures.nextLong());
            assertEquals(size, result.size(), "slot count");
            assertEquals(totals(input), totals(result), "item and metadata conservation");
            assertEquals(snapshot, input, "input must not be mutated");
            int totalItems = input.stream().mapToInt(Stack::count).sum();
            assertEquals(Math.min(size, totalItems), result.stream().filter(s -> s.count() > 0).count());
            for (Stack stack : result) assertTrue(stack.count() >= 0 && stack.count() <= stack.max());
        }
    }

    @Test
    void splitsOneStackThroughoutAnEmptyDoubleChest() {
        List<Stack> input = new ArrayList<>(java.util.Collections.nCopies(54, EMPTY));
        input.set(0, new Stack("named-diamond", 64, 64));
        List<Stack> result = scatter(input, 17);
        assertEquals(54, result.stream().filter(s -> s.count() > 0).count());
        assertEquals(Map.of("named-diamond", 64), totals(result));
    }

    @Test
    void fullInventoryAndUnstackableItemsAreShuffledWithoutSplitting() {
        List<Stack> input = new ArrayList<>();
        for (int i = 0; i < 36; i++) input.add(new Stack("sword-with-data-" + i, 1, 1));
        List<Stack> result = scatter(input, 3);
        assertEquals(totals(input), totals(result));
        assertNotEquals(input, result);
        assertNotEquals(result, scatter(input, 4));
    }

    @Test
    void repeatedChaosConservesContents() {
        List<Stack> current = new ArrayList<>(java.util.Collections.nCopies(27, EMPTY));
        current.set(0, new Stack("diamond", 64, 64));
        current.set(1, new Stack("pearl", 16, 16));
        current.set(2, new Stack("custom-sword", 1, 1));
        Map<String, Integer> expected = totals(current);
        for (int click = 0; click < 1_000; click++) {
            current = scatter(current, click);
            assertEquals(expected, totals(current));
        }
    }
}
