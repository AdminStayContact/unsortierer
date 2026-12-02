package de.qomen.unsortierer.client;

import com.mojang.blaze3d.platform.NativeImage;
import de.qomen.unsortierer.GifFrames;
import de.qomen.unsortierer.MemeMelody;
import java.util.concurrent.CompletableFuture;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import org.slf4j.LoggerFactory;

final class ClientMeme {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("unsortierer", "rr_meme");
    private static CompletableFuture<GifFrames> loaded;
    private static GifFrames frames;
    private static DynamicTexture texture;
    private static NativeImage pixels;
    private static long started, lastBeat;
    private static int shown = -1;
    private static boolean active;
    private static final ArrayDeque<SimpleSoundInstance> sounds = new ArrayDeque<>();
    private static long generation;
    private ClientMeme() { }
    static void start(Minecraft client) {
        long request = ++generation;
        Object connection = client.getConnection();
        client.player.sendSystemMessage(Component.literal("[Unsortierer] RR-Meme wird geladen ..."));
        if (loaded == null) loaded = CompletableFuture.supplyAsync(() -> {
            try (var input = ClientMeme.class.getResourceAsStream("/assets/unsortierer/rr_meme.gif")) {
                if (input == null) throw new IllegalStateException("Meme fehlt");
                return GifFrames.decode(input);
            } catch (Exception failure) { throw new IllegalStateException("Meme konnte nicht geladen werden", failure); }
        });
        loaded.whenComplete((gif, error) -> client.execute(() -> {
            if (request != generation || client.player == null || client.getConnection() != connection) return;
            if (error != null) {
                loaded = null;
                Throwable cause = error;
                while (cause.getCause() != null && cause.getCause() != cause) cause = cause.getCause();
                LoggerFactory.getLogger("unsortierer").warn("RR-Meme konnte nicht geladen werden", error);
                client.player.sendSystemMessage(Component.literal("[Unsortierer] RR-Meme konnte nicht geladen werden: "
                        + cause.getClass().getSimpleName() + ": " + cause.getMessage()));
                return;
            }
            frames = gif; started = ClientPranks.now(); lastBeat = -1; active = true;
            client.player.sendSystemMessage(Component.literal("[Unsortierer] RR-Meme gestartet: 60 Sekunden."));
        }));
    }
    static void stop() {
        generation++;
        active = false;
        shown = -1;
        if (!sounds.isEmpty()) {
            var manager = Minecraft.getInstance().getSoundManager();
            while (!sounds.isEmpty()) manager.stop(sounds.removeFirst());
        }
        if (texture != null) {
            Minecraft.getInstance().getTextureManager().release(TEXTURE);
            texture = null; pixels = null;
        }
    }
    static void tick(Minecraft client) {
        if (!active) return;
        long elapsed = ClientPranks.now() - started;
        if (elapsed >= 60_000 || client.player == null) { stop(); return; }
        long beat = elapsed / 180;
        if (beat == lastBeat) return;
        lastBeat = beat;
        for (var note : MemeMelody.beat(beat)) {
            var event = switch (note.instrument()) {
                case 1 -> SoundEvents.NOTE_BLOCK_BASS.value();
                case 2 -> SoundEvents.NOTE_BLOCK_SNARE.value();
                default -> SoundEvents.NOTE_BLOCK_HARP.value();
            };
            var sound = SimpleSoundInstance.forUI(event, MemeMelody.pitch(note.pitch()), note.volume());
            client.getSoundManager().play(sound);
            sounds.addLast(sound);
            while (sounds.size() > 64) sounds.removeFirst();
        }
    }
    static void render(GuiGraphicsExtractor graphics) {
        if (!active || frames == null) return;
        if (ClientPranks.now() - started >= 60_000) { stop(); return; }
        if (texture == null) {
            pixels = new NativeImage(frames.width(), frames.height(), false);
            texture = new DynamicTexture(() -> "Unsortierer RR meme", pixels);
            Minecraft.getInstance().getTextureManager().register(TEXTURE, texture);
        }
        int next = frames.frameAt(ClientPranks.now() - started);
        if (next != shown) {
            int[] argb = frames.frames().get(next).argb();
            for (int y = 0; y < frames.height(); y++) for (int x = 0; x < frames.width(); x++) pixels.setPixel(x, y, argb[y * frames.width() + x]);
            texture.upload();
            shown = next;
        }
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, 0, 0, 0, 0, graphics.guiWidth(), graphics.guiHeight(),
                frames.width(), frames.height(), frames.width(), frames.height());
    }
}
