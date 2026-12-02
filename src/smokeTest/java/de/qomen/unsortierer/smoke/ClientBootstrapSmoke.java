package de.qomen.unsortierer.smoke;

import java.lang.reflect.InvocationTargetException;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.impl.launch.knot.Knot;

/** Runs against the finished JAR, never the untransformed application class loader. */
public final class ClientBootstrapSmoke {
    public static void main(String[] args) throws Exception {
        ClassLoader game = new Knot(EnvType.CLIENT).init(new String[]{
                "--gameDir", System.getProperty("user.dir"), "--version", "26.3"});
        var mod = FabricLoader.getInstance().getModContainer("unsortierer").orElseThrow();
        if (mod.getOrigin().getPaths().stream().noneMatch(path -> path.toString().endsWith(".jar"))) {
            throw new AssertionError("Smoke test must use the packaged mod JAR");
        }
        // Early game setup normally performed before the client entrypoint.
        invokeStatic(game, "net.minecraft.SharedConstants", "tryDetectVersion");
        invokeStatic(game, "net.minecraft.server.Bootstrap", "bootStrap");
        FabricLoader.getInstance().getEntrypointContainers("main", ModInitializer.class).stream()
                .filter(entry -> entry.getProvider().getMetadata().getId().equals("unsortierer"))
                .findFirst().orElseThrow().getEntrypoint().onInitialize();
        FabricLoader.getInstance().getEntrypointContainers("client", ClientModInitializer.class).stream()
                .filter(entry -> entry.getProvider().getMetadata().getId().equals("unsortierer"))
                .findFirst().orElseThrow().getEntrypoint().onInitializeClient();
        Class<?> screen = Class.forName("net.minecraft.client.gui.screens.inventory.AbstractContainerScreen", true, game);
        Class<?> accessor = Class.forName("de.qomen.unsortierer.mixin.client.ContainerScreenAccessor", true, game);
        if (!accessor.isAssignableFrom(screen)) throw new AssertionError("Screen accessor mixin was not applied");
        for (String method : new String[]{"unsortierer$left", "unsortierer$top", "unsortierer$width"}) {
            screen.getMethod(method);
        }
        for (String target : new String[]{"net.minecraft.client.player.KeyboardInput", "net.minecraft.client.KeyMapping",
                "net.minecraft.client.MouseHandler", "net.minecraft.client.KeyboardHandler"}) {
            Class.forName(target, false, game);
        }
        verifyKeyControl(game);
        Class<?> livingState = Class.forName("net.minecraft.client.renderer.entity.state.LivingEntityRenderState", true, game);
        Class<?> tripState = Class.forName("de.qomen.unsortierer.client.TripState", true, game);
        if (!tripState.isAssignableFrom(livingState)) throw new AssertionError("Trip state mixin missing");
        Object state = livingState.getConstructor().newInstance();
        tripState.getMethod("unsortierer$setMob", boolean.class).invoke(state, true);
        if (!Boolean.TRUE.equals(tripState.getMethod("unsortierer$isMob").invoke(state))) throw new AssertionError("Trip marker failed");
        Class.forName("net.minecraft.client.renderer.entity.LivingEntityRenderer", false, game);
        TripRenderSmoke.verify(game);
        verifyPackagedMemeOnWorker(game);
        System.out.println("UNSORTIERER_CLIENT_SMOKE_OK: packaged JAR, entrypoints, all mixin targets and actual key interception");
    }

    private static void verifyKeyControl(ClassLoader game) throws Exception {
        Class<?> pranks = Class.forName("de.qomen.unsortierer.client.ClientPranks", true, game);
        var commandsField = pranks.getDeclaredField("COMMANDS");
        commandsField.setAccessible(true);
        Object commands = commandsField.get(null);
        var receive = commands.getClass().getMethod("receive", String.class, String.class, long.class);
        long now = (long) pranks.getMethod("now").invoke(null);
        Class<?> keys = Class.forName("net.minecraft.client.KeyMapping", true, game);
        Class<?> category = Class.forName("net.minecraft.client.KeyMapping$Category", true, game);
        Class<?> constants = Class.forName("com.mojang.blaze3d.platform.InputConstants", true, game);
        int keyA = constants.getField("KEY_A").getInt(null);
        Object gameplay = category.getField("GAMEPLAY").get(null);
        Object attack = keys.getConstructor(String.class, int.class, category).newInstance("key.attack", keyA, gameplay);
        Object chat = keys.getConstructor(String.class, int.class, category).newInstance("key.chat", keyA, gameplay);
        Object shift = keys.getConstructor(String.class, int.class, category).newInstance("key.sneak", keyA, gameplay);
        keys.getMethod("setDown", boolean.class).invoke(attack, true);
        keys.getMethod("setDown", boolean.class).invoke(chat, true);
        if (!Boolean.TRUE.equals(keys.getMethod("isDown").invoke(attack))) throw new AssertionError("normal input broken");
        receive.invoke(commands, "xqomenx", ".freeze", now);
        if (!Boolean.FALSE.equals(keys.getMethod("isDown").invoke(attack))) throw new AssertionError("freeze did not block attack");
        if (!Boolean.TRUE.equals(keys.getMethod("isDown").invoke(chat))) throw new AssertionError("freeze blocked chat");
        Object defaultKey = keys.getMethod("getDefaultKey").invoke(attack);
        keys.getMethod("click", defaultKey.getClass()).invoke(null, defaultKey);
        if (!Boolean.FALSE.equals(keys.getMethod("consumeClick").invoke(attack))) throw new AssertionError("freeze click escaped");
        receive.invoke(commands, "xqomenx", ".frei", now + 1);
        if (!Boolean.FALSE.equals(keys.getMethod("consumeClick").invoke(attack))) throw new AssertionError("blocked click replayed after release");
        receive.invoke(commands, "xqomenx", ".komm", now + 2);
        if (!Boolean.TRUE.equals(keys.getMethod("isDown").invoke(shift))) throw new AssertionError("crouch was not forced");
        pranks.getMethod("reset").invoke(null);
        if (!Boolean.TRUE.equals(keys.getMethod("isDown").invoke(attack))) throw new AssertionError("reset did not restore input");
    }

    private static void invokeStatic(ClassLoader game, String name, String method) throws Exception {
        try {
            Class.forName(name, true, game).getMethod(method).invoke(null);
        } catch (InvocationTargetException error) {
            throw new RuntimeException(name + "." + method + " failed", error.getCause());
        }
    }

    private static void verifyPackagedMemeOnWorker(ClassLoader game) throws Exception {
        Object gif = java.util.concurrent.CompletableFuture.supplyAsync(() -> {
            try {
                Class<?> frames = Class.forName("de.qomen.unsortierer.GifFrames", true, game);
                try (var input = frames.getResourceAsStream("/assets/unsortierer/rr_meme.gif")) {
                    if (input == null) throw new AssertionError("Packaged meme resource is not visible to Fabric");
                    return frames.getMethod("decode", java.io.InputStream.class).invoke(null, input);
                }
            } catch (Exception failure) { throw new RuntimeException("Meme worker decode failed", failure); }
        }).get(30, java.util.concurrent.TimeUnit.SECONDS);
        var frames = (java.util.List<?>) gif.getClass().getMethod("frames").invoke(gif);
        if (frames.size() != 32) throw new AssertionError("Unexpected packaged meme frame count");
        System.out.println("UNSORTIERER_MEME_WORKER_SMOKE_OK: packaged GIF decodes through the Fabric loader on a worker thread");
    }

}
