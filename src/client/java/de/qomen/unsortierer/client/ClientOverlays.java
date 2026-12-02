package de.qomen.unsortierer.client;

import de.qomen.unsortierer.MatrixRenderer;
import de.qomen.unsortierer.VisualEffects;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ClientOverlays {
    private static final VisualEffects EFFECTS = new VisualEffects();
    private static Identifier pumpkinTexture = Identifier.withDefaultNamespace("textures/misc/pumpkinblur.png");
    private ClientOverlays() { }
    public static void register() {
        // Independent of the F1 HUD toggle; chat and normal menus render above it.
        HudElementRegistry.addFirst(Identifier.fromNamespaceAndPath("unsortierer", "matrix"), (graphics, delta) -> render(graphics));
    }
    public static void matrix(boolean updating) { EFFECTS.startMatrix(ClientPranks.now(), ThreadLocalRandom.current().nextLong(), updating); }
    public static void master() { EFFECTS.startMaster(ClientPranks.now()); }
    public static void trip() { EFFECTS.startTrip(ClientPranks.now()); }
    public static boolean tripActive() { return EFFECTS.trip(ClientPranks.now()); }
    public static void pumpkin() {
        var equippable = new ItemStack(Items.CARVED_PUMPKIN).get(DataComponents.EQUIPPABLE);
        if (equippable != null) equippable.cameraOverlay().ifPresent(id ->
                pumpkinTexture = id.withPath(path -> "textures/" + path + ".png"));
        EFFECTS.startPumpkin(ClientPranks.now());
    }
    public static void stop() { EFFECTS.stop(); ClientMeme.stop(); }
    private static void render(GuiGraphicsExtractor graphics) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null || client.level == null) return;
        long now = ClientPranks.now();
        int width = graphics.guiWidth(), height = graphics.guiHeight();
        if (EFFECTS.pumpkin(now)) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, pumpkinTexture, 0, 0, 0, 0, width, height, width, height, 0xFFFFFFFF);
        }
        MatrixRenderer.Canvas canvas = new MatrixRenderer.Canvas() {
            public void fill(int x1, int y1, int x2, int y2, int color) { graphics.fill(x1, y1, x2, y2, color); }
            public void text(String text, int x, int y, int color) { graphics.text(client.font, text, x, y, color, false); }
            public int width(String text) { return client.font.width(text); }
            public int lineHeight() { return client.font.lineHeight; }
        };
        if (EFFECTS.matrix(now)) MatrixRenderer.render(canvas, width, height, EFFECTS.elapsed(now), EFFECTS.seed(), EFFECTS.updating());
        if (EFFECTS.master(now)) MatrixRenderer.master(canvas, width, height);
        ClientMeme.render(graphics);
    }
}
