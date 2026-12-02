package de.qomen.unsortierer;

import net.minecraft.world.entity.player.Input;
import org.junit.jupiter.api.Test;
import static de.qomen.unsortierer.ChatCommands.Movement.*;
import static org.junit.jupiter.api.Assertions.*;

class MovementRulesTest {
    @Test
    void freezeRemovesEveryGameplayInput() {
        assertEquals(Input.EMPTY, MovementRules.apply(new Input(true, true, true, true, true, true, true), FROZEN));
        for (String key : new String[]{"key.forward", "key.jump", "key.attack", "key.use", "key.drop",
                "key.swapOffhand", "key.inventory", "key.hotbar.1", "key.sneak", "key.sprint"}) {
            assertEquals(false, MovementRules.keyOverride(key, FROZEN), key);
        }
    }

    @Test
    void chatAndBasicWindowControlsRemainAvailableDuringFreeze() {
        for (String key : new String[]{"key.chat", "key.command", "key.screenshot", "key.fullscreen"}) {
            assertNull(MovementRules.keyOverride(key, FROZEN));
        }
    }

    @Test
    void forcedCrouchPreservesDirectionsAndPreventsJumpingAndSprinting() {
        Input result = MovementRules.apply(new Input(true, false, true, false, true, false, true), CROUCHING);
        assertEquals(new Input(true, false, true, false, false, true, false), result);
        assertEquals(true, MovementRules.keyOverride("key.sneak", CROUCHING));
        assertEquals(false, MovementRules.keyOverride("key.sprint", CROUCHING));
    }

    @Test
    void sittingBlocksDismountAndNormalModeRestoresTheOriginalInput() {
        Input original = new Input(false, true, false, true, true, true, true);
        assertEquals(new Input(false, true, false, true, false, false, false), MovementRules.apply(original, SITTING));
        assertSame(original, MovementRules.apply(original, NORMAL));
        assertNull(MovementRules.keyOverride("key.sneak", NORMAL));
    }

    @Test
    void movementEffectsApplyInTheAirAndCreativeFlight() {
        Input original = new Input(false, true, true, false, true, false, true);
        for (boolean flying : new boolean[]{false, true}) {
            assertEquals(Input.EMPTY, MovementRules.apply(original, FROZEN, false, flying, 0));
            assertEquals(new Input(true, false, false, false, true, false, true),
                    MovementRules.apply(original, RUNNING, false, flying, 0));
            assertEquals(new Input(false, true, true, false, false, true, false),
                    MovementRules.apply(original, CROUCHING, false, flying, 0));
            assertEquals(new Input(false, true, true, false, false, false, false),
                    MovementRules.apply(original, SITTING, false, flying, 0));
        }
    }

    @Test
    void creativeBounceAlternatesClimbAndDescentWithoutCancellingItself() {
        for (long time : new long[]{0, 499, 500, 999, 1000, 1499, 1500}) {
            Input result = MovementRules.apply(Input.EMPTY, BOUNCING, false, true, time);
            boolean up = (time / 500) % 2 == 0;
            assertEquals(up, result.jump());
            assertEquals(!up, result.shift());
            assertNotEquals(result.jump(), result.shift());
            assertFalse(result.sprint());
            assertEquals(result.jump(), MovementRules.bounceJump(true, time));
            assertEquals(result.shift(), MovementRules.bounceSneak(false, true, time));
        }
        Input falling = MovementRules.apply(Input.EMPTY, BOUNCING, false, false, 500);
        assertTrue(falling.jump());
        assertTrue(falling.shift());
    }
}
