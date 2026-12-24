package net.mysticalcreatures.entity.ice;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/**
 * O inventário das montarias do Ice and Fire, no desenho do original: a do hipogrifo e do hipocampo tem sela, baú, armadura e os
 * quinze espaços do baú; a do dragão, o estandarte e as quatro peças da armadura.
 */
public final class IceMenu extends AbstractContainerMenu {
    public static ExtendedMenuType<IceMenu, Data> TYPE;
    private static final int[][] DRAGON = {{8, 54}, {8, 18}, {8, 36}, {153, 18}, {153, 36}};

    /** O que o cliente precisa para montar o mesmo menu: de quem é e quantos espaços tem. */
    public record Data(int entity, int size) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Data> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Data::entity, ByteBufCodecs.VAR_INT, Data::size, Data::new);
    }

    private final Container pack;
    private final @Nullable IceMount mount;

    static void register() {
        TYPE = Registry.register(BuiltInRegistries.MENU, MysticalCreatures.id("ice_mount"), new ExtendedMenuType<>((id, inventory, data) ->
                new IceMenu(id, inventory, new SimpleContainer(data.size()), inventory.player.level().getEntity(data.entity()) instanceof IceMount mount ? mount : null), Data.CODEC));
    }

    IceMenu(int id, Inventory inventory, Container pack, @Nullable IceMount mount) {
        super(TYPE, id);
        this.pack = pack;
        this.mount = mount;
        pack.startOpen(inventory.player);
        if (this.isDragon()) {
            for (int i = 0; i < pack.getContainerSize(); i++) this.addSlot(new Gear(i, DRAGON[i][0], DRAGON[i][1]));
        } else {
            this.addSlot(new Gear(0, 8, 18));
            this.addSlot(new Gear(1, 8, 36));
            this.addSlot(new Gear(2, 8, 52));
            for (int i = 0; i < 15; i++) this.addSlot(new Gear(3 + i, 80 + i % 5 * 18, 18 + i / 5 * 18));
        }
        this.addStandardInventorySlots(inventory, 8, this.isDragon() ? 132 : 84);
    }

    public boolean isDragon() {
        return this.pack.getContainerSize() < 18;
    }

    public @Nullable IceMount mount() {
        return this.mount;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.pack.stillValid(player) && (this.mount == null || this.mount.isAlive());
    }

    /** Do menu para o inventário; do inventário para o lugar de cada peça, depois o baú, e se não cabe, entre o inventário e a barra. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        int own = this.pack.getContainerSize(), hotbar = own + 27, end = this.slots.size();
        boolean moved = index < own ? this.moveItemStackTo(stack, own, end, true)
                : this.moveItemStackTo(stack, 0, own, false) || (index >= hotbar ? this.moveItemStackTo(stack, own, hotbar, false) : this.moveItemStackTo(stack, hotbar, end, false));
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.pack.stopOpen(player);
    }

    /** Um espaço que só aceita o que a montaria sabe vestir; os do baú só existem com ele posto. */
    private final class Gear extends Slot {
        Gear(int slot, int x, int y) {
            super(IceMenu.this.pack, slot, x, y, slot < 3 || IceMenu.this.isDragon() ? Slot.Section.EQUIPMENT : Slot.Section.CONTAINER);
        }

        private boolean cargo() {
            return !IceMenu.this.isDragon() && this.getContainerSlot() > 2;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return IceMenu.this.mount != null && IceMenu.this.mount.fits(this.getContainerSlot(), stack);
        }

        @Override
        public int getMaxStackSize() {
            return this.cargo() ? super.getMaxStackSize() : 1;
        }

        @Override
        public boolean isActive() {
            return !this.cargo() || IceMenu.this.mount != null && IceMenu.this.mount.isChested();
        }
    }

    /** Abre o inventário da montaria. */
    static final class Provider implements ExtendedMenuProvider<Data> {
        private final IceMount mount;

        Provider(IceMount mount) {
            this.mount = mount;
        }

        @Override
        public Data getScreenOpeningData(ServerPlayer player) {
            return new Data(this.mount.getId(), this.mount.pack().getContainerSize());
        }

        @Override
        public Component getDisplayName() {
            return this.mount.getDisplayName();
        }

        @Override
        public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
            return new IceMenu(id, inventory, this.mount.pack(), this.mount);
        }
    }
}
