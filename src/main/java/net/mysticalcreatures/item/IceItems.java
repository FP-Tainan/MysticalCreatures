package net.mysticalcreatures.item;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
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
import net.mysticalcreatures.entity.ice.ThrownHippogryphEgg;

/** Os itens que as criaturas do Ice and Fire usam, soltam ou pedem (fatias 21 a 23). */
public final class IceItems {
    public static Item DRAGON_STAFF, HIPPOGRYPH_EGG, IRON_HIPPOGRYPH_ARMOR, GOLDEN_HIPPOGRYPH_ARMOR, DIAMOND_HIPPOGRYPH_ARMOR, HIPPOGRYPH_TALON, AMPHITHERE_FEATHER, SHINY_SCALES, HIPPOCAMPUS_FIN;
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
