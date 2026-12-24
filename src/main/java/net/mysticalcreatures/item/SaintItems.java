package net.mysticalcreatures.item;

import java.util.function.Function;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.saint.Mossback;

/** O que vem das criaturas do Saint's Dragons: os despojos do Raevyx e do Ignivorus, o moop no balde e no prato, e o Mossback na mão. */
public final class SaintItems {
    /** Do que o Mossback gosta. */
    public static final TagKey<Item> MOSSBACK_FOOD = TagKey.create(Registries.ITEM, MysticalCreatures.id("food_mossback"));
    /** Os ovos dos dragões. */
    public static final TagKey<Item> EGGS = TagKey.create(Registries.ITEM, MysticalCreatures.id("saint_eggs"));
    private static final String BABY = "Baby";
    public static Item RAEVYX_WINGTALON, RAEVYX_WING_HIDE, IGNIVORUS_WING_HIDE, IGNIVORUS_TOOTH, IGNIVORUS_HEART, RAW_MOOP, COOKED_MOOP, BUCKET_OF_MOOP, RAW_MOSSBACK, COOKED_MOSSBACK, MOSSBACK;

    private SaintItems() {}

    static void register() {
        RAEVYX_WINGTALON = item("raevyx_wingtalon", Item::new, new Item.Properties());
        RAEVYX_WING_HIDE = item("raevyx_wing_hide", Item::new, new Item.Properties());
        IGNIVORUS_WING_HIDE = item("ignivorus_wing_hide", Item::new, new Item.Properties().fireResistant());
        IGNIVORUS_TOOTH = item("ignivorus_tooth", Item::new, new Item.Properties().fireResistant());
        IGNIVORUS_HEART = item("ignivorus_heart", Item::new, new Item.Properties().fireResistant().stacksTo(16));
        RAW_MOOP = item("raw_moop", Item::new, food(2, 0.1F));
        COOKED_MOOP = item("cooked_moop", Item::new, food(5, 0.6F));
        RAW_MOSSBACK = item("raw_mossback", Item::new, food(2, 0.3F));
        COOKED_MOSSBACK = item("cooked_mossback", Item::new, food(6, 0.6F));
        MOSSBACK = item("mossback", Thrown::new, new Item.Properties().stacksTo(16));
    }

    /** O balde precisa do bicho já registrado; os outros itens vêm antes dos bichos. */
    public static void registerBucket() {
        BUCKET_OF_MOOP = item("bucket_of_moop", properties -> new MobBucketItem(Kind.byId("moop").type(), Fluids.WATER, SoundEvents.BUCKET_EMPTY_FISH, properties),
                new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET).component(DataComponents.BUCKET_ENTITY_DATA, CustomData.EMPTY));
    }

    private static Item.Properties food(int nutrition, float saturation) {
        return new Item.Properties().food(new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build());
    }

    private static Item item(String id, Function<Item.Properties, Item> factory, Item.Properties properties) {
        return IceItems.register(id, factory, properties);
    }

    /** O Mossback na mão de quem o pegou; o filhote continua filhote. */
    public static ItemStack holding(Mossback mossback) {
        ItemStack stack = new ItemStack(MOSSBACK);
        if (mossback.isBaby()) CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(BABY, true));
        if (mossback.hasCustomName()) stack.set(DataComponents.CUSTOM_NAME, mossback.getCustomName());
        return stack;
    }

    /** Atirado, volta a ser bicho no ar. */
    private static final class Thrown extends Item {
        Thrown(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
            if (!(Kind.byId("mossback").type().create(server, EntitySpawnReason.BUCKET) instanceof Mossback mossback)) return InteractionResult.FAIL;
            Vec3 way = player.getLookAngle(), from = player.getEyePosition().add(way.scale(0.65));
            if (stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBooleanOr(BABY, false)) mossback.setAge(-Mossback.CHILDHOOD);
            if (stack.has(DataComponents.CUSTOM_NAME)) mossback.setCustomName(stack.get(DataComponents.CUSTOM_NAME));
            mossback.snapTo(from.x, from.y - 0.25, from.z, player.getYRot(), 0.0F);
            mossback.setPersistenceRequired();
            mossback.fling(way);
            server.addFreshEntity(mossback);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, player.getSoundSource(), 0.6F, 0.85F + level.getRandom().nextFloat() * 0.25F);
            player.awardStat(Stats.ITEM_USED.get(this));
            stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }
    }
}
