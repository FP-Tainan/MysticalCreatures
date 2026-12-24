package net.mysticalcreatures.item;

import java.util.List;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.ice.DreadSkull;

/** O que os mortos do pavor largam: os cacos, as espadas, os cajados e a chave que acorda a rainha. */
public final class DreadItems {
    public static final TagKey<Item> REPAIR = TagKey.create(Registries.ITEM, MysticalCreatures.id("repairs_dread"));
    public static Item SHARD, SWORD, KNIGHT_SWORD, QUEEN_SWORD, LICH_STAFF, QUEEN_STAFF, KEY;

    private DreadItems() {}

    static void register() {
        ToolMaterial dread = new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 600, 6.0F, 3.0F, 12, REPAIR);
        ToolMaterial queen = new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1800, 8.0F, 5.0F, 18, REPAIR);
        SHARD = item("dread_shard", Item::new, new Item.Properties());
        SWORD = item("dread_sword", Item::new, new Item.Properties().sword(dread, 3.0F, -2.4F));
        KNIGHT_SWORD = item("dread_knight_sword", Item::new, new Item.Properties().sword(dread, 5.0F, -2.6F));
        QUEEN_SWORD = item("dread_queen_sword", QueenSword::new, lore(new Item.Properties().sword(queen, 5.0F, -2.4F).rarity(Rarity.EPIC), "dread_queen_sword"));
        LICH_STAFF = item("lich_staff", properties -> new Staff(1, 30, properties), lore(new Item.Properties().durability(100).repairable(REPAIR), "lich_staff"));
        QUEEN_STAFF = item("dread_queen_staff", properties -> new Staff(3, 40, properties), lore(new Item.Properties().durability(400).repairable(REPAIR).rarity(Rarity.EPIC), "dread_queen_staff"));
        KEY = item("dread_key", Item::new, lore(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON), "dread_key"));
    }

    private static Item item(String id, Function<Item.Properties, Item> factory, Item.Properties properties) {
        return IceItems.register(id, factory, properties);
    }

    private static Item.Properties lore(Item.Properties properties, String key) {
        return properties.component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("tooltip.mysticalcreatures." + key).withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false)))));
    }

    /** Cada golpe gela quem o leva. */
    private static final class QueenSword extends Item {
        QueenSword(Properties properties) {
            super(properties);
        }

        @Override
        public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            super.hurtEnemy(stack, target, attacker);
            chill(target, 140, 60);
        }
    }

    /** O frio do pavor: gela, até o limite em que começa a ferir, e atrasa o passo. */
    public static void chill(LivingEntity target, int cold, int slow) {
        if (target.canFreeze()) target.setTicksFrozen(Math.min(target.getTicksFrozen() + cold, target.getTicksRequiredToFreeze() + 100));
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, slow, 1));
    }

    /** Solta caveiras, que acham sozinhas o monstro mais perto. */
    private static final class Staff extends Item {
        private final int skulls, rest;

        Staff(int skulls, int rest, Properties properties) {
            super(properties);
            this.skulls = skulls;
            this.rest = rest;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level instanceof ServerLevel server) {
                for (int i = 0; i < this.skulls; i++) {
                    float yaw = player.getYRot() + (i - (this.skulls - 1) / 2.0F) * 20.0F;
                    Vec3 way = Vec3.directionFromRotation(Math.clamp(player.getXRot(), -89.0F, 89.0F), yaw);
                    DreadSkull.shoot(server, player, player.getEyePosition().add(way.scale(0.8)).add(0.0, -0.25, 0.0), way);
                }
                stack.hurtAndBreak(1, player, hand);
            }
            player.playSound(SoundEvents.SOUL_ESCAPE.value(), 1.0F, 0.8F);
            player.getCooldowns().addCooldown(stack, this.rest);
            player.awardStat(Stats.ITEM_USED.get(this));
            return InteractionResult.SUCCESS;
        }
    }
}
