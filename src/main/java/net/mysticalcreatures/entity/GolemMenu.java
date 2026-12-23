package net.mysticalcreatures.entity;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.item.DwarfItems;
import org.jspecify.annotations.Nullable;

/** A tela do golem toupeira: a casa da runa, que diz o que ele faz, e doze casas de carga. */
public final class GolemMenu extends AbstractContainerMenu {
    public static MenuType<GolemMenu> TYPE;
    private final Container pack;
    private final @Nullable GolemMole golem;

    static void register() {
        TYPE = Registry.register(BuiltInRegistries.MENU, MysticalCreatures.id("golem_mole"),
                new MenuType<>((id, inventory) -> new GolemMenu(id, inventory, new SimpleContainer(GolemMole.SLOTS), null), FeatureFlags.VANILLA_SET));
    }

    GolemMenu(int id, Inventory inventory, Container pack, @Nullable GolemMole golem) {
        super(TYPE, id);
        this.pack = pack;
        this.golem = golem;
        pack.startOpen(inventory.player);
        this.addSlot(new Slot(pack, GolemMole.RUNE_SLOT, 69, 57, Slot.Section.CONTAINER) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(DwarfItems.MINE_RUNE) || stack.is(DwarfItems.COMBAT_RUNE) || stack.is(DwarfItems.COLLECT_RUNE);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        for (int i = 0; i < 12; i++) this.addSlot(new Slot(pack, i + 1, 98 + i % 3 * 18, 30 + i / 3 * 18, Slot.Section.CONTAINER));
        this.addStandardInventorySlots(inventory, 8, 124);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.golem == null || this.golem.isAlive() && this.golem.distanceToSqr(player) <= 64.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        if (index < GolemMole.SLOTS ? !this.moveItemStackTo(stack, GolemMole.SLOTS, this.slots.size(), true) : !this.moveItemStackTo(stack, 0, GolemMole.SLOTS, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.pack.stopOpen(player);
    }

}
