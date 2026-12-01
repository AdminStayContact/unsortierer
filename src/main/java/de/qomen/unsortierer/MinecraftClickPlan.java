package de.qomen.unsortierer;

import java.util.List;
import java.util.random.RandomGenerator;
import net.minecraft.world.item.ItemStack;

public final class MinecraftClickPlan {
    private MinecraftClickPlan() { }
    public static final InventoryClickPlanner.Stacks<ItemStack> STACKS = new InventoryClickPlanner.Stacks<>() {
        public int count(ItemStack stack) { return stack.isEmpty() ? 0 : stack.getCount(); }
        public boolean sameItem(ItemStack a, ItemStack b) { return ItemStack.isSameItemSameComponents(a, b); }
        public ItemStack copy(ItemStack stack, int count) { return stack.copyWithCount(count); }
        public ItemStack empty() { return ItemStack.EMPTY; }
    };
    public static InventoryClickPlanner.Plan<ItemStack> create(List<ItemStack> contents, RandomGenerator random, int hotbarBufferIndex) {
        return InventoryClickPlanner.plan(contents, STACKS, random, hotbarBufferIndex);
    }
    public static InventoryClickPlanner.Plan<ItemStack> twist(List<ItemStack> contents, RandomGenerator random, int hotbarBufferIndex) {
        return InventoryClickPlanner.permutation(contents, STACKS, random, hotbarBufferIndex);
    }
}
