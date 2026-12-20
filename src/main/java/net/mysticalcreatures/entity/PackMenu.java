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
import org.jspecify.annotations.Nullable;

/**
 * O bolso dos glitterons. O do glitteron tem a armadura (só aceita a da etiqueta) e o que ele juntou (só se tira); o
 * do gordo tem 54 espaços livres. Vale enquanto o bicho vive e está a até 8 blocos.
 */
public final class PackMenu extends AbstractContainerMenu {
    public static MenuType<PackMenu> GLITTERON;
    public static MenuType<PackMenu> CHUBBY;

    private final Container pack;
    private final @Nullable Creature mob;

    static void register() {
        GLITTERON = Registry.register(BuiltInRegistries.MENU, MysticalCreatures.id("glitteron"),
                new MenuType<>((id, inventory) -> new PackMenu(GLITTERON, id, inventory, new SimpleContainer(2), null), FeatureFlags.VANILLA_SET));
        CHUBBY = Registry.register(BuiltInRegistries.MENU, MysticalCreatures.id("chubby_glitteron"),
                new MenuType<>((id, inventory) -> new PackMenu(CHUBBY, id, inventory, new SimpleContainer(54), null), FeatureFlags.VANILLA_SET));
    }

    PackMenu(MenuType<PackMenu> type, int id, Inventory inventory, Container pack, @Nullable Creature mob) {
        super(type, id);
        this.pack = pack;
        this.mob = mob;
        pack.startOpen(inventory.player);
        if (type == GLITTERON) {
            this.addSlot(new Slot(pack, 1, 104, 17, Slot.Section.CONTAINER) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
            this.addSlot(new Slot(pack, 0, 81, 17, Slot.Section.CONTAINER) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.is(Goblins.GLITTERON_ARMOR);
                }
            });
            this.addStandardInventorySlots(inventory, 6, 56);
        } else {
            for (int row = 0; row < 6; row++) {
                for (int column = 0; column < 9; column++) this.addSlot(new Slot(pack, column + row * 9, 6 + column * 18, 6 + row * 18, Slot.Section.CONTAINER));
            }
            this.addStandardInventorySlots(inventory, 6, 122);
        }
    }

    public boolean isGlitteron() {
        return this.getType() == GLITTERON;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.mob == null || this.mob.isAlive() && this.mob.distanceToSqr(player) <= 64.0;
    }

    /** Do bolso para o inventário; do inventário para o bolso e, se não cabe, entre o inventário e a barra. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        int size = this.pack.getContainerSize();
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < size) {
            if (!this.moveItemStackTo(stack, size, this.slots.size(), true)) return ItemStack.EMPTY;
        } else if (!this.moveItemStackTo(stack, 0, size, false)) {
            if (index < size + 27) {
                if (!this.moveItemStackTo(stack, size + 27, this.slots.size(), false)) return ItemStack.EMPTY;
            } else if (!this.moveItemStackTo(stack, size, size + 27, false)) {
                return ItemStack.EMPTY;
            }
        }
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
