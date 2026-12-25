package net.mysticalcreatures.item;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.ice.Element;
import net.mysticalcreatures.entity.ice.Trophy;
import net.minecraft.world.food.FoodProperties;
import net.mysticalcreatures.entity.ice.ThrownHippogryphEgg;

/** Os itens que as criaturas do Ice and Fire usam, soltam ou pedem (fatias 21 a 23). */
public final class IceItems {
    public static Item DRAGON_STAFF, HIPPOGRYPH_EGG, IRON_HIPPOGRYPH_ARMOR, GOLDEN_HIPPOGRYPH_ARMOR, DIAMOND_HIPPOGRYPH_ARMOR, HIPPOGRYPH_TALON, AMPHITHERE_FEATHER, SHINY_SCALES, HIPPOCAMPUS_FIN;
    public static Item DRAGON_BONE, DRAGON_MEAL, SICKLY_DRAGON_MEAL, DRAGON_FLUTE, DRAGON_HORN;
    /** Por cor, de 0 a 11: os quatro de fogo, os de gelo e os de raio. */
    public static final List<Item> DRAGON_EGGS = new ArrayList<>(), DRAGON_SCALES = new ArrayList<>();
    public static final Map<Element, Item> BLOOD = new EnumMap<>(Element.class), FLESH = new EnumMap<>(Element.class), HEARTS = new EnumMap<>(Element.class), STEWS = new EnumMap<>(Element.class);
    public static final Map<Trophy.Head, Item> SKULLS = new EnumMap<>(Trophy.Head.class);
    /** A idade, em dias, do dragão que tinha a caveira. */
    public static DataComponentType<Integer> DRAGON_AGE;
    /** As peças da armadura de dragão, na ordem do inventário dele. */
    public static final List<String> DRAGON_ARMOR_PIECES = List.of("head", "neck", "body", "tail");
    private static final Map<Item, int[]> DRAGON_ARMOR = new LinkedHashMap<>();
    /** A cor do filhote que está no ovo. */
    public static DataComponentType<Integer> EGG_VARIANT;
    /** As cores do hipogrifo, na ordem das variantes dele. */
    public static final List<String> HIPPOGRYPH_COLORS = List.of("black", "brown", "gray", "chestnut", "creamy", "dark_brown", "white", "dodo");

    /** Todos, na ordem em que aparecem. */
    public static final List<Item> ALL = new ArrayList<>();

    private IceItems() {}

    static <T extends Item> T register(String id, Function<Item.Properties, T> factory, Item.Properties properties) {
        T item = ModItems.register(id, factory, properties);
        ALL.add(item);
        return item;
    }

    private static Item plain(String id) {
        return register(id, Item::new, new Item.Properties());
    }

    static void register() {
        EGG_VARIANT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, MysticalCreatures.id("hippogryph_variant"), DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
        DRAGON_STAFF = register("dragon_staff", Item::new, new Item.Properties().stacksTo(1));
        HIPPOGRYPH_EGG = register("hippogryph_egg", HippogryphEgg::new, new Item.Properties().stacksTo(1).component(EGG_VARIANT, 0));
        IRON_HIPPOGRYPH_ARMOR = register("iron_hippogryph_armor", Item::new, new Item.Properties().stacksTo(1));
        GOLDEN_HIPPOGRYPH_ARMOR = register("golden_hippogryph_armor", Item::new, new Item.Properties().stacksTo(1));
        DIAMOND_HIPPOGRYPH_ARMOR = register("diamond_hippogryph_armor", Item::new, new Item.Properties().stacksTo(1));
        HIPPOGRYPH_TALON = plain("hippogryph_talon");
        AMPHITHERE_FEATHER = plain("amphithere_feather");
        SHINY_SCALES = plain("shiny_scales");
        HIPPOCAMPUS_FIN = plain("hippocampus_fin");
        registerDragons();
        BeastItems.register();
        DreadItems.register();
        MyrmexItems.register();
        SaintItems.register();
        SeaItems.register();
        AlexItems.register();
        SmallItems.register();
        BroodItems.register();
        RiftItems.register();
    }

