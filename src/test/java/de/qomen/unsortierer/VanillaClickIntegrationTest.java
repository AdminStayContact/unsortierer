package de.qomen.unsortierer;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Replays every generated click through Minecraft's real menu implementation. */
class VanillaClickIntegrationTest {
    @BeforeAll
    static void bootstrap() { MinecraftTestSupport.bootstrap(); }

    private record Fixture(Player player, Inventory inventory) { }
    private Fixture fixture() {
        Player player = mock(Player.class);
        Inventory inventory = new Inventory(player, new EntityEquipment());
        Level level = mock(Level.class);
        when(player.getInventory()).thenReturn(inventory);
        when(player.level()).thenReturn(level);
        when(level.enabledFeatures()).thenReturn(FeatureFlags.DEFAULT_FLAGS);
        when(level.getRandom()).thenReturn(RandomSource.create(123));
        return new Fixture(player, inventory);
    }

    @Test
    void actualVanillaClicksWorkForSmallAndDoubleChestsWithoutCustomServerPackets() {
        Fixture fixture = fixture();
        for (int rows : new int[]{3, 6}) {
            for (int seed = 0; seed < 75; seed++) {
                SimpleContainer storage = new SimpleContainer(rows * 9);
                ChestMenu menu = rows == 3 ? ChestMenu.threeRows(1, fixture.inventory(), storage)
                        : ChestMenu.sixRows(1, fixture.inventory(), storage);
                fill(storage, seed);
                List<ItemStack> inventoryBefore = fixture.inventory().getNonEquipmentItems().stream().map(ItemStack::copy).toList();
                replay(menu, UnsortiererMod.selectSlots(menu, fixture.inventory(), ChaosPayload.STORAGE), fixture.player(), seed);
                for (int i = 0; i < 36; i++) assertTrue(ItemStack.matches(inventoryBefore.get(i), fixture.inventory().getItem(i)));
            }
        }
    }

    @Test
    void inventoryChaosWorksWhileAChestIsOpenAndKeepsTheChestUntouched() {
        Fixture fixture = fixture();
        SimpleContainer chest = new SimpleContainer(27);
        chest.setItem(0, new ItemStack(Items.EMERALD, 37));
        ChestMenu menu = ChestMenu.threeRows(1, fixture.inventory(), chest);
        fixture.inventory().setItem(0, new ItemStack(Items.DIAMOND, 64));
        fixture.inventory().setItem(15, new ItemStack(Items.ENDER_PEARL, 13));
        replay(menu, UnsortiererMod.selectSlots(menu, fixture.inventory(), ChaosPayload.INVENTORY), fixture.player(), 17);
        assertEquals(37, chest.getItem(0).getCount());
        assertTrue(chest.getItem(0).is(Items.EMERALD));
    }

    @Test
    void normalInventoryAndShulkersUseTheSameValidClickTransactions() {
        Fixture fixture = fixture();
        fixture.inventory().setItem(0, new ItemStack(Items.DIAMOND, 64));
        InventoryMenu inventoryMenu = new InventoryMenu(fixture.inventory(), true, fixture.player());
        replay(inventoryMenu, UnsortiererMod.selectSlots(inventoryMenu, fixture.inventory(), ChaosPayload.INVENTORY), fixture.player(), 42);
        SimpleContainer storage = new SimpleContainer(27);
        fill(storage, 29);
        ShulkerBoxMenu shulker = new ShulkerBoxMenu(2, fixture.inventory(), storage);
        replay(shulker, UnsortiererMod.selectSlots(shulker, fixture.inventory(), ChaosPayload.STORAGE), fixture.player(), 29);
    }

    @Test
    void equalItemTypesWithDifferentCountsAreExchangedWithoutAccidentalMerging() {
        Fixture fixture = fixture();
        SimpleContainer storage = new SimpleContainer(27);
        for (int i = 0; i < 27; i++) storage.setItem(i, new ItemStack(Items.DIAMOND, i + 1));
        ChestMenu menu = ChestMenu.threeRows(1, fixture.inventory(), storage);
        replay(menu, UnsortiererMod.selectSlots(menu, fixture.inventory(), ChaosPayload.STORAGE), fixture.player(), 72);
    }

    @Test
    void emptyAndSingletonInventoriesDoNotCreateItems() {
        Fixture fixture = fixture();
        SimpleContainer storage = new SimpleContainer(27);
        ChestMenu menu = ChestMenu.threeRows(1, fixture.inventory(), storage);
        replay(menu, UnsortiererMod.selectSlots(menu, fixture.inventory(), ChaosPayload.STORAGE), fixture.player(), 8);
        storage.setItem(0, new ItemStack(Items.DIAMOND_SWORD));
        replay(menu, UnsortiererMod.selectSlots(menu, fixture.inventory(), ChaosPayload.STORAGE), fixture.player(), 9);
    }

