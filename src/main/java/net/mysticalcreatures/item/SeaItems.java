package net.mysticalcreatures.item;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.ChatFormatting;

import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;

/** O que vem do mar: os despojos das criaturas dele, as pérolas, a presa do alfa, a concha de eco e os baldes. */
public final class SeaItems {
    public static Item SEA_TOOTH, SEA_SCALE, RAW_FISH_MEAT, COOKED_FISH_MEAT, SEA_PEARL, BLACK_PEARL, SEA_SHELL, REAVER_FIN, IONIC_SCALE, NATURAL_TOXIN, SONAR_ORGAN, COLOSSOTEUS_FOSSIL, ALPHA_REAVERFISH_SKULL, ALPHA_FANG, ECHO_SHELL;
    /** O balde de cada criatura que cabe num. */
    public static final Map<String, Item> BUCKETS = new LinkedHashMap<>();

    private SeaItems() {}

    static void register() {
        SEA_TOOTH = item("sea_tooth", Item::new, new Item.Properties());
        SEA_SCALE = item("sea_scale", Item::new, new Item.Properties());
        RAW_FISH_MEAT = item("raw_fish_meat", Item::new, food(2, 0.3F));
        COOKED_FISH_MEAT = item("cooked_fish_meat", Item::new, food(6, 0.8F));
        SEA_PEARL = item("sea_pearl", Item::new, new Item.Properties());
        BLACK_PEARL = item("black_pearl", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
        SEA_SHELL = item("sea_shell", Item::new, new Item.Properties());
        REAVER_FIN = item("reaver_fin", Item::new, new Item.Properties());
        IONIC_SCALE = item("ionic_scale", Item::new, new Item.Properties());
        NATURAL_TOXIN = item("natural_toxin", Item::new, new Item.Properties());
        SONAR_ORGAN = item("sonar_organ", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
        COLOSSOTEUS_FOSSIL = item("colossoteus_fossil", Item::new, new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
        ALPHA_REAVERFISH_SKULL = item("alpha_reaverfish_skull", Item::new, new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
        ToolMaterial fang = new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 520, 6.0F, 4.0F, 22, TagKey.create(Registries.ITEM, MysticalCreatures.id("alpha_fang_repair")));
        ALPHA_FANG = item("alpha_fang", Fang::new, lore(new Item.Properties().sword(fang, 4.0F, -2.4F).rarity(Rarity.RARE), "alpha_fang"));
        ECHO_SHELL = item("echo_shell", EchoShell::new, lore(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON), "echo_shell"));
    }

    /** Os baldes precisam do bicho já registrado; os outros itens vêm antes dos bichos. */
    public static void registerBuckets() {
        for (String id : List.of("octus", "sea_sludge", "vertebrat", "zapfin")) {
            BUCKETS.put(id, item("bucket_of_" + id, properties -> new MobBucketItem(Kind.byId(id).type(), Fluids.WATER, SoundEvents.BUCKET_EMPTY_FISH, properties),
                    new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET).component(DataComponents.BUCKET_ENTITY_DATA, CustomData.EMPTY)));
        }
    }

    private static Item.Properties lore(Item.Properties properties, String key) {
        return properties.component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("tooltip.mysticalcreatures." + key).withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false)))));
    }

    private static Item.Properties food(int nutrition, float saturation) {
        return new Item.Properties().food(new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build());
    }

    private static Item item(String id, Function<Item.Properties, Item> factory, Item.Properties properties) {
        return IceItems.register(id, factory, properties);
    }

    /** Cada golpe devolve um pouco de vida a quem a empunha. */
    private static final class Fang extends Item {
        private static final float DRAIN = 2.0F;

        Fang(Properties properties) {
            super(properties);
        }

        @Override
        public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            super.postHurtEnemy(stack, target, attacker);
            attacker.heal(DRAIN);
        }
    }

    /** Dentro d'água, o eco dela mostra por alguns segundos as criaturas do mar em volta. */
    private static final class EchoShell extends Item {
        private static final double REACH = 60.0;
        private static final int SHOWS = 80, REST = 100;

        EchoShell(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!player.isInWater()) return InteractionResult.PASS;
            if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
            SoundEvent echo = MysticalCreatures.sound("sea.echo_shell");
            if (echo != null) level.playSound(null, player.getX(), player.getY(), player.getZ(), echo, player.getSoundSource(), 2.0F, 1.0F);
            for (Creature creature : server.getEntitiesOfClass(Creature.class, player.getBoundingBox().inflate(REACH), other -> other.isAlive() && other.is(EntityTypeTags.AQUATIC))) creature.addEffect(new MobEffectInstance(MobEffects.GLOWING, SHOWS, 0, false, false), player);
            player.getCooldowns().addCooldown(player.getItemInHand(hand), REST);
            return InteractionResult.SUCCESS;
        }
    }
}
