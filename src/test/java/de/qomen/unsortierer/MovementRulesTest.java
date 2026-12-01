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
}
