package de.qomen.unsortierer;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import net.minecraft.world.entity.player.Input;
import org.junit.jupiter.api.Test;
import static de.qomen.unsortierer.ChatCommands.Action.*;
import static de.qomen.unsortierer.ChatCommands.Movement.*;
import static org.junit.jupiter.api.Assertions.*;

class NewEffectsTest {
    @Test
    void allNewCommandsAreOwnerOnlyAndMeisterUsesTheRequestedName() {
        String[] commands = {".matrix", ".update", ".Mirror", ".Meister", ".Twist", ".Twistinv", ".orgasm", ".hangover", ".run", ".trip", ".cords"};
        ChatCommands.Action[] actions = {MATRIX, UPDATE, MIRROR, MEISTER, TWIST, TWISTINV, BOUNCE, HANGOVER, RUN, TRIP, CORDS};
        for (int i = 0; i < commands.length; i++) {
            assertEquals(actions[i], new ChatCommands().receive("xqomenx", commands[i], 0).action());
            assertEquals(NONE, new ChatCommands().receive("WilderGeist", commands[i], 0).action());
            assertEquals(NONE, new ChatCommands().receive("Steve", commands[i], 0).action());
        }
        assertEquals(SAY, new ChatCommands().receive("xqomenx", ".boss", 0).action());
        assertEquals(SIT, new ChatCommands().receive("WilderGeist", ".sitz", 0).action());
    }

    @Test
    void mirrorRemapsAllFourKeysBijectivelyAndChangesEveryFiveSeconds() {
        for (int seed = -100; seed < 100; seed++) {
            ControlMirror.Mapping previous = null;
            for (int epoch = 0; epoch < 12; epoch++) {
                var mapping = ControlMirror.mapping(seed, epoch);
                assertEquals(4, new HashSet<>(mapping.destinations()).size());
                assertNotEquals(List.of(0, 1, 2, 3), mapping.destinations());
                if (previous != null) {
                    assertNotEquals(previous.destinations(), mapping.destinations());
                    assertFalse(previous.swapMouseAxes() == mapping.swapMouseAxes()
                            && previous.mouseXSign() == mapping.mouseXSign() && previous.mouseYSign() == mapping.mouseYSign());
                }
                Input remapped = mapping.apply(new Input(true, false, false, false, true, true, false));
                int pressed = (remapped.forward() ? 1 : 0) + (remapped.backward() ? 1 : 0)
                        + (remapped.left() ? 1 : 0) + (remapped.right() ? 1 : 0);
                assertEquals(1, pressed);
                assertTrue(remapped.jump());
                assertTrue(remapped.shift());
                var mouse = mapping.mouse(3, 4);
                assertEquals(25, mouse.x() * mouse.x() + mouse.y() * mouse.y());
                previous = mapping;
            }
        }
    }

    @Test
    void repeatedMirrorActivationsDifferAndExpire() {
        var commands = new ChatCommands(new Random(318));
        commands.receive("xqomenx", ".mirror", 0);
        var first = commands.mirrorMapping(0);
        assertNotNull(first);
        assertEquals(first, commands.mirrorMapping(4999));
        assertNotEquals(first, commands.mirrorMapping(5000));
        commands.receive("xqomenx", ".mirror", 1000);
        assertNotEquals(first, commands.mirrorMapping(1000));
        assertNull(commands.mirrorMapping(61_000));
    }

    @Test
    void bouncingLastsTwoMinutesAndCrouchesOnlyInTheAir() {
        var commands = new ChatCommands();
        commands.receive("xqomenx", ".orgasm", 2000);
        assertEquals(BOUNCING, commands.movement(121_999));
        assertEquals(NORMAL, commands.movement(122_000));
        Input original = new Input(true, false, false, true, false, true, true);
        Input onGround = MovementRules.apply(original, BOUNCING, true);
        Input inAir = MovementRules.apply(original, BOUNCING, false);
        assertTrue(onGround.jump());
        assertFalse(onGround.shift());
        assertTrue(inAir.jump());
        assertTrue(inAir.shift());
        assertFalse(inAir.sprint());
        assertTrue(inAir.forward());
        assertTrue(inAir.right());
    }

    @Test
    void runForcesForwardWithoutEditingSavedBindingsAndFreeRestoresNormal() {
        var commands = new ChatCommands();
        commands.receive("xqomenx", ".run", 0);
        assertEquals(RUNNING, commands.movement(59_999));
        assertEquals(NORMAL, commands.movement(60_000));
        assertEquals(new Input(true, false, false, false, false, false, true), MovementRules.apply(Input.EMPTY, RUNNING));
        commands.receive("xqomenx", ".mirror", 61_000);
        commands.receive("xqomenx", ".frei", 61_001);
        assertEquals(NORMAL, commands.movement(61_001));
        assertNull(commands.mirrorMapping(61_001));
    }

    @Test
    void visualEffectsExpireIndependentlyAndCanBeStoppedByTheOwner() {
        VisualEffects effects = new VisualEffects();
        effects.startMatrix(0, 4, true);
        effects.startMaster(0);
        effects.startPumpkin(0);
        effects.startTrip(0);
        assertTrue(effects.matrix(17_999));
        assertFalse(effects.matrix(18_000));
        assertTrue(effects.master(19_999));
        assertFalse(effects.master(20_000));
        assertTrue(effects.pumpkin(59_999));
        assertFalse(effects.pumpkin(60_000));
        assertFalse(effects.trip(60_000));
        effects.startMatrix(70_000, 1, false);
        effects.startMaster(70_000);
        effects.startPumpkin(70_000);
        effects.startTrip(70_000);
        effects.stop();
        assertFalse(effects.matrix(70_001));
        assertFalse(effects.master(70_001));
        assertFalse(effects.pumpkin(70_001));
        assertFalse(effects.trip(70_001));
    }

    @Test
    void rendererFitsSupportedViewportsAndHasABoundedDrawCost() {
        for (int[] viewport : new int[][]{{160,120},{320,180},{640,360},{1920,1080}}) {
            int width = viewport[0], height = viewport[1];
            for (long time : new long[]{0, 1000, 5000, 14_000, 16_000, 17_500}) {
                int[] draws = {0};
                var canvas = new MatrixRenderer.Canvas() {
                    public void fill(int x1,int y1,int x2,int y2,int color) {
                        assertTrue(x1 >= 0 && y1 >= 0 && x2 <= width && y2 <= height);
                        assertTrue(x2 >= x1 && y2 >= y1);
                        draws[0]++;
                    }
                    public void text(String text,int x,int y,int color) {
                        assertTrue(x >= 0 && y >= 0 && x + width(text) <= width && y + 9 <= height, text);
                        draws[0]++;
                    }
                    public int width(String text) { return text.length() * 6; }
                    public int lineHeight() { return 9; }
                };
                MatrixRenderer.render(canvas, width, height, time, 823, false);
                MatrixRenderer.master(canvas, width, height);
                assertTrue(draws[0] < 1600);
            }
        }
    }
}
