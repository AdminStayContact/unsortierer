package de.qomen.unsortierer;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.random.RandomGenerator;

/** The complete permission, text and timer policy, independent of the game window. */
public final class ChatCommands {
    public static final String OWNER = "xqomenx";
    public static final String ACK = "Jawohl, mein Meister …";
    public static final String DOT_REPLY = "Jawohl, mein Meister, Ich Preise dich mein Gott Mein Herr Mein könig...";
    public static final String DENIED = "nein mein meister hat es mir verboten";
    public static final String PREFIX = "yo diggih ";
    public static final long EFFECT_MILLIS = 60_000;
    public enum Action { NONE, SAY, DENIAL, SIT, CROUCH, GIVE, RICKROLL, HALT_STOP, FREEZE, FREE, MONTE,
        MATRIX, UPDATE, MIRROR, MEISTER, TWIST, TWISTINV, BOUNCE, HANGOVER, RUN, TRIP, CORDS }
    public enum Movement { NORMAL, SITTING, CROUCHING, FROZEN, MIRRORED, BOUNCING, RUNNING }
    public record Decision(Action action, String reply) {
        public static final Decision NONE = new Decision(Action.NONE, "");
    }

    private final Map<Action, Long> lastUse = new EnumMap<>(Action.class);
    private Movement movement = Movement.NORMAL;
    private long movementUntil;
    private long movementSince;
    private long mirrorSeed;
    private ControlMirror.Mapping previousMirror;
    private boolean monte;
    private final RandomGenerator random;

    public ChatCommands() { this(new Random()); }
    public ChatCommands(RandomGenerator random) { this.random = random; }

    public Decision receive(String sender, String message, long nowMillis) {
        if (sender == null || message == null || !message.startsWith(".")) return Decision.NONE;
        String command = commandText(message);
        boolean owner = OWNER.equalsIgnoreCase(sender);
        // WilderGeist is allowed only the exact .sitz command, never a generic dot reply.
        if (!owner && !("WilderGeist".equalsIgnoreCase(sender) && command.equals("sitz"))) {
            return Decision.NONE;
        }
        Action action = switch (command) {
            case "," -> Action.DENIAL;
            case "sitz" -> Action.SIT;
            case "komm" -> Action.CROUCH;
            case "gib" -> Action.GIVE;
            case "rr", "rrmeme", "rr meme", "rr-meme" -> Action.RICKROLL;
            case "halt stop" -> Action.HALT_STOP;
            case "freeze", "freze" -> Action.FREEZE;
            case "frei", "stopp", "stop" -> Action.FREE;
            case "monte" -> Action.MONTE;
            case "matrix" -> Action.MATRIX;
            case "update" -> Action.UPDATE;
            case "mirror" -> Action.MIRROR;
            case "meister" -> Action.MEISTER;
            case "twist" -> Action.TWIST;
            case "twistinv" -> Action.TWISTINV;
            case "orgasm" -> Action.BOUNCE;
            case "hangover" -> Action.HANGOVER;
            case "run" -> Action.RUN;
            case "trip" -> Action.TRIP;
            case "cords", "cordinaten", "koordinaten" -> Action.CORDS;
            default -> Action.SAY;
        };
        long cooldown = switch (action) {
            case RICKROLL -> 60_000;
            case HALT_STOP -> 30_000;
            case MATRIX, UPDATE, MEISTER -> 20_000;
            case TWIST, TWISTINV -> 2_000;
            case SAY, CORDS -> 5_000;
            case GIVE -> 1_500;
            case FREE -> 0;
            default -> 700;
        };
        Long previous = lastUse.get(action);
        if (previous != null && nowMillis - previous < cooldown) return Decision.NONE;
        lastUse.put(action, nowMillis);
        switch (action) {
            case SIT -> setMovement(Movement.SITTING, nowMillis);
            case CROUCH -> setMovement(Movement.CROUCHING, nowMillis);
            case FREEZE -> setMovement(Movement.FROZEN, nowMillis);
            case MIRROR -> {
                mirrorSeed = random.nextLong();
                if (ControlMirror.mapping(mirrorSeed, 0).equals(previousMirror)) mirrorSeed++;
                previousMirror = ControlMirror.mapping(mirrorSeed, 0);
                setMovement(Movement.MIRRORED, nowMillis);
            }
            case BOUNCE -> setMovement(Movement.BOUNCING, nowMillis, 120_000);
            case RUN -> setMovement(Movement.RUNNING, nowMillis);
            case FREE -> movement = Movement.NORMAL;
            case MONTE -> monte = !monte;
            default -> { }
        }
        return new Decision(action, action == Action.SAY ? DOT_REPLY : action == Action.DENIAL ? DENIED : ACK);
    }

    private void setMovement(Movement value, long nowMillis) {
        setMovement(value, nowMillis, EFFECT_MILLIS);
    }

    private void setMovement(Movement value, long nowMillis, long durationMillis) {
        movement = value;
        movementSince = nowMillis;
        movementUntil = nowMillis + durationMillis;
    }

    public ControlMirror.Mapping mirrorMapping(long nowMillis) {
        return movement(nowMillis) != Movement.MIRRORED ? null
                : ControlMirror.mapping(mirrorSeed, Math.max(0, nowMillis - movementSince) / 5_000);
    }

    public Movement movement(long nowMillis) {
        if (movement != Movement.NORMAL && nowMillis - movementUntil >= 0) movement = Movement.NORMAL;
        return movement;
    }

    public long remainingMillis(long nowMillis) {
        return movement(nowMillis) == Movement.NORMAL ? 0 : Math.max(0, movementUntil - nowMillis);
    }

    public boolean monte() { return monte; }

    public static String coordinatesReply(int x, int y, int z, String dimension) {
        String world = switch (dimension) {
            case "minecraft:overworld" -> "Oberwelt";
            case "minecraft:the_nether" -> "Nether";
            case "minecraft:the_end" -> "End";
            default -> dimension;
        };
        return ACK + " Meine Koordinaten: X: " + x + ", Y: " + y + ", Z: " + z + " (" + world + ")";
    }

    public String outgoing(String message, String localName) {
        if (!monte || message == null || message.isEmpty() || message.startsWith("/")
                || isControlMessage(message, localName)
                || message.startsWith(PREFIX)) return message;
        String combined = PREFIX + message;
        if (combined.length() <= 256) return combined;
        int end = 256;
        if (Character.isHighSurrogate(combined.charAt(end - 1))) end--;
        return combined.substring(0, end);
    }

    /** Local escape hatch and disconnect cleanup also stop the indefinite chat prefix. */
    public void reset() {
        movement = Movement.NORMAL;
        monte = false;
        lastUse.clear();
    }

    public void releaseMovement() { movement = Movement.NORMAL; }

    private static String commandText(String message) {
        return message.substring(1).strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private static boolean isControlMessage(String message, String name) {
        return message.startsWith(".") && (OWNER.equalsIgnoreCase(name)
                || ("WilderGeist".equalsIgnoreCase(name) && commandText(message).equals("sitz")));
    }
}
