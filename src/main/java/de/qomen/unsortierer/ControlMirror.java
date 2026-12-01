package de.qomen.unsortierer;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.player.Input;

/** Temporary bijections; this never edits the user's saved key bindings or mouse settings. */
public final class ControlMirror {
    private static final List<List<Integer>> PERMUTATIONS = permutations();
    public record Delta(double x, double y) { }
    public record Mapping(List<Integer> destinations, boolean swapMouseAxes, int mouseXSign, int mouseYSign) {
        public Input apply(Input input) {
            boolean[] source = {input.forward(), input.backward(), input.left(), input.right()};
            boolean[] output = new boolean[4];
            for (int i = 0; i < 4; i++) output[destinations.get(i)] = source[i];
            return new Input(output[0], output[1], output[2], output[3], input.jump(), input.shift(), input.sprint());
        }
        public Delta mouse(double x, double y) {
            return new Delta((swapMouseAxes ? y : x) * mouseXSign, (swapMouseAxes ? x : y) * mouseYSign);
        }
    }

    private ControlMirror() { }
    public static Mapping mapping(long seed, long epoch) {
        int keyIndex = (int) Math.floorMod(seed + epoch * 7, PERMUTATIONS.size());
        int mouseMode = 1 + (int) Math.floorMod(seed / 23 + epoch * 3, 7);
        return new Mapping(PERMUTATIONS.get(keyIndex), (mouseMode & 1) != 0,
                (mouseMode & 2) == 0 ? 1 : -1, (mouseMode & 4) == 0 ? 1 : -1);
    }

    private static List<List<Integer>> permutations() {
        List<List<Integer>> values = new ArrayList<>();
        for (int a = 0; a < 4; a++) for (int b = 0; b < 4; b++)
            for (int c = 0; c < 4; c++) for (int d = 0; d < 4; d++) {
                if (a == b || a == c || a == d || b == c || b == d || c == d) continue;
                if (a == 0 && b == 1 && c == 2 && d == 3) continue;
                values.add(List.of(a, b, c, d));
            }
        return List.copyOf(values);
    }
}
