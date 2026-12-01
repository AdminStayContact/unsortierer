package de.qomen.unsortierer;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MinecraftIntegrationTest {
    @BeforeAll
    static void bootstrap() {
        MinecraftTestSupport.bootstrap();
    }

    @Test
    void realItemComponentsAndDamageSurviveRepeatedSplits() {
        ItemStack namedDiamonds = new ItemStack(Items.DIAMOND, 64);
        namedDiamonds.set(DataComponents.CUSTOM_NAME, Component.literal("Meine besonderen Diamanten"));
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.set(DataComponents.DAMAGE, 172);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("Altes Schwert"));
        List<ItemStack> current = new ArrayList<>(java.util.Collections.nCopies(54, ItemStack.EMPTY));
        current.set(0, namedDiamonds);
        current.set(1, sword);
        current.set(2, new ItemStack(Items.DIAMOND, 31));
        List<ItemStack> variants = List.of(namedDiamonds.copy(), sword.copy(), new ItemStack(Items.DIAMOND, 31));
        for (int seed = 0; seed < 200; seed++) {
            current = ChaosShuffler.scatter(current, ItemStack.EMPTY, ItemStack::getCount,
                    ItemStack::copyWithCount, new Random(seed));
            for (ItemStack variant : variants) {
                int actual = current.stream().filter(s -> ItemStack.isSameItemSameComponents(s, variant))
                        .mapToInt(ItemStack::getCount).sum();
                assertEquals(variant.getCount(), actual);
            }
            for (ItemStack stack : current) {
                assertTrue(stack.isEmpty() || stack.getCount() <= stack.getMaxStackSize());
            }
        }
        assertEquals(64, namedDiamonds.getCount(), "original stack must stay intact");
        assertEquals(172, sword.get(DataComponents.DAMAGE));
    }

    @Test
    void inventorySelectionExcludesCraftingArmorAndOffhand() {
        Inventory inventory = new Inventory(null, new EntityEquipment());
        InventoryMenu menu = new InventoryMenu(inventory, true, null);
        assertMainInventory(UnsortiererMod.selectSlots(menu, inventory, ChaosPayload.INVENTORY), inventory);
        assertTrue(UnsortiererMod.selectSlots(menu, inventory, ChaosPayload.STORAGE).isEmpty());
    }

    @Test
    void storageSelectionKeepsChestAndPlayerInventorySeparate() {
        Inventory inventory = new Inventory(null, new EntityEquipment());
        for (int rows : new int[]{3, 6}) {
            SimpleContainer chest = new SimpleContainer(rows * 9);
            ChestMenu menu = rows == 3 ? ChestMenu.threeRows(12, inventory, chest)
                    : ChestMenu.sixRows(12, inventory, chest);
            List<Slot> storage = UnsortiererMod.selectSlots(menu, inventory, ChaosPayload.STORAGE);
            assertEquals(rows * 9, storage.size());
            assertTrue(storage.stream().allMatch(slot -> slot.container == chest));
            assertMainInventory(UnsortiererMod.selectSlots(menu, inventory, ChaosPayload.INVENTORY), inventory);
        }
        SimpleContainer box = new SimpleContainer(27);
        ShulkerBoxMenu shulker = new ShulkerBoxMenu(13, inventory, box);
        assertEquals(27, UnsortiererMod.selectSlots(shulker, inventory, ChaosPayload.STORAGE).size());
        assertMainInventory(UnsortiererMod.selectSlots(shulker, inventory, ChaosPayload.INVENTORY), inventory);
    }

    private static void assertMainInventory(List<Slot> slots, Inventory inventory) {
        assertEquals(36, slots.size());
        assertEquals(java.util.stream.IntStream.range(0, 36).boxed().collect(Collectors.toSet()),
                slots.stream().map(Slot::getContainerSlot).collect(Collectors.toSet()));
        assertTrue(slots.stream().allMatch(slot -> slot.container == inventory));
    }
}
