package net.mysticalcreatures.item;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;

/** O item do elfo da floresta: o Arco Élfico. */
public final class ElfItems {
    public static Item ELVEN_BOW;

    private ElfItems() {}

    public static void register() {
        // durabilidade 1561; só aceita os encantamentos de durabilidade (no original, os de arco apareciam e não faziam nada)
        ELVEN_BOW = ModItems.register("elven_bow", ElvenBow::new, new Item.Properties().durability(1561).enchantable(15).rarity(Rarity.UNCOMMON)
                .component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("tooltip.mysticalcreatures.elven_bow")
                        .withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false))))));
    }

    /**
     * Dispara na hora, sem puxar a corda: segurando o botão sai uma rajada (o jogo repete o uso a cada 4 ticks). Flecha
     * comum a 3,15, sem crítico; gasta 1 de durabilidade e 1 flecha (no criativo, nenhuma). Dez tiros seguidos (cada um a
     * até 2 s do anterior) superaquecem o arco por 5 s.
     */
    public static final class ElvenBow extends Item {
        public static final int OVERHEAT_SHOTS = 10, OVERHEAT_TICKS = 100, STREAK_TICKS = 40;

        public ElvenBow(Item.Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack bow = player.getItemInHand(hand);
            boolean creative = player.hasInfiniteMaterials();
            ItemStack ammo = ammo(player);
            if (!creative && ammo.isEmpty()) return InteractionResult.FAIL;
            if (level instanceof ServerLevel server) {
                Arrow arrow = new Arrow(server, player, new ItemStack(Items.ARROW), bow);
                if (creative) arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                arrow.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 3.15F, 1.0F);
                server.addFreshEntity(arrow);
                if (!creative) ammo.shrink(1);
                heat(bow, player, server.getGameTime());
                bow.hurtAndBreak(1, player, hand);
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1.0F,
                    1.0F / (level.getRandom().nextFloat() * 0.5F + 1.0F));
            return InteractionResult.CONSUME;
        }

        /** Conta o tiro na sequência; no décimo, o arco esfria por 5 s. */
        static void heat(ItemStack bow, Player player, long now) {
            CompoundTag tag = bow.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            long last = tag.getLongOr("LastShot", Long.MIN_VALUE / 2);
            int shots = now - last <= STREAK_TICKS ? tag.getIntOr("Shots", 0) + 1 : 1;
            if (shots >= OVERHEAT_SHOTS) {
                player.getCooldowns().addCooldown(bow, OVERHEAT_TICKS);
                shots = 0;
            }
            tag.putLong("LastShot", now);
            tag.putInt("Shots", shots);
            CustomData.set(DataComponents.CUSTOM_DATA, bow, tag);
        }

        /** Só flecha comum: primeiro nas mãos, depois no inventário. */
        static ItemStack ammo(Player player) {
            for (InteractionHand hand : new InteractionHand[] {InteractionHand.OFF_HAND, InteractionHand.MAIN_HAND}) {
                ItemStack stack = player.getItemInHand(hand);
                if (stack.is(Items.ARROW)) return stack;
            }
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (stack.is(Items.ARROW)) return stack;
            }
            return ItemStack.EMPTY;
        }
    }
}
