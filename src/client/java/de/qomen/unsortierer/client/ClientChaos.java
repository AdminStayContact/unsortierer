package de.qomen.unsortierer.client;

import de.qomen.unsortierer.InventoryClickPlanner;
import de.qomen.unsortierer.MinecraftClickPlan;
import de.qomen.unsortierer.UnsortiererMod;
import de.qomen.unsortierer.ChaosPayload;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Uses ordinary inventory packets, so no Unsortierer installation is needed on the server. */
public final class ClientChaos {
    private static Run run;
    private ClientChaos() { }
    private static final class Run {
        final AbstractContainerScreen<?> screen;
        final AbstractContainerMenu menu;
        final List<Slot> slots;
        final InventoryClickPlanner.Plan<ItemStack> plan;
        List<ItemStack> expected;
        int next;
        int wait;
        Run(AbstractContainerScreen<?> screen, AbstractContainerMenu menu, List<Slot> slots, InventoryClickPlanner.Plan<ItemStack> plan) {
            this.screen = screen;
            this.menu = menu;
            this.slots = slots;
            this.plan = plan;
            this.expected = plan.initial();
        }
    }

    public static boolean busy() { return run != null; }
    public static void cancel() { run = null; }

    public static void start(Minecraft client, AbstractContainerScreen<?> screen, int target) {
        if (run != null || client.player == null || client.gameMode == null || client.player.isSpectator()
                || !client.player.isAlive() || ClientPranks.frozen() || client.player.containerMenu != screen.getMenu()
                || !screen.getMenu().getCarried().isEmpty()) return;
        List<Slot> slots = UnsortiererMod.selectSlots(screen.getMenu(), client.player.getInventory(), target);
        prepare(client, screen, screen.getMenu(), slots, false);
    }

    /** A chat-triggered permutation also works with no inventory screen open. */
    public static void startInventoryTwist(Minecraft client) {
        if (run != null || client.player == null || client.gameMode == null || client.player.isSpectator()
                || !client.player.isAlive() || client.player.isCreative() || ClientPranks.frozen()) return;
        var menu = client.player.containerMenu;
        if (!UnsortiererMod.supports(menu) || !menu.getCarried().isEmpty()) return;
        List<Slot> slots = UnsortiererMod.selectSlots(menu, client.player.getInventory(), ChaosPayload.INVENTORY);
        if (slots.size() != 36) return;
        prepare(client, null, menu, slots, true);
    }

    private static void prepare(Minecraft client, AbstractContainerScreen<?> screen, AbstractContainerMenu menu,
                                List<Slot> slots, boolean twist) {
        if (slots.isEmpty() || slots.stream().anyMatch(s -> !s.isActive() || !s.mayPickup(client.player))) return;
        List<ItemStack> contents = slots.stream().map(s -> s.getItem().copy()).toList();
        int buffer = -1;
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i).container == client.player.getInventory() && slots.get(i).getContainerSlot() == 0) buffer = i;
        }
        var plan = twist ? MinecraftClickPlan.twist(contents, new Random(), buffer)
                : MinecraftClickPlan.create(contents, new Random(), buffer);
        for (var batch : plan.batches()) {
            for (int i = 0; i < slots.size(); i++) {
                ItemStack stack = batch.after().get(i);
                if (!stack.isEmpty() && (!slots.get(i).mayPlace(stack)
                        || stack.getCount() > slots.get(i).getMaxStackSize(stack))) {
                    message(client, "unsortierer.message.restricted");
                    return;
                }
            }
        }
        if (plan.batches().isEmpty()) {
            message(client, "unsortierer.message.nothing");
            return;
        }
        run = new Run(screen, menu, slots, plan);
        message(client, "unsortierer.message.working");
    }

    public static void tick(Minecraft client) {
        Run current = run;
        if (current == null) return;
        if (client.player == null || client.gameMode == null || !client.player.isAlive()
                || (current.screen != null && client.gui.screen() != current.screen) || client.player.containerMenu != current.menu
                || ClientPranks.frozen()) {
            cancel();
            return;
        }
        if (current.wait-- > 0) return;
        if (!matches(current)) {
            cancel();
            message(client, "unsortierer.message.interrupted");
            return;
        }
        if (current.next >= current.plan.batches().size()) {
            cancel();
            message(client, "unsortierer.message.done");
            return;
        }
        var batch = current.plan.batches().get(current.next++);
        // A complete cursor-empty transaction runs within one client tick.
        for (var click : batch.clicks()) {
            client.gameMode.handleContainerInput(current.menu.containerId,
                    current.slots.get(click.slot()).index, click.button(),
                    click.operation() == InventoryClickPlanner.Operation.SWAP ? ContainerInput.SWAP : ContainerInput.PICKUP,
                    client.player);
        }
        current.expected = batch.after();
        if (!matches(current)) {
            cancel();
            message(client, "unsortierer.message.interrupted");
            return;
        }
        var info = client.getConnection() == null ? null : client.getConnection().getPlayerInfo(client.player.getUUID());
        int ping = info == null ? 100 : info.getLatency();
        current.wait = Math.clamp((ping + 49) / 50 + 3, 3, 20);
    }

    private static boolean matches(Run current) {
        if (!current.menu.getCarried().isEmpty()) return false;
        for (int i = 0; i < current.slots.size(); i++) {
            if (!ItemStack.matches(current.expected.get(i), current.slots.get(i).getItem())) return false;
        }
        return true;
    }

    private static void message(Minecraft client, String key) {
        if (client.player != null) client.player.sendOverlayMessage(Component.translatable(key));
    }
}
