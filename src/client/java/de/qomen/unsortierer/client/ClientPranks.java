package de.qomen.unsortierer.client;

import com.mojang.blaze3d.Blaze3D;
import de.qomen.unsortierer.ChatCommands;
import de.qomen.unsortierer.MovementRules;
import de.qomen.unsortierer.ControlMirror;
import java.net.URI;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class ClientPranks {
    private static final ChatCommands COMMANDS = new ChatCommands();
    private static PrankConfig config;
    private static ChatCommands.Movement previous = ChatCommands.Movement.NORMAL;
    private static long browserOpened;
    private static boolean openedBrowser;
    private ClientPranks() { }

    public static long now() { return System.nanoTime() / 1_000_000L; }
    public static ChatCommands.Movement movement() { return COMMANDS.movement(now()); }
    public static boolean frozen() { return movement() == ChatCommands.Movement.FROZEN; }
    public static ControlMirror.Mapping mirrorMapping() { return COMMANDS.mirrorMapping(now()); }

    public static void register() {
        config = PrankConfig.load();
        ClientOverlays.register();
        TripHeads.register();
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, chatType, timestamp) -> {
            Minecraft client = Minecraft.getInstance();
            if (client.player == null || client.getConnection() == null || signed == null || sender == null
                    || !sender.id().equals(signed.sender())) return;
            var decision = COMMANDS.receive(sender.name(), signed.signedContent(), now());
            if (decision.action() == ChatCommands.Action.NONE) return;
            execute(client, decision.action());
            String reply = decision.action() == ChatCommands.Action.CORDS
                    ? ChatCommands.coordinatesReply(client.player.getBlockX(), client.player.getBlockY(), client.player.getBlockZ(),
                            client.player.level().dimension().identifier().toString())
                    : decision.reply();
            client.getConnection().sendChat(reply);
        });
        ClientSendMessageEvents.MODIFY_CHAT.register(message -> {
            Minecraft client = Minecraft.getInstance();
            return COMMANDS.outgoing(message, client == null || client.player == null ? "" : client.player.getGameProfile().name());
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            tick(client);
            ClientChaos.tick(client);
            ClientRestart.tick(client);
            ClientMeme.tick(client);
        });
    }

    private static void execute(Minecraft client, ChatCommands.Action action) {
        switch (action) {
            case SIT -> client.getConnection().sendCommand("sit");
            case GIVE -> {
                // Do not change a container while its own click transaction is running.
                if (!ClientChaos.busy() && client.gameMode != null && client.player.isAlive()
                        && !client.player.isSpectator() && !client.player.getMainHandItem().isEmpty()
                        && client.player.containerMenu == client.player.inventoryMenu) {
                    client.gameMode.dropItem(client.player, false);
                }
            }
            case RICKROLL -> ClientMeme.start(client);
            case HALT_STOP -> openVideo(client, "https://www.youtube.com/watch?v=IraprXR1XqA&autoplay=1");
            case MATRIX -> ClientOverlays.matrix(false);
            case UPDATE -> { ClientOverlays.matrix(true); ClientUpdates.request(client, config.updatesErlaubt, config.automatischerNeustart); }
            case MEISTER -> ClientOverlays.master();
            case HANGOVER -> ClientOverlays.pumpkin();
            case TRIP -> ClientOverlays.trip();
            case TWIST -> ClientHotbar.twist(client);
            case TWISTINV -> ClientChaos.startInventoryTwist(client);
            case FREE -> ClientOverlays.stop();
            case FREEZE -> {
                ClientChaos.cancel();
                if (client.gameMode != null) client.gameMode.releaseUsingItem(client.player);
            }
            default -> { }
        }
    }

    private static void openVideo(Minecraft client, String url) {
        long now = now();
        if (!config.youtubeOeffnen || (openedBrowser && now - browserOpened < 30_000)) return;
        openedBrowser = true;
        browserOpened = now;
        Blaze3D.openUri(URI.create(url));
    }

    private static void tick(Minecraft client) {
        if (client.player == null) return;
        if (!client.player.isAlive()) {
            COMMANDS.releaseMovement();
            ClientChaos.cancel();
        }
        var state = movement();
        if (state == ChatCommands.Movement.FROZEN || state == ChatCommands.Movement.CROUCHING) {
            client.player.setSprinting(false);
        }
        if (state != ChatCommands.Movement.NORMAL && client.player.tickCount % 20 == 0) {
            long seconds = (COMMANDS.remainingMillis(now()) + 999) / 1000;
            String label = switch (state) {
                case SITTING -> "Sitz-Modus";
                case CROUCHING -> "Duck-Modus";
                case MIRRORED -> "Mirror";
                case BOUNCING -> "Spring-Modus";
                case RUNNING -> "Vorwärts-Modus";
                default -> "Freeze";
            };
            client.player.sendOverlayMessage(Component.literal(label + ": " + seconds + " s"));
        } else if (state == ChatCommands.Movement.NORMAL && previous != state) {
            client.player.sendOverlayMessage(Component.literal("Du kannst dich wieder normal bewegen."));
        }
        previous = state;
    }

    public static void reset() {
        COMMANDS.reset();
        previous = ChatCommands.Movement.NORMAL;
        openedBrowser = false;
        ClientChaos.cancel();
        ClientOverlays.stop();
    }

    public static boolean blockKey(String key) {
        return MovementRules.blockKey(key, movement());
    }

    public static Boolean keyOverride(String key) {
        if (movement() == ChatCommands.Movement.BOUNCING && (key.equals("key.sneak") || key.equals("key.jump"))) {
            Minecraft client = Minecraft.getInstance();
            boolean onGround = client == null || client.player == null || client.player.onGround();
            boolean flying = client != null && client.player != null && client.player.getAbilities().flying;
            long now = now();
            return key.equals("key.jump") ? MovementRules.bounceJump(flying, now)
                    : MovementRules.bounceSneak(onGround, flying, now);
        }
        return MovementRules.keyOverride(key, movement());
    }
}
