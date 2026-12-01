package de.qomen.unsortierer;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/** A permutation of hotbar positions only: no splitting, pickup or dropping. */
public final class HotbarTwist {
    public record Swap(int first, int second) { }
    private HotbarTwist() { }
    public static List<Swap> plan(RandomGenerator random) {
        List<Swap> swaps = new ArrayList<>();
        for (int i = 8; i > 0; i--) {
            int j = random.nextInt(i + 1);
            if (i != j) swaps.add(new Swap(i, j));
        }
        if (swaps.isEmpty()) swaps.add(new Swap(0, 1));
        return List.copyOf(swaps);
    }
}
