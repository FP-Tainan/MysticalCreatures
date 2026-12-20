package net.mysticalcreatures.item;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;

/**
 * Os itens da taverna e da caravana goblin (Goblins Tyranny, fatia 12): a caneca (bebida que disfarça e fortalece e
 * que, num bloco, empilha as canecas), as bebidas ardente e mortal, a bola de cura do droblin (só desenho), o item
 * que põe o droblin e o chapéu de cogumelo do mercador. Os números são os do original.
 */
public final class TavernItems {
    public static Item MUG, BLAZING_LIQUOR, DEADLY_LIQUOR, HEALING_BALL, DROBLIN_ITEM, MUSHROOM_HAT;

    /** As quatro pilhas de canecas, na ordem. */
    private static final String[] MUGS = {"mugs", "mugs_2", "mugs_3", "mugs_4"};

    private TavernItems() {}

    public static void register() {
        // a caneca: sempre se bebe (1,5 s); Disfarce goblin, Náusea, Força II e Resistência II por 20 s
        MUG = ModItems.register("mug", p -> new Mug(p, drinker -> {
            drinker.addEffect(new MobEffectInstance(GoblinItems.DISGUISE, 400, 0));
            drinker.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 400, 0));
            drinker.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 400, 1));
            drinker.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 400, 1));
        }), drink(true, 1.5F).stacksTo(16).rarity(Rarity.UNCOMMON));
        // as bebidas só se bebem com fome, como no original: a ardente põe fogo por 4 s; a mortal, Veneno por 4 s
        BLAZING_LIQUOR = ModItems.register("blazing_liquor", p -> new Drink(p, drinker -> drinker.igniteForSeconds(4.0F)),
                drink(false, 1.6F).stacksTo(16).rarity(Rarity.UNCOMMON).fireResistant());
        DEADLY_LIQUOR = ModItems.register("deadly_liquor", p -> new Drink(p, drinker -> drinker.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0))),
                drink(false, 1.6F).stacksTo(16).rarity(Rarity.UNCOMMON));
        // a bola de cura: o desenho do tiro do droblin e, como no original, um item brilhante sem uso que sai de alguns baús
        HEALING_BALL = ModItems.register("healing_ball", Item::new, new Item.Properties().component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));
        DROBLIN_ITEM = ModItems.register("droblin_item", DroblinItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
        // o chapéu do mercador: defesa 2, encantabilidade 9, não gasta; na cabeça, Super Pulo II
        MUSHROOM_HAT = ModItems.register("mushroom_hat", MushroomHat::new, ModItems.armor(ArmorType.HELMET, 1, 2, 9, 0.0F, 0.0F,
                SoundEvents.ARMOR_EQUIP_LEATHER, ResourceKey.create(EquipmentAssets.ROOT_ID, MysticalCreatures.id("mushroom_hat")))
                .component(DataComponents.UNBREAKABLE, Unit.INSTANCE));
    }

    private static Item.Properties drink(boolean always, float seconds) {
        FoodProperties.Builder food = new FoodProperties.Builder().nutrition(0).saturationModifier(0.0F);
        if (always) food.alwaysEdible();
        return new Item.Properties().food(food.build(), Consumables.defaultDrink().consumeSeconds(seconds).build());
    }

    /** Bebida com efeito depois do gole. */
    static class Drink extends Item {
        private final Consumer<LivingEntity> effect;

        Drink(Item.Properties properties, Consumer<LivingEntity> effect) {
            super(properties);
            this.effect = effect;
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
            ItemStack result = super.finishUsingItem(stack, level, entity);
            if (!level.isClientSide()) this.effect.accept(entity);
            return result;
        }
    }

    /**
     * A caneca num bloco não se bebe: numa pilha de 1 a 3 canecas, junta mais uma; em outro bloco, põe uma caneca do
     * lado clicado, se estiver livre.
     */
    static final class Mug extends Drink {
        Mug(Item.Properties properties, Consumer<LivingEntity> effect) {
            super(properties, effect);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel();
            BlockPos pos = context.getClickedPos();
            BlockState state = level.getBlockState(pos);
            int stage = stage(state.getBlock());
            BlockPos target = null;
            BlockState placed = null;
            if (stage >= 0 && stage < MUGS.length - 1) {
                target = pos;
                placed = copyFacing(state, mugs(stage + 1).defaultBlockState());
            } else {
                BlockPos side = pos.relative(context.getClickedFace());
                if (level.isEmptyBlock(side)) {
                    target = side;
                    placed = mugs(0).defaultBlockState();
                    if (placed.hasProperty(HorizontalDirectionalBlock.FACING)) {
                        placed = placed.setValue(HorizontalDirectionalBlock.FACING, context.getHorizontalDirection().getOpposite());
                    }
                }
            }
            if (target == null) return InteractionResult.SUCCESS;
            if (!level.isClientSide()) {
                level.setBlockAndUpdate(target, placed);
                BlockPos at = target;
                SoundEvents.WOOD.placeSound().ifPresent(sound -> level.playSound(null, at, sound, SoundSource.NEUTRAL, 1.0F, 1.0F));
                context.getItemInHand().consume(1, context.getPlayer());
            }
            return InteractionResult.SUCCESS;
        }

        private static Block mugs(int stage) {
            return BuiltInRegistries.BLOCK.getValue(MysticalCreatures.id(MUGS[stage]));
        }

        /** Quantas canecas a pilha tem, menos 1 (-1 se não é pilha de canecas). */
        static int stage(Block block) {
            for (int i = 0; i < MUGS.length; i++) if (block == mugs(i)) return i;
            return -1;
        }

        private static BlockState copyFacing(BlockState from, BlockState to) {
            return from.hasProperty(HorizontalDirectionalBlock.FACING) && to.hasProperty(HorizontalDirectionalBlock.FACING)
                    ? to.setValue(HorizontalDirectionalBlock.FACING, from.getValue(HorizontalDirectionalBlock.FACING)) : to;
        }
    }

    /** Num bloco, põe em cima dele um droblin domado por quem usou, e o item vai embora. */
    static final class DroblinItem extends Item {
        DroblinItem(Item.Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Player player = context.getPlayer();
            if (player == null) return InteractionResult.PASS;
            if (context.getLevel() instanceof ServerLevel level) {
                BlockPos pos = context.getClickedPos();
                Creature drone = Kind.byId("droblin").type().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
                if (drone != null) {
                    drone.snapTo(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, player.getYRot(), 0.0F);
                    drone.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.SPAWN_ITEM_USE, null);
                    drone.tame(player);
                    level.addFreshEntity(drone);
                    context.getItemInHand().consume(1, player);
                }
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Na cabeça, Super Pulo II sem partículas. */
    static final class MushroomHat extends Item {
        MushroomHat(Item.Properties properties) {
            super(properties);
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @org.jspecify.annotations.Nullable EquipmentSlot slot) {
            if (slot == EquipmentSlot.HEAD && owner instanceof Player player) {
                player.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 20, 1, true, false));
            }
        }
    }
}
