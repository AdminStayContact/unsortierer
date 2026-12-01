package de.qomen.unsortierer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class UnsortiererMod implements ModInitializer {
    private final Map<ServerPlayer, Long> lastUse = new WeakHashMap<>();
    private final Random random = new Random();

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.serverboundPlay().register(ChaosPayload.TYPE, ChaosPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ChaosPayload.TYPE,
                (payload, context) -> apply(context.player(), payload));
    }

    private void apply(ServerPlayer player, ChaosPayload payload) {
        AbstractContainerMenu menu = player.containerMenu;
        if (player.isSpectator() || !player.isAlive() || menu.containerId != payload.containerId()
                || !menu.stillValid(player) || !supports(menu)
                || (payload.target() != ChaosPayload.STORAGE && payload.target() != ChaosPayload.INVENTORY)) {
            return;
        }
        if (!menu.getCarried().isEmpty()) {
            player.sendOverlayMessage(Component.translatable("unsortierer.message.cursor"));
            return;
        }
        if (menu.getStateId() != payload.stateId()) {
            menu.broadcastFullState();
            player.sendOverlayMessage(Component.translatable("unsortierer.message.changed"));
            return;
        }

        long now = player.level().getGameTime();
        Long previous = lastUse.get(player);
        if (previous != null && now >= previous && now - previous < 4) return;

        List<Slot> slots = selectSlots(menu, player.getInventory(), payload.target());
        if (slots.isEmpty()) return;

        List<ItemStack> before = new ArrayList<>(slots.size());
        for (Slot slot : slots) {
            if (!slot.isActive() || !slot.mayPickup(player)) return;
            before.add(slot.getItem().copy());
        }
        List<ItemStack> after = ChaosShuffler.scatter(before, ItemStack.EMPTY,
                ItemStack::getCount, ItemStack::copyWithCount, random);

        // Validate the full plan before changing anything, including restricted modded slots.
        for (int i = 0; i < slots.size(); i++) {
            ItemStack stack = after.get(i);
            Slot slot = slots.get(i);
            if (!stack.isEmpty() && (!slot.mayPlace(stack)
                    || stack.getCount() > slot.getMaxStackSize(stack))) return;
        }
        lastUse.put(player, now);
        for (int i = 0; i < slots.size(); i++) slots.get(i).set(after.get(i));
        menu.broadcastChanges();
    }

    public static boolean supports(AbstractContainerMenu menu) {
        // Other machines, crafting results, merchant trades and creative menus are excluded.
        return menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu || menu instanceof InventoryMenu;
    }

    public static List<Slot> selectSlots(AbstractContainerMenu menu, Inventory inventory, int target) {
        List<Slot> selected = new ArrayList<>();
        if (target == ChaosPayload.INVENTORY) {
            for (Slot slot : menu.slots) {
                int index = slot.getContainerSlot();
                if (slot.container == inventory && index >= 0 && index < Inventory.INVENTORY_SIZE) {
                    selected.add(slot);
                }
            }
        } else {
            int size = menu instanceof ChestMenu chest ? chest.getRowCount() * 9
                    : menu instanceof ShulkerBoxMenu ? 27 : 0;
            for (int i = 0; i < size; i++) selected.add(menu.getSlot(i));
        }
        return selected;
    }
}
