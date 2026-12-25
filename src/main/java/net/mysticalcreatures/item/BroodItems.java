package net.mysticalcreatures.item;

import java.util.List;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.mysticalcreatures.entity.brood.BroodEffects;
import net.mysticalcreatures.entity.brood.CactusSpine;
import net.mysticalcreatures.entity.brood.IceSnowball;
import net.mysticalcreatures.entity.brood.Pollen;

/** O que vem das fênix e das aranhas da fatia 30. */
public final class BroodItems {
    /** De que as fênix gostam. */
    public static Item AMBROSIA;
    public static Item EGGSHELL, CACTUS_SPINE, ICE_SHARD, ICE_SNOWBALL, BOTTLE_OF_SPIDER_POLLEN, CRAB_LEG, COOKED_CRAB;

    private BroodItems() {}

    static void register() {
        BroodEffects.register();
        AMBROSIA = item("ambrosia", Item::new, lore(new Item.Properties().rarity(Rarity.UNCOMMON), "ambrosia"));
        EGGSHELL = item("eggshell", Item::new, new Item.Properties());
        CACTUS_SPINE = item("cactus_spine", Spine::new, new Item.Properties().stacksTo(16).useCooldown(1.0F).dispensed(DispenseBehaviorIds.DEFAULT_PROJECTILE));
        ICE_SHARD = item("ice_shard", Item::new, new Item.Properties());
        ICE_SNOWBALL = item("ice_snowball", Ball::new, new Item.Properties().stacksTo(16).dispensed(DispenseBehaviorIds.DEFAULT_PROJECTILE));
        BOTTLE_OF_SPIDER_POLLEN = item("bottle_of_spider_pollen", PollenBottle::new, lore(new Item.Properties().craftRemainder(Items.GLASS_BOTTLE).stacksTo(16), "bottle_of_spider_pollen"));
        CRAB_LEG = item("crab_leg", Item::new, new Item.Properties().food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.3F).build()));
        COOKED_CRAB = item("cooked_crab", Item::new, new Item.Properties().food(new FoodProperties.Builder().nutrition(7).saturationModifier(0.7F).build()));
    }

    private static Item.Properties lore(Item.Properties properties, String key) {
        return properties.component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("tooltip.mysticalcreatures." + key).withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false)))));
    }

    private static Item item(String id, Function<Item.Properties, Item> factory, Item.Properties properties) {
        return IceItems.register(id, factory, properties);
    }

    /** O espinho sai da mão como uma flecha, e se apanha de volta. */
    private static final class Spine extends Item implements ProjectileItem {
        private static final float POWER = 2.0F;

        Spine(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.6F, 1.5F);
            if (level instanceof ServerLevel server) {
                CactusSpine spine = new CactusSpine(server, player);
                if (player.hasInfiniteMaterials()) spine.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                Projectile.spawnProjectile(spine, server, stack, thrown -> thrown.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, POWER, 1.0F));
            }
            player.awardStat(Stats.ITEM_USED.get(this));
            stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }

        @Override
        public Projectile asProjectile(Level level, Position position, ItemStack stack, Direction direction) {
            return new CactusSpine(level, position.x(), position.y(), position.z());
        }
    }

    private static final class Ball extends Item implements ProjectileItem {
        Ball(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.NEUTRAL, 0.5F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
            if (level instanceof ServerLevel server) Projectile.spawnProjectileFromRotation(IceSnowball::new, server, stack, player, 0.0F, 1.5F, 1.0F);
            player.awardStat(Stats.ITEM_USED.get(this));
            stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }

        @Override
        public Projectile asProjectile(Level level, Position position, ItemStack stack, Direction direction) {
            return new IceSnowball(level, position.x(), position.y(), position.z(), stack);
        }
    }

    /** Derramado num bambu, o pé inteiro engrossa, nó por nó. */
    private static final class PollenBottle extends Item {
        PollenBottle(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            if (!context.getLevel().getBlockState(context.getClickedPos()).is(Blocks.BAMBOO)) return super.useOn(context);
            Player player = context.getPlayer();
            if (context.getLevel() instanceof ServerLevel level) {
                Pollen.feed(level, context.getClickedPos());
                level.playSound(null, context.getClickedPos(), SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
                if (player != null) player.setItemInHand(context.getHand(), ItemUtils.createFilledResult(context.getItemInHand(), player, new ItemStack(Items.GLASS_BOTTLE)));
                else context.getItemInHand().shrink(1);
            }
            return InteractionResult.SUCCESS;
        }
    }
}
