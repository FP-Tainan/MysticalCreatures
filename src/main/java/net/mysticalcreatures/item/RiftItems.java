package net.mysticalcreatures.item;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.rift.RiftEffects;
import net.mysticalcreatures.entity.rift.RiftPearl;
import net.mysticalcreatures.entity.rift.Rifts;
import org.jspecify.annotations.Nullable;

/** O que os endermen das fatias 31 e 32 largam: as oito pérolas, os três capuzes, o dente e o que se faz com ele. */
public final class RiftItems {
    /** O que cada pérola faz está em {@link RiftPearl}. */
    public enum Pearl { CORRUPTED, SOUL, ANCIENT, BUBBLE, SUMMONER, ICY, CRIMSON, WARPED }

    /** A vida que o mascote recupera dentro da pérola, e até onde. */
    private static final int REST = 2500, RESTED = 30;
    private static final TagKey<Item> TEETH = TagKey.create(Registries.ITEM, MysticalCreatures.id("enderman_teeth"));
    /** A criatura ligada à pérola das almas. */
    public static DataComponentType<UUID> BOUND;
    public static Item CORRUPTED_PEARL, SOUL_PEARL, ANCIENT_PEARL, BUBBLE_PEARL, SUMMONER_PEARL, ICY_PEARL, CRIMSON_PEARL, WARPED_PEARL;
    public static Item ENDERMAN_TOOTH, CORRUPTED_BLADE, CORRUPTED_SHIELD, BADLANDS_HOOD, SAVANNA_HOOD, SNOWY_HOOD;

    private RiftItems() {}

