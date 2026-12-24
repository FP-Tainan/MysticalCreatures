package net.mysticalcreatures.item;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.MyrmexBlocks;
import net.mysticalcreatures.entity.ice.Hive;
import net.mysticalcreatures.entity.ice.Hives;
import net.mysticalcreatures.entity.ice.MyrmexEgg;
import net.mysticalcreatures.entity.ice.MyrmexSwarmer;

/** O que vem dos myrmex: a resina, que é o dinheiro deles, a quitina, o ferrão, os ovos, o cajado da colônia e o enxame. */
public final class MyrmexItems {
    public static final TagKey<Item> RESIN_TAG = TagKey.create(Registries.ITEM, MysticalCreatures.id("myrmex_resin"));
    /** Na ordem das raças. */
    public static final List<Item> RESIN = new ArrayList<>(), CHITIN = new ArrayList<>(), EGGS = new ArrayList<>(), STAFFS = new ArrayList<>(), SWARMS = new ArrayList<>();
    public static Item STINGER;
    /** De que casta é o ovo. */
    public static DataComponentType<Integer> CASTE;

    private MyrmexItems() {}

    static void register() {
        CASTE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, MysticalCreatures.id("myrmex_caste"),
                DataComponentType.<Integer>builder().persistent(Codec.intRange(0, MyrmexEgg.Caste.values().length - 1)).networkSynchronized(ByteBufCodecs.VAR_INT).build());
        STINGER = item("myrmex_stinger", Item::new, new Item.Properties());
        for (int i = 0; i < MyrmexBlocks.BREEDS.size(); i++) {
            String name = "myrmex_" + MyrmexBlocks.BREEDS.get(i) + "_";
            boolean jungle = i == 1;
            RESIN.add(item(name + "resin", Item::new, new Item.Properties()));
            CHITIN.add(item(name + "chitin", Item::new, new Item.Properties()));
            EGGS.add(item(name + "egg", properties -> new Egg(jungle, properties), new Item.Properties().stacksTo(1).component(CASTE, 0)));
            STAFFS.add(item(name + "staff", Staff::new, lore(new Item.Properties().stacksTo(1), "myrmex_staff")));
            SWARMS.add(item(name + "swarm", properties -> new Swarm(jungle, properties), lore(new Item.Properties().stacksTo(16), "myrmex_swarm")));
        }
    }

    private static Item item(String id, Function<Item.Properties, Item> factory, Item.Properties properties) {
        return IceItems.register(id, factory, properties);
    }

    private static Item.Properties lore(Item.Properties properties, String key) {
        return properties.component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("tooltip.mysticalcreatures." + key).withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false)))));
    }

    public static ItemStack egg(boolean jungle, MyrmexEgg.Caste caste) {
        ItemStack egg = new ItemStack(EGGS.get(jungle ? 1 : 0));
        egg.set(CASTE, caste.ordinal());
        return egg;
    }

    /** Posto no chão, longe do céu aberto, choca. */
    private static final class Egg extends Item {
        private final boolean jungle;

        Egg(boolean jungle, Properties properties) {
            super(properties);
            this.jungle = jungle;
        }

        private static MyrmexEgg.Caste caste(ItemStack stack) {
            return MyrmexEgg.Caste.of(stack.getOrDefault(CASTE, 0));
        }

        @Override
        public Component getName(ItemStack stack) {
            return Component.translatable("item.mysticalcreatures.myrmex_egg.caste", super.getName(stack), Component.translatable("myrmex.mysticalcreatures." + caste(stack).name().toLowerCase(Locale.ROOT)));
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
            if (!context.getLevel().getBlockState(pos).getCollisionShape(context.getLevel(), pos).isEmpty()) return InteractionResult.FAIL;
            if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
            MyrmexEgg.lay(level, Vec3.atBottomCenterOf(pos), caste(context.getItemInHand()), this.jungle, null, context.getPlayer());
            level.playSound(null, pos, SoundEvents.TURTLE_LAY_EGG, net.minecraft.sounds.SoundSource.NEUTRAL, 1.0F, 0.7F);
            if (context.getPlayer() == null || !context.getPlayer().hasInfiniteMaterials()) context.getItemInHand().shrink(1);
            return InteractionResult.SUCCESS;
        }
    }

    /** Conta como anda a colônia mais perto; agachado, quem a colônia obedece manda a rainha parar ou voltar a pôr. */
    public static final class Staff extends Item {
        private static final double RANGE = 64.0;

        Staff(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
            Hive hive = Hives.of(server).nearest(player.blockPosition(), RANGE);
            if (hive == null) {
                player.sendOverlayMessage(say("none"));
                return InteractionResult.SUCCESS;
            }
            if (player.isSecondaryUseActive()) {
                if (!hive.trusts(player, Hive.KEEPER)) player.sendOverlayMessage(say("no_trust", hive.regard(player.getUUID()), Hive.KEEPER));
                else {
                    hive.setBreeds(!hive.breeds());
                    player.sendOverlayMessage(say(hive.breeds() ? "breeds" : "rests"));
                    level.playSound(null, player.blockPosition(), SoundEvents.SLIME_SQUISH, player.getSoundSource(), 1.0F, hive.breeds() ? 1.2F : 0.7F);
                }
                return InteractionResult.SUCCESS;
            }
            BlockPos hall = hive.nest().center();
            player.sendSystemMessage(say("report", hive.size(), hive.limit(), hive.regard(player.getUUID()), say(hive.breeds() ? "breeds" : "rests")));
            player.sendSystemMessage(say("hall", hall.getX(), hall.getY(), hall.getZ()));
            player.awardStat(Stats.ITEM_USED.get(this));
            return InteractionResult.SUCCESS;
        }

        private static Component say(String key, Object... with) {
            return Component.translatable("message.mysticalcreatures.myrmex.staff." + key, with);
        }
    }

    /** Solta cinco voadoras, que brigam por quem as soltou. */
    private static final class Swarm extends Item {
        private final boolean jungle;

        Swarm(boolean jungle, Properties properties) {
            super(properties);
            this.jungle = jungle;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level instanceof ServerLevel server) {
                for (int i = 0; i < 5; i++) {
                    if (!(Kind.byId("myrmex_swarmer").type().create(server, EntitySpawnReason.MOB_SUMMONED) instanceof MyrmexSwarmer one)) break;
                    double angle = Math.PI * 2.0 * i / 5.0;
                    one.setVariant(this.jungle ? 1 : 0);
                    one.setSummoner(player);
                    one.snapTo(player.getX() + Math.cos(angle), player.getY() + 1.6, player.getZ() + Math.sin(angle), player.getYRot(), 0.0F);
                    server.addFreshEntity(one);
                }
                level.playSound(null, player.blockPosition(), SoundEvents.BEEHIVE_EXIT, player.getSoundSource(), 1.2F, 0.7F);
            }
            player.getCooldowns().addCooldown(player.getItemInHand(hand), 40);
            player.awardStat(Stats.ITEM_USED.get(this));
            player.getItemInHand(hand).consume(1, player);
            return InteractionResult.SUCCESS;
        }
    }
}
