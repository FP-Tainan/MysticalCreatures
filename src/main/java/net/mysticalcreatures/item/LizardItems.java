package net.mysticalcreatures.item;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Lizards;

/** Os itens dos homens-lagarto do tral: as escamas, a cabeça de lagarto (o disfarce) e a espada envenenada. */
public final class LizardItems {
    public static Item LIZARD_SCALES, LIZARD_HEAD, POISONOUS_SWORD;

    /** Conserto da cabeça de lagarto: as escamas (no original, a etiqueta de conserto não existia). */
    public static final TagKey<Item> LIZARD_SCALES_REPAIR = TagKey.create(Registries.ITEM, MysticalCreatures.id("repairs_with_lizard_scales"));

    private LizardItems() {}

    public static void register() {
        LIZARD_SCALES = ModItems.register("lizard_scales", Item::new, new Item.Properties());
        // capacete de defesa 0 e durabilidade 55 (couro × 5): com ele, os lagartos (menos o bruto) não miram você
        LIZARD_HEAD = ModItems.register("lizard_head", Item::new, ModItems.armor(ArmorType.HELMET, 5, 0, 15, 0.0F, 0.0F,
                        SoundEvents.ARMOR_EQUIP_LEATHER, asset("lizard_head"))
                .repairable(LIZARD_SCALES_REPAIR).rarity(Rarity.UNCOMMON).component(DataComponents.LORE, lore("lizard_head")));
        // a espada: 8,5 de dano e 1 golpe por segundo, como no original; aqui é espada de verdade (gasta e aceita Afiação)
        POISONOUS_SWORD = ModItems.register("lizard_poisonous_sword", PoisonousSword::new, new Item.Properties()
                .sword(new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 1750, 6.0F, 0.0F, 14, LIZARD_SCALES_REPAIR), 7.5F, -3.0F)
                .rarity(Rarity.RARE).component(DataComponents.LORE, lore("lizard_poisonous_sword")));
    }

    private static ItemLore lore(String id) {
        return new ItemLore(List.of(Component.translatable("tooltip.mysticalcreatures." + id)
                .withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false))));
    }

    /** Envenena quem apanha: Veneno II por 13 s. */
    static final class PoisonousSword extends Item {
        PoisonousSword(Item.Properties properties) {
            super(properties);
        }

        @Override
        public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            super.hurtEnemy(stack, target, attacker);
            Lizards.poison(target, attacker);
        }
    }

    static ResourceKey<EquipmentAsset> asset(String name) {
        return ResourceKey.create(EquipmentAssets.ROOT_ID, MysticalCreatures.id(name));
    }
}
