package net.mysticalcreatures.entity;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ArmorSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/**
 * O menu da montaria, no desenho do original: sela e armadura de cavalo à esquerda e, se ela leva baú, 3 fileiras de
 * até 9 colunas (6 × 9 nas grandes). Os espaços de sela e armadura são os do próprio corpo dela, como no cavalo.
 */
public final class MountMenu extends AbstractContainerMenu {
    public static ExtendedMenuType<MountMenu, Data> TYPE;
    private static final Identifier SADDLE_SPRITE = Identifier.withDefaultNamespace("container/slot/saddle");
    private static final Identifier ARMOR_SPRITE = Identifier.withDefaultNamespace("container/slot/horse_armor");

    /** O que o cliente precisa para montar o mesmo menu: quem é a montaria e quantas colunas de baú (0 = sem baú). */
    public record Data(int entity, int columns) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Data> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Data::entity, ByteBufCodecs.VAR_INT, Data::columns, Data::new);
    }

    private final Container chest;
    private final @Nullable MountCreature mount;
    private final int columns;

    public static void register() {
        TYPE = Registry.register(BuiltInRegistries.MENU, MysticalCreatures.id("mount"), new ExtendedMenuType<>((id, inventory, data) -> {
            MountCreature mount = inventory.player.level().getEntity(data.entity()) instanceof MountCreature found ? found : null;
            int size = data.columns() == 0 ? 0 : data.columns() > 9 ? 54 : data.columns() * 3;
            return new MountMenu(id, inventory, new SimpleContainer(Math.max(size, 1)), mount, data.columns());
        }, Data.CODEC));
    }

    MountMenu(int id, Inventory inventory, Container chest, @Nullable MountCreature mount, int columns) {
        super(TYPE, id);
        this.chest = chest;
        this.mount = mount;
        this.columns = columns;
        chest.startOpen(inventory.player);
        boolean big = columns > 9;
        int top = big ? 27 : 0;
        if (mount != null) {
            this.addSlot(new ArmorSlot(mount.createEquipmentSlotContainer(EquipmentSlot.SADDLE), mount, EquipmentSlot.SADDLE, 0, 8, 18 + top, SADDLE_SPRITE) {
                @Override
                public boolean isActive() {
                    return mount.canUseSlot(EquipmentSlot.SADDLE);
                }
            });
            this.addSlot(new ArmorSlot(mount.createEquipmentSlotContainer(EquipmentSlot.BODY), mount, EquipmentSlot.BODY, 0, 8, 36 + top, ARMOR_SPRITE) {
                @Override
                public boolean isActive() {
                    return mount.canUseSlot(EquipmentSlot.BODY);
                }
            });
        } else {
            // sem a montaria no cliente (não deveria acontecer): espaços mortos, para o número bater com o servidor
            SimpleContainer dead = new SimpleContainer(2);
            this.addSlot(new Slot(dead, 0, 8, 18 + top, Slot.Section.EQUIPMENT));
            this.addSlot(new Slot(dead, 1, 8, 36 + top, Slot.Section.EQUIPMENT));
        }
        if (columns > 0) {
            int rows = big ? 6 : 3, perRow = Math.min(columns, 9);
            for (int row = 0; row < rows; row++) {
                for (int column = 0; column < perRow; column++) {
                    this.addSlot(new Slot(chest, column + row * perRow, 80 + column * 18, 18 + row * 18, Slot.Section.CONTAINER));
                }
            }
        }
        int left = columns > 5 ? 36 : 0;
        this.addStandardInventorySlots(inventory, 8 + left, 84 + top * 2);
    }

    public @Nullable MountCreature mount() {
        return this.mount;
    }

    /** Colunas do baú; 0 = sem baú. */
    public int columns() {
        return this.columns;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.mount != null && this.mount.isAlive() && this.mount.isTame() && this.mount.hasChest() == (this.columns > 0)
                && player.isWithinEntityInteractionRange(this.mount, 4.0);
    }

    /** Do menu para o inventário; do inventário para a armadura, a sela, o baú e, se não cabe, entre o inventário e a barra. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int playerStart = this.slots.size() - 36;
        if (index < playerStart) {
            if (!this.moveItemStackTo(stack, playerStart, this.slots.size(), true)) return ItemStack.EMPTY;
        } else if (this.getSlot(1).mayPlace(stack) && !this.getSlot(1).hasItem()) {
            if (!this.moveItemStackTo(stack, 1, 2, false)) return ItemStack.EMPTY;
        } else if (this.getSlot(0).mayPlace(stack) && !this.getSlot(0).hasItem()) {
            if (!this.moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
        } else if (playerStart <= 2 || !this.moveItemStackTo(stack, 2, playerStart, false)) {
            int hotbar = playerStart + 27;
            if (index >= hotbar) {
                if (!this.moveItemStackTo(stack, playerStart, hotbar, false)) return ItemStack.EMPTY;
            } else if (!this.moveItemStackTo(stack, hotbar, this.slots.size(), false)) {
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
        this.chest.stopOpen(player);
    }

    /** Abre o menu da montaria (o servidor manda o id e as colunas junto). */
    public static final class Provider implements ExtendedMenuProvider<Data> {
        private final MountCreature mount;

        public Provider(MountCreature mount) {
            this.mount = mount;
        }

        @Override
        public Data getScreenOpeningData(ServerPlayer player) {
            return new Data(this.mount.getId(), this.mount.hasChest() ? this.mount.mount().columns : 0);
        }

        @Override
        public Component getDisplayName() {
            return this.mount.getDisplayName();
        }

        @Override
        public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
            int columns = this.mount.hasChest() ? this.mount.mount().columns : 0;
            return new MountMenu(id, inventory, this.mount.chest(), this.mount, columns);
        }
    }
}
