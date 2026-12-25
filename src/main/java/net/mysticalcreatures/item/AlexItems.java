package net.mysticalcreatures.item;

import java.util.List;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.alex.AlexShot;
import net.mysticalcreatures.entity.alex.VoidPortal;
import net.mysticalcreatures.entity.alex.VoidWorm;

/** O que vem das criaturas do Alex's Mobs: os despojos, os arreios do laviatã, as armas de sangue, o talhador e a isca do verme. */
public final class AlexItems {
    public static Item BONE_SERPENT_TOOTH, FARSEER_ARM, SOUL_HEART, STRADDLITE, STRADDLE_SADDLE, STRADDLE_HELMET, MOSQUITO_PROBOSCIS, BLOOD_SAC, HEMOLYMPH_SAC, WARPED_MUSCLE, MOSQUITO_LARVA, WARPED_MIXTURE, BLOOD_SPRAYER, HEMOLYMPH_BLASTER, VOID_WORM_EYE, VOID_WORM_MANDIBLE, MYSTERIOUS_WORM, DIMENSIONAL_CARVER, STRADPOLE_BUCKET;

    private AlexItems() {}

    static void register() {
        BONE_SERPENT_TOOTH = item("bone_serpent_tooth", Item::new, new Item.Properties().fireResistant());
        FARSEER_ARM = item("farseer_arm", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
        SOUL_HEART = item("soul_heart", Item::new, new Item.Properties());
        STRADDLITE = item("straddlite", Item::new, new Item.Properties().fireResistant());
        STRADDLE_SADDLE = item("straddle_saddle", Item::new, lore(new Item.Properties().stacksTo(1).fireResistant(), "straddle_saddle"));
        STRADDLE_HELMET = item("straddle_helmet", Item::new, lore(new Item.Properties().stacksTo(1).fireResistant(), "straddle_helmet"));
        MOSQUITO_PROBOSCIS = item("mosquito_proboscis", Item::new, new Item.Properties());
        BLOOD_SAC = item("blood_sac", Item::new, new Item.Properties());
        HEMOLYMPH_SAC = item("hemolymph_sac", Item::new, new Item.Properties());
        WARPED_MUSCLE = item("warped_muscle", Item::new, new Item.Properties());
        MOSQUITO_LARVA = item("mosquito_larva", Item::new, new Item.Properties());
        WARPED_MIXTURE = item("warped_mixture", Item::new, lore(new Item.Properties().stacksTo(1).craftRemainder(Items.GLASS_BOTTLE).usingConvertsTo(Items.GLASS_BOTTLE), "warped_mixture"));
        BLOOD_SPRAYER = item("blood_sprayer", properties -> new Sprayer(properties, AlexShot.Flavor.BLOOD, 0.9, 6), lore(new Item.Properties().durability(100).rarity(Rarity.UNCOMMON), "blood_sprayer"));
        HEMOLYMPH_BLASTER = item("hemolymph_blaster", properties -> new Sprayer(properties, AlexShot.Flavor.HEMOLYMPH, 1.5, 10), lore(new Item.Properties().durability(150).rarity(Rarity.RARE), "hemolymph_blaster"));
        VOID_WORM_EYE = item("void_worm_eye", Item::new, new Item.Properties().rarity(Rarity.RARE).fireResistant());
        VOID_WORM_MANDIBLE = item("void_worm_mandible", Item::new, new Item.Properties().fireResistant());
        MYSTERIOUS_WORM = item("mysterious_worm", Item::new, lore(new Item.Properties().stacksTo(1).rarity(Rarity.RARE), "mysterious_worm"));
        DIMENSIONAL_CARVER = item("dimensional_carver", Carver::new, lore(new Item.Properties().durability(20).rarity(Rarity.EPIC).fireResistant(), "dimensional_carver"));
    }

    /** O balde precisa do bicho já registrado; os outros itens vêm antes dos bichos. */
    public static void registerBucket() {
        STRADPOLE_BUCKET = item("stradpole_bucket", properties -> new MobBucketItem(Kind.byId("stradpole").type(), Fluids.LAVA, SoundEvents.BUCKET_EMPTY_LAVA, properties),
                new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET).component(DataComponents.BUCKET_ENTITY_DATA, CustomData.EMPTY));
    }

