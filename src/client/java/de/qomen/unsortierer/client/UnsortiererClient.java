package de.qomen.unsortierer.client;

import de.qomen.unsortierer.ChaosPayload;
import de.qomen.unsortierer.mixin.client.ContainerScreenAccessor;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.network.chat.Component;

public final class UnsortiererClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPranks.register();
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            boolean storage = screen instanceof ContainerScreen || screen instanceof ShulkerBoxScreen;
            if (!(screen instanceof AbstractContainerScreen<?> container)
                    || (!storage && !(screen instanceof InventoryScreen))) return;
            Controls controls = new Controls(client, container, storage);
            controls.update();
            ScreenEvents.afterTick(screen).register(ignored -> controls.update());
        });
    }

    private static final class Controls {
        private final Minecraft client;
        private final AbstractContainerScreen<?> screen;
        private final Button storage;
        private final Button inventory;
        private final Map<String, Tooltip> tooltips = new HashMap<>();

        Controls(Minecraft client, AbstractContainerScreen<?> screen, boolean hasStorage) {
            this.client = client;
            this.screen = screen;
            storage = hasStorage ? create(ChaosPayload.STORAGE) : null;
            inventory = create(ChaosPayload.INVENTORY);
            if (storage != null) Screens.getWidgets(screen).add(storage);
            Screens.getWidgets(screen).add(inventory);
        }

        private Button create(int target) {
            return Button.builder(label(target, false), ignored -> {
                if (client.player == null || client.player.containerMenu != screen.getMenu()
                        || !screen.getMenu().getCarried().isEmpty()
                        || ClientChaos.busy() || ClientPranks.frozen()) return;
                ClientChaos.start(client, screen, target);
                update();
            }).bounds(0, 0, 86, 20).build();
        }

        void update() {
            ContainerScreenAccessor bounds = (ContainerScreenAccessor) screen;
            int x = bounds.unsortierer$left();
            int top = bounds.unsortierer$top();
            int width = bounds.unsortierer$width();
            // At large GUI scales a double chest leaves no room above the panel.
            boolean compact = top < 23;
            int y = compact ? Math.max(1, top + 3) : top - 23;
            boolean available = client.player != null && client.player.isAlive()
                    && !client.player.isSpectator();
            boolean carried = !screen.getMenu().getCarried().isEmpty();
            boolean active = available && !carried && !ClientChaos.busy() && !ClientPranks.frozen();
            if (storage != null) position(storage, ChaosPayload.STORAGE,
                    compact ? x + width - 46 : x, y, compact, active, available, carried);
            position(inventory, ChaosPayload.INVENTORY,
                    compact ? x + width - 23 : x + width - 86, y, compact, active, available, carried);
        }

        private void position(Button button, int target, int x, int y, boolean compact,
                boolean active, boolean available, boolean carried) {
            button.setX(x);
            button.setY(y);
            button.setWidth(compact ? 21 : 86);
            button.setMessage(label(target, compact));
            button.active = active;
            String key = ClientChaos.busy() ? "unsortierer.message.working"
                    : ClientPranks.frozen() ? "unsortierer.message.frozen"
                    : !available ? "unsortierer.tooltip.unavailable"
                    : carried ? "unsortierer.message.cursor"
                    : target == ChaosPayload.STORAGE ? "unsortierer.tooltip.storage" : "unsortierer.tooltip.inventory";
            button.setTooltip(tooltips.computeIfAbsent(key,
                    text -> Tooltip.create(Component.translatable(text))));
        }

        private static Component label(int target, boolean compact) {
            return Component.translatable(target == ChaosPayload.STORAGE
                    ? compact ? "unsortierer.button.storage.short" : "unsortierer.button.storage"
                    : compact ? "unsortierer.button.inventory.short" : "unsortierer.button.inventory");
        }
    }
}