    private static void registerDragons() {
        DRAGON_AGE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, MysticalCreatures.id("dragon_age"), DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
        for (int i = 0; i < 12; i++) {
            int egg = i;
            DRAGON_EGGS.add(register("dragon_egg_" + Element.eggColor(egg), properties -> new DragonItems.Egg(egg, properties), new Item.Properties().stacksTo(1)));
        }
        for (int egg = 0; egg < 12; egg++) DRAGON_SCALES.add(plain("dragon_scales_" + Element.eggColor(egg)));
        DRAGON_BONE = plain("dragon_bone");
        for (Element element : Element.values()) BLOOD.put(element, plain(element.id + "_dragon_blood"));
        for (Element element : Element.values()) {
            FLESH.put(element, register(element.id + "_dragon_flesh", properties -> new DragonItems.Flesh(element, properties), new Item.Properties().food(new FoodProperties(8, 0.8F, false))));
        }
        for (Element element : Element.values()) HEARTS.put(element, plain(element.id + "_dragon_heart"));
        for (Trophy.Head head : Trophy.Head.values()) {
            Item.Properties properties = new Item.Properties().stacksTo(head.isDragon() ? 1 : 64);
            SKULLS.put(head, register(head.name().toLowerCase(Locale.ROOT) + "_skull", p -> new DragonItems.Skull(head, p), head.isDragon() ? properties.component(DRAGON_AGE, 75) : properties));
        }
        DRAGON_MEAL = plain("dragon_meal");
        SICKLY_DRAGON_MEAL = plain("sickly_dragon_meal");
        STEWS.put(Element.FIRE, plain("fire_stew"));
        STEWS.put(Element.ICE, plain("frost_stew"));
        STEWS.put(Element.LIGHTNING, plain("lightning_stew"));
        DRAGON_FLUTE = register("dragon_flute", DragonItems.Flute::new, new Item.Properties().stacksTo(1));
        DRAGON_HORN = register("dragon_horn", DragonItems.Horn::new, new Item.Properties().stacksTo(1));
        String[] metals = {"iron", "copper", "golden", "diamond"};
        int[] tiers = {1, 7, 2, 3};
        for (int metal = 0; metal < metals.length; metal++) {
            for (int piece = 0; piece < 4; piece++) {
                DRAGON_ARMOR.put(register(metals[metal] + "_dragon_armor_" + DRAGON_ARMOR_PIECES.get(piece), Item::new, new Item.Properties().stacksTo(1)), new int[] {piece, tiers[metal]});
            }
        }
    }

    /** Que peça da armadura de dragão é esta: 0 a 3, ou -1 se não é nenhuma. */
    public static int dragonArmorPiece(ItemStack stack) {
        int[] armor = DRAGON_ARMOR.get(stack.getItem());
        return armor == null ? -1 : armor[0];
    }

    /** O metal dela, no número da textura; 0 = nenhum. */
    public static int dragonArmorTier(ItemStack stack) {
        int[] armor = DRAGON_ARMOR.get(stack.getItem());
        return armor == null ? 0 : armor[1];
    }

    /** A caveira de um dragão de tantos dias. */
    public static ItemStack skull(Element element, int days) {
        ItemStack stack = new ItemStack(SKULLS.get(Trophy.Head.values()[element.ordinal()]));
        stack.set(DRAGON_AGE, days);
        return stack;
    }

    public static ItemStack hippogryphEgg(int variant) {
        ItemStack stack = new ItemStack(HIPPOGRYPH_EGG);
        stack.set(EGG_VARIANT, variant);
        return stack;
    }

    /** Arremessado, solta um filhote da cor dele, já manso. */
    public static class HippogryphEgg extends Item implements ProjectileItem {
        public HippogryphEgg(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EGG_THROW, SoundSource.PLAYERS, 0.5F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
            if (level instanceof ServerLevel server) Projectile.spawnProjectileFromRotation(ThrownHippogryphEgg::new, server, stack, player, 0.0F, 1.5F, 1.0F);
            player.awardStat(Stats.ITEM_USED.get(this));
            stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }

        @Override
        public Projectile asProjectile(Level level, Position position, ItemStack stack, Direction direction) {
            return new ThrownHippogryphEgg(level, position.x(), position.y(), position.z(), stack);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
            int variant = Math.clamp(stack.getOrDefault(EGG_VARIANT, 0), 0, HIPPOGRYPH_COLORS.size() - 1);
            lines.accept(Component.translatable("tooltip.mysticalcreatures.hippogryph." + HIPPOGRYPH_COLORS.get(variant)).withStyle(ChatFormatting.GRAY));
        }
    }
}
