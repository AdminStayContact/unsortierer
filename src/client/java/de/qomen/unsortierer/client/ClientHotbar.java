package de.qomen.unsortierer.client;

import de.qomen.unsortierer.HotbarTwist;
import de.qomen.unsortierer.UnsortiererMod;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;

final class ClientHotbar {
    static void twist(Minecraft client) {
        if (client.player == null || client.gameMode == null || client.player.isSpectator() || ClientChaos.busy()) return;
        var menu = client.player.containerMenu;
        if (!UnsortiererMod.supports(menu) || !menu.getCarried().isEmpty()) return;
        Slot[] hotbar = new Slot[9];
        for (Slot slot : menu.slots) {
            if (slot.container == client.player.getInventory() && slot.getContainerSlot() >= 0 && slot.getContainerSlot() < 9) {
                if (!slot.mayPickup(client.player) || !slot.isActive()) return;
                hotbar[slot.getContainerSlot()] = slot;
            }
        }
        for (Slot slot : hotbar) if (slot == null) return;
        for (var swap : HotbarTwist.plan(ThreadLocalRandom.current())) {
            client.gameMode.handleContainerInput(menu.containerId, hotbar[swap.first()].index, swap.second(), ContainerInput.SWAP, client.player);
        }
    }
}
