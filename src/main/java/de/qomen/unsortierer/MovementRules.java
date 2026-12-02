package de.qomen.unsortierer;

import net.minecraft.world.entity.player.Input;

public final class MovementRules {
    private MovementRules() { }
    public static Input apply(Input input, ChatCommands.Movement mode) {
        return apply(input, mode, true);
    }

    public static Input apply(Input input, ChatCommands.Movement mode, boolean onGround) {
        return apply(input, mode, onGround, false, 0);
    }

    public static Input apply(Input input, ChatCommands.Movement mode, boolean onGround, boolean flying, long nowMillis) {
        return switch (mode) {
            case NORMAL, MIRRORED -> input;
            case FROZEN -> Input.EMPTY;
            case SITTING -> new Input(input.forward(), input.backward(), input.left(), input.right(), false, false, false);
            case CROUCHING -> new Input(input.forward(), input.backward(), input.left(), input.right(), false, true, false);
            case BOUNCING -> new Input(input.forward(), input.backward(), input.left(), input.right(),
                    bounceJump(flying, nowMillis), bounceSneak(onGround, flying, nowMillis), false);
            case RUNNING -> new Input(true, false, false, false, input.jump(), false, true);
        };
    }

    public static boolean bounceJump(boolean flying, long nowMillis) {
        return !flying || (Math.floorDiv(nowMillis, 500L) & 1L) == 0;
    }

    public static boolean bounceSneak(boolean onGround, boolean flying, long nowMillis) {
        return flying ? !bounceJump(true, nowMillis) : !onGround;
    }

    public static boolean blockKey(String key, ChatCommands.Movement mode) {
        return mode == ChatCommands.Movement.FROZEN && !key.equals("key.chat") && !key.equals("key.command")
                && !key.equals("key.screenshot") && !key.equals("key.fullscreen");
    }

    public static Boolean keyOverride(String key, ChatCommands.Movement mode) {
        if (blockKey(key, mode)) return false;
        if (mode == ChatCommands.Movement.RUNNING) {
            return switch (key) {
                case "key.forward", "key.sprint" -> true;
                case "key.back", "key.left", "key.right", "key.sneak" -> false;
                default -> null;
            };
        }
        if (mode == ChatCommands.Movement.BOUNCING) {
            if (key.equals("key.jump")) return true;
            if (key.equals("key.sprint")) return false;
        }
        if (key.equals("key.sneak")) {
            if (mode == ChatCommands.Movement.SITTING) return false;
            if (mode == ChatCommands.Movement.CROUCHING) return true;
        }
        if ((mode == ChatCommands.Movement.CROUCHING || mode == ChatCommands.Movement.SITTING)
                && (key.equals("key.sprint") || key.equals("key.jump"))) return false;
        return null;
    }
}
