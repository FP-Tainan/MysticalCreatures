package net.mysticalcreatures.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.equipment.ArmorType;

/**
 * O item do Legendary Creatures: o chapéu de palha que o espantalho solta. Na cabeça, ele impede o espantalho de sair da
 * plantação que o jogador quebra, e cada plantação quebrada gasta 1 de durabilidade dele.
 */
public final class LegendaryItems {
    public static Item STRAW_HAT;

    private LegendaryItems() {}

    public static void register() {
        // capacete sem defesa, durabilidade 220 (11 × 20), encantável como o couro; conserta com trigo
        STRAW_HAT = ModItems.register("straw_hat", Item::new, ModItems.armor(ArmorType.HELMET, 20, 0, 17, 0.0F, 0.0F,
                        SoundEvents.ARMOR_EQUIP_LEATHER, LizardItems.asset("straw_hat"))
                .repairable(Items.WHEAT).rarity(Rarity.RARE)
                .component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("tooltip.mysticalcreatures.straw_hat")
                        .withStyle(style -> style.withColor(ChatFormatting.BLUE).withItalic(false))))));
    }

    /** O chapéu que o jogador tem na cabeça, ou vazio. */
    public static ItemStack strawHat(Player player) {
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        return head.is(STRAW_HAT) ? head : ItemStack.EMPTY;
    }
}