    @Test
    void filledBundlesAndShulkersKeepTheirContentsAndTheHotbarBufferIsRestored() {
        Fixture fixture = fixture();
        ItemStack bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY.copyWithContents(
                java.util.stream.Stream.of(new ItemStack(Items.DIAMOND, 19), new ItemStack(Items.EMERALD, 7))));
        bundle.set(DataComponents.CUSTOM_NAME, Component.literal("Mein gefülltes Bündel"));
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 64))));
        fixture.inventory().setItem(0, bundle.copy());
        for (int seed = 0; seed < 20; seed++) {
            SimpleContainer storage = new SimpleContainer(27);
            storage.setItem(0, bundle.copy());
            storage.setItem(1, box.copy());
            storage.setItem(2, new ItemStack(Items.DIAMOND, 64));
            ChestMenu menu = ChestMenu.threeRows(1, fixture.inventory(), storage);
            replay(menu, UnsortiererMod.selectSlots(menu, fixture.inventory(), ChaosPayload.STORAGE), fixture.player(), seed);
        }
    }

    private void replay(AbstractContainerMenu menu, List<Slot> slots, Player player, long seed) {
        List<ItemStack> original = slots.stream().map(slot -> slot.getItem().copy()).toList();
        int buffer = -1;
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i).container == player.getInventory() && slots.get(i).getContainerSlot() == 0) buffer = i;
        }
        ItemStack bufferBefore = player.getInventory().getItem(0).copy();
        var plan = MinecraftClickPlan.create(original, new Random(seed), buffer);
        int total = original.stream().mapToInt(ItemStack::getCount).sum();
        for (var batch : plan.batches()) {
            assertTrue(menu.getCarried().isEmpty());
            for (var click : batch.clicks()) {
                assertTrue(click.slot() >= 0 && click.slot() < slots.size());
                menu.clicked(slots.get(click.slot()).index, click.button(),
                        click.operation() == InventoryClickPlanner.Operation.SWAP ? ContainerInput.SWAP : ContainerInput.PICKUP,
                        player);
            }
            assertTrue(menu.getCarried().isEmpty(), "cursor must be empty at every cancellation boundary");
            for (int i = 0; i < slots.size(); i++) {
                assertTrue(ItemStack.matches(batch.after().get(i), slots.get(i).getItem()), "seed=" + seed + " slot=" + i);
            }
            assertEquals(total, slots.stream().mapToInt(slot -> slot.getItem().getCount()).sum());
            if (buffer == -1) assertTrue(ItemStack.matches(bufferBefore, player.getInventory().getItem(0)), "hotbar buffer not restored");
        }
        List<ItemStack> result = slots.stream().map(Slot::getItem).toList();
        List<ItemStack> variants = new ArrayList<>();
        for (ItemStack item : original) {
            if (!item.isEmpty() && variants.stream().noneMatch(v -> ItemStack.isSameItemSameComponents(v, item))) variants.add(item);
        }
        for (ItemStack variant : variants) {
            assertEquals(original.stream().filter(s -> ItemStack.isSameItemSameComponents(s, variant)).mapToInt(ItemStack::getCount).sum(),
                    result.stream().filter(s -> ItemStack.isSameItemSameComponents(s, variant)).mapToInt(ItemStack::getCount).sum());
        }
        assertEquals(Math.min(total, slots.size()), result.stream().filter(s -> !s.isEmpty()).count());
    }

    @Test
    void twistOnlyPermutesTheNineHotbarSlotsEvenWithAnOpenChest() {
        Fixture fixture = fixture();
        SimpleContainer storage = new SimpleContainer(27);
        storage.setItem(0, new ItemStack(Items.EMERALD, 47));
        ChestMenu menu = ChestMenu.threeRows(1, fixture.inventory(), storage);
        for (int i = 0; i < 36; i++) {
            ItemStack stack = new ItemStack(Items.DIAMOND, i + 1);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal("Slot " + i));
            fixture.inventory().setItem(i, stack);
        }
        List<ItemStack> original = fixture.inventory().getNonEquipmentItems().stream().map(ItemStack::copy).toList();
        for (var swap : HotbarTwist.plan(new Random(47))) {
            Slot slot = menu.slots.stream().filter(s -> s.container == fixture.inventory()
                    && s.getContainerSlot() == swap.first()).findFirst().orElseThrow();
            menu.clicked(slot.index, swap.second(), ContainerInput.SWAP, fixture.player());
        }
        for (int i = 9; i < 36; i++) assertTrue(ItemStack.matches(original.get(i), fixture.inventory().getItem(i)));
        for (int i = 0; i < 9; i++) {
            ItemStack expected = original.get(i);
            assertEquals(1, java.util.stream.IntStream.range(0, 9)
                    .filter(n -> ItemStack.matches(expected, fixture.inventory().getItem(n))).count());
        }
        assertEquals(47, storage.getItem(0).getCount());
        assertTrue(menu.getCarried().isEmpty());
    }

    @Test
    void twistinvPermutesAll36SlotsAndPreservesWholeStacksEquipmentAndOpenChests() {
        for (boolean creativeFlight : new boolean[]{false, true}) {
            for (boolean openChest : new boolean[]{false, true}) {
                Fixture fixture = fixture();
                when(fixture.player().isCreative()).thenReturn(creativeFlight);
                when(fixture.player().hasInfiniteMaterials()).thenReturn(creativeFlight);
                when(fixture.player().onGround()).thenReturn(false);
                Abilities abilities = new Abilities();
                abilities.flying = creativeFlight;
                abilities.mayfly = creativeFlight;
                abilities.instabuild = creativeFlight;
                when(fixture.player().getAbilities()).thenReturn(abilities);
                for (int seed = 0; seed < 30; seed++) {
                    for (int i = 0; i < 36; i++) {
                        ItemStack stack = (i + seed) % 5 == 0 ? ItemStack.EMPTY
                                : new ItemStack(Items.DIAMOND, 1 + (i + seed) % 64);
                        if (!stack.isEmpty()) stack.set(DataComponents.CUSTOM_NAME, Component.literal("Stack " + i));
                        fixture.inventory().setItem(i, stack);
                    }
                    ItemStack bundle = new ItemStack(Items.BUNDLE);
                    bundle.set(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY.copyWithContents(
                            java.util.stream.Stream.of(new ItemStack(Items.EMERALD, 17))));
                    ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
                    shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 64))));
                    fixture.inventory().setItem(0, bundle);
                    fixture.inventory().setItem(1, shulker);
                    SimpleContainer chest = new SimpleContainer(27);
                    chest.setItem(0, new ItemStack(Items.EMERALD, 47));
                    AbstractContainerMenu menu = openChest ? ChestMenu.threeRows(1, fixture.inventory(), chest)
                            : new InventoryMenu(fixture.inventory(), true, fixture.player());
                    List<Slot> slots = UnsortiererMod.selectSlots(menu, fixture.inventory(), ChaosPayload.INVENTORY);
                    assertEquals(36, slots.size());
                    List<Slot> untouched = menu.slots.stream().filter(slot -> !slots.contains(slot)).toList();
                    List<ItemStack> outside = untouched.stream().map(slot -> slot.getItem().copy()).toList();
                    List<ItemStack> original = slots.stream().map(slot -> slot.getItem().copy()).toList();
                    int buffer = java.util.stream.IntStream.range(0, slots.size())
                            .filter(i -> slots.get(i).getContainerSlot() == 0).findFirst().orElseThrow();
                    var plan = MinecraftClickPlan.twist(original, new Random(seed), buffer);
                    for (var batch : plan.batches()) {
                        for (var click : batch.clicks()) {
                            assertEquals(InventoryClickPlanner.Operation.SWAP, click.operation());
                            menu.clicked(slots.get(click.slot()).index, click.button(), ContainerInput.SWAP, fixture.player());
                        }
                        assertTrue(menu.getCarried().isEmpty());
                        for (int i = 0; i < slots.size(); i++) assertTrue(ItemStack.matches(batch.after().get(i), slots.get(i).getItem()));
                    }
                    // Compare exact stacks, including count, names and nested container contents.
                    List<ItemStack> remaining = new ArrayList<>(original);
                    for (Slot slot : slots) {
                        int match = java.util.stream.IntStream.range(0, remaining.size())
                                .filter(i -> ItemStack.matches(remaining.get(i), slot.getItem())).findFirst().orElse(-1);
                        assertTrue(match >= 0, "Stack changed or duplicated");
                        remaining.remove(match);
                    }
                    assertTrue(remaining.isEmpty());
                    assertTrue(java.util.stream.IntStream.range(0, 36)
                            .anyMatch(i -> !ItemStack.matches(original.get(i), slots.get(i).getItem())));
                    for (int i = 0; i < untouched.size(); i++) assertTrue(ItemStack.matches(outside.get(i), untouched.get(i).getItem()));
                    assertEquals(47, chest.getItem(0).getCount());
                }
            }
        }
    }

    private void fill(SimpleContainer storage, long seed) {
        Random random = new Random(seed);
        for (int i = 0; i < storage.getContainerSize(); i++) {
            if (random.nextInt(4) == 0) continue;
            ItemStack stack = switch (random.nextInt(7)) {
                case 0 -> new ItemStack(Items.DIAMOND, 1 + random.nextInt(64));
                case 1 -> new ItemStack(Items.ENDER_PEARL, 1 + random.nextInt(16));
                case 2 -> new ItemStack(Items.COBBLESTONE, 1 + random.nextInt(64));
                case 3 -> new ItemStack(Items.DIAMOND_SWORD);
                case 4 -> new ItemStack(Items.BUNDLE);
                case 5 -> new ItemStack(Items.SHULKER_BOX);
                default -> new ItemStack(Items.DIAMOND, 1 + random.nextInt(64));
            };
            if (stack.is(Items.DIAMOND_SWORD)) stack.set(DataComponents.DAMAGE, random.nextInt(100));
            if (random.nextBoolean()) stack.set(DataComponents.CUSTOM_NAME, Component.literal("Variante " + i % 3));
            if (stack.is(Items.SHULKER_BOX)) stack = new ItemStack(Items.BOOK, 1 + random.nextInt(64));
            storage.setItem(i, stack);
        }
    }
}