    private static Item.Properties lore(Item.Properties properties, String key) {
        return properties.component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("tooltip.mysticalcreatures." + key).withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false)))));
    }

    private static Item item(String id, Function<Item.Properties, Item> factory, Item.Properties properties) {
        return IceItems.register(id, factory, properties);
    }

    /** No End, a isca que cai no vazio acorda o verme. */
    public static void watchTheVoid(ServerLevel level) {
        if (level.dimension() != Level.END || level.getGameTime() % 5 != 0) return;
        for (ItemEntity item : level.getEntities(EntityTypes.ITEM, item -> item.isAlive() && isBait(level, item))) lure(level, item);
    }

    /** A isca já caiu abaixo do mundo. */
    public static boolean isBait(ServerLevel level, ItemEntity item) {
        return item.getItem().is(MYSTERIOUS_WORM) && item.getY() < level.getMinY() - 10.0;
    }

    /** O verme sobe de onde a isca caiu. */
    public static void lure(ServerLevel level, ItemEntity item) {
        Vec3 at = new Vec3(item.getX(), level.getMinY() - 4.0, item.getZ());
        item.discard();
        VoidWorm.summon(level, at);
    }

    /** Atira o sangue guardado; vazia, não quebra: enche de novo com uma bolsa do inventário. */
    private static final class Sprayer extends Item {
        private final AlexShot.Flavor flavor;
        private final double speed;
        private final int rest;

        Sprayer(Properties properties, AlexShot.Flavor flavor, double speed, int rest) {
            super(properties);
            this.flavor = flavor;
            this.speed = speed;
            this.rest = rest;
        }

        private Item sac() {
            return this.flavor == AlexShot.Flavor.BLOOD ? BLOOD_SAC : HEMOLYMPH_SAC;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.nextDamageWillBreak()) return this.refill(level, player, stack);
            if (level instanceof ServerLevel server) {
                Vec3 way = player.getViewVector(1.0F);
                AlexShot.shoot(server, this.flavor, player, player.getEyePosition().add(way.scale(0.6)).subtract(0.0, 0.15, 0.0), way, this.speed, null);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LLAMA_SPIT, SoundSource.PLAYERS, 0.8F, this.flavor == AlexShot.Flavor.BLOOD ? 1.3F : 0.8F);
                stack.hurtAndBreak(1, player, hand);
            }
            player.getCooldowns().addCooldown(stack, this.rest);
            return InteractionResult.SUCCESS;
        }

        private InteractionResult refill(Level level, Player player, ItemStack stack) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack sac = player.getInventory().getItem(i);
                if (!sac.is(this.sac())) continue;
                if (!level.isClientSide()) {
                    sac.consume(1, player);
                    stack.setDamageValue(0);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1.0F, 0.8F);
                }
                player.getCooldowns().addCooldown(stack, 20);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.FAIL;
        }
    }

    /** Depois de cinco segundos talhando o ar, abre um rasgo que leva ao lugar onde o jogador renasce. */
    private static final class Carver extends Item {
        private static final int CARVES = 100, REST = 200, LIFE = 600;

        Carver(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity user) {
            return CARVES;
        }

        @Override
        public ItemUseAnimation getUseAnimation(ItemStack stack) {
            return ItemUseAnimation.BRUSH;
        }

        @Override
        public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
            if (left % 10 != 0 || level.isClientSide()) return;
            level.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8F, 0.6F + 0.8F * (CARVES - left) / CARVES);
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
            if (!(user instanceof ServerPlayer player) || !(level instanceof ServerLevel server)) return stack;
            TeleportTransition home = player.findRespawnPositionAndUseSpawnBlock(true, TeleportTransition.DO_NOTHING);
            Vec3 way = Vec3.directionFromRotation(0.0F, player.getYRot());
            VoidPortal portal = VoidPortal.open(server, player.position().add(way.scale(2.5)).add(0.0, 1.5, 0.0), Direction.getApproximateNearest(way.scale(-1.0)), LIFE);
            portal.leadTo(home.newLevel().dimension(), home.position());
            player.getCooldowns().addCooldown(stack, REST);
            stack.hurtAndBreak(1, player, player.getUsedItemHand());
            return stack;
        }
    }
}