    static void register() {
        RiftEffects.register();
        BOUND = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, MysticalCreatures.id("bound_soul"), DataComponentType.<UUID>builder().persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC).build());
        CORRUPTED_PEARL = pearl(Pearl.CORRUPTED);
        SOUL_PEARL = pearl(Pearl.SOUL);
        ANCIENT_PEARL = pearl(Pearl.ANCIENT);
        BUBBLE_PEARL = pearl(Pearl.BUBBLE);
        SUMMONER_PEARL = pearl(Pearl.SUMMONER);
        ICY_PEARL = pearl(Pearl.ICY);
        CRIMSON_PEARL = pearl(Pearl.CRIMSON);
        WARPED_PEARL = pearl(Pearl.WARPED);
        ENDERMAN_TOOTH = item("enderman_tooth", Item::new, new Item.Properties());
        CORRUPTED_BLADE = item("corrupted_blade", Blade::new, new Item.Properties().component(DataComponents.LORE, lore("corrupted_blade")).sword(new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 250, 6.0F, 2.0F, 22, TEETH), 3.0F, -2.4F));
        CORRUPTED_SHIELD = item("corrupted_shield", ShieldItem::new, new Item.Properties().component(DataComponents.LORE, lore("corrupted_shield")).durability(672).repairable(TEETH).equippableUnswappable(EquipmentSlot.OFFHAND)
                .delayedComponent(DataComponents.BLOCKS_ATTACKS, context -> new BlocksAttacks(0.25F, 1.0F, List.of(new BlocksAttacks.DamageReduction(90.0F, Optional.empty(), 0.0F, 1.0F)), new BlocksAttacks.ItemDamageFunction(3.0F, 1.0F, 1.0F),
                        Optional.of(context.getOrThrow(DamageTypeTags.BYPASSES_SHIELD)), Optional.of(SoundEvents.SHIELD_BLOCK), Optional.of(SoundEvents.SHIELD_BREAK)))
                .component(DataComponents.BREAK_SOUND, SoundEvents.SHIELD_BREAK));
        BADLANDS_HOOD = hood("badlands_hood");
        SAVANNA_HOOD = hood("savanna_hood");
        SNOWY_HOOD = hood("snowy_hood");
    }

    private static Item item(String id, Function<Item.Properties, Item> factory, Item.Properties properties) {
        return IceItems.register(id, factory, properties);
    }

    private static Item pearl(Pearl pearl) {
        String id = pearl.name().toLowerCase(java.util.Locale.ROOT) + "_pearl";
        return item(id, properties -> new PearlItem(pearl, properties), new Item.Properties().stacksTo(16).useCooldown(1.0F).component(DataComponents.LORE, lore(id)));
    }

    /** Veste-se no peito, mas é a cabeça que ele esconde dos endermen. */
    private static Item hood(String id) {
        return item(id, Item::new, ModItems.armor(ArmorType.CHESTPLATE, 11, 5, 15, 0.0F, 0.0F, SoundEvents.ARMOR_EQUIP_LEATHER, EquipmentAssets.LEATHER).durability(165).component(DataComponents.LORE, lore("enderman_hood")));
    }

    private static Component line(String key, ChatFormatting color, Object... args) {
        return Component.translatable("tooltip.mysticalcreatures." + key, args).withStyle(style -> style.withColor(color).withItalic(false));
    }

    private static ItemLore lore(String key) {
        return new ItemLore(List.of(line(key, ChatFormatting.GRAY)));
    }

    /** De capuz de enderman nos ombros, nenhum deles se ofende com o olhar. */
    public static boolean isHooded(LivingEntity wearer) {
        ItemStack chest = wearer.getItemBySlot(EquipmentSlot.CHEST);
        return chest.is(BADLANDS_HOOD) || chest.is(SAVANNA_HOOD) || chest.is(SNOWY_HOOD);
    }

    /** Três golpes em quatro, a lâmina ou o escudo atira o outro longe. */
    public static boolean corrupt(ServerLevel level, LivingEntity other) {
        return level.getRandom().nextInt(4) != 0 && Rifts.hurl(level, other, 32);
    }

    /** O golpe que o escudo aparou. */
    public static void parried(ServerLevel level, LivingEntity defender, LivingEntity attacker) {
        ItemStack shield = defender.getItemBlockingWith();
        if (shield != null && shield.is(CORRUPTED_SHIELD) && corrupt(level, attacker)) attacker.hurtServer(level, attacker.damageSources().enderPearl(), 2.0F);
    }

    // ---------------------------------------------------------------- o que elas guardam

    /** A criatura ligada a esta pérola, se está neste mundo e por perto o bastante para existir. */
    public static @Nullable Entity bound(ServerLevel level, ItemStack stack) {
        UUID id = stack.get(BOUND);
        return id == null ? null : level.getEntity(id);
    }

    public static boolean holdsPet(ItemStack stack) {
        return !stack.getOrDefault(DataComponents.BUCKET_ENTITY_DATA, CustomData.EMPTY).isEmpty();
    }

    /** O texto e o brilho da pérola antiga acompanham quem está dentro dela. */
    public static void describe(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.BUCKET_ENTITY_DATA, CustomData.EMPTY).copyTag();
        List<Component> lines = new ArrayList<>(lore("ancient_pearl").lines());
        if (!tag.isEmpty()) lines.add(line("ancient_pearl.pet", ChatFormatting.GREEN, Component.translatable("entity.mysticalcreatures." + tag.getStringOr("Pet", "pet_enderman")), (int) tag.getFloatOr("Health", 0.0F)));
        stack.set(DataComponents.LORE, new ItemLore(lines));
        if (tag.isEmpty()) stack.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
        else stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
    }

    /** Uma pérola destas na mão; a das almas antes precisa de alguém ligado a ela. */
    public static final class PearlItem extends Item {
        public final Pearl pearl;

        PearlItem(Pearl pearl, Properties properties) {
            super(properties);
            this.pearl = pearl;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (this.pearl == Pearl.SOUL) {
                if (player.isShiftKeyDown()) return InteractionResult.PASS;
                if (!stack.has(BOUND)) return InteractionResult.FAIL;
                if (level instanceof ServerLevel server && bound(server, stack) == null) {
                    player.sendOverlayMessage(Component.translatable("message.mysticalcreatures.soul_pearl.away"));
                    return InteractionResult.FAIL;
                }
            }
            boolean bubble = this.pearl == Pearl.BUBBLE;
            SoundEvent sound = bubble ? MysticalCreatures.sound("rift.bubble_pearl_throw") : SoundEvents.ENDER_PEARL_THROW;
            if (sound != null) level.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.NEUTRAL, 0.5F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
            if (level instanceof ServerLevel server) Projectile.spawnProjectileFromRotation(RiftPearl::new, server, stack, player, 0.0F, bubble ? 0.4F : 1.5F, 1.0F);
            player.awardStat(Stats.ITEM_USED.get(this));
            stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }

        /** Agachado, liga a pérola das almas a quem ele toca. */
        @Override
        public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
            if (this.pearl != Pearl.SOUL || !player.isShiftKeyDown() || Rifts.isAnchored(target)) return super.interactLivingEntity(stack, player, target, hand);
            if (target.getUUID().equals(stack.get(BOUND))) return InteractionResult.PASS;
            if (!(player.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
            ItemStack bound = stack.copyWithCount(1);
            bound.set(BOUND, target.getUUID());
            bound.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            List<Component> lines = new ArrayList<>(lore("soul_pearl").lines());
            lines.add(line("soul_pearl.bound", ChatFormatting.GREEN, target.getDisplayName().getString()));
            bound.set(DataComponents.LORE, new ItemLore(lines));
            player.sendOverlayMessage(Component.translatable("tooltip.mysticalcreatures.soul_pearl.bound", target.getDisplayName()));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.NEUTRAL, 1.0F, 1.0F);
            // de uma pilha, sai uma só já ligada; a da mão de quem cria não se gasta
            if (player.getItemInHand(hand).getCount() == 1) {
                player.setItemInHand(hand, bound);
            } else {
                player.getItemInHand(hand).shrink(1);
                player.getInventory().placeItemBackInInventory(bound, net.minecraft.util.Prediction.SERVER_ONLY);
            }
            return InteractionResult.SUCCESS;
        }

        /** Dentro dela o mascote sara devagar. */
        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
            super.inventoryTick(stack, level, owner, slot);
            if (this.pearl != Pearl.ANCIENT || (owner.tickCount + owner.getId()) % REST != 0 || !holdsPet(stack)) return;
            CustomData.update(DataComponents.BUCKET_ENTITY_DATA, stack, tag -> tag.putFloat("Health", Math.max(tag.getFloatOr("Health", 1.0F), Math.min(tag.getFloatOr("Health", 1.0F) + 1.0F, RESTED))));
            describe(stack);
        }
    }

    private static final class Blade extends Item {
        Blade(Properties properties) {
            super(properties);
        }

        @Override
        public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            super.hurtEnemy(stack, target, attacker);
            if (target.level() instanceof ServerLevel level) corrupt(level, target);
        }
    }
}
