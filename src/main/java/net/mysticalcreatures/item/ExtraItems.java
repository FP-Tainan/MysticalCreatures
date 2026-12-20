package net.mysticalcreatures.item;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.ModBlocks;
import net.mysticalcreatures.entity.MountCreature;

/**
 * O broto do Creep &amp; Crop e os dois itens do Mythic Mounts: o cajado que chama a montaria e as penas reluzentes que a
 * firebird deixa cair (enfeites que brilham, uma cor por variante dela).
 */
public final class ExtraItems {
    /** A montaria a que o cajado está ligado. */
    public static DataComponentType<UUID> LINKED_MOUNT;
    public static Item CREEPING_SPROUT, SUMMONING_STAFF;
    /** As 4 penas, na ordem das variantes da firebird (firebird_1 a firebird_4). */
    public static final Block[] FEATHERS = new Block[4];

    /** A chance de 60% na composteira (o jogo só tem 30, 50, 65 e 85). */
    private static final ResourceKey<ContextIntProvider> COMPOST_60 = ResourceKey.create(Registries.CONTEXT_INT_PROVIDER, MysticalCreatures.id("compostable/sixty"));

    private ExtraItems() {}

    public static void register() {
        LINKED_MOUNT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, MysticalCreatures.id("linked_mount"),
                DataComponentType.<UUID>builder().persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC).build());
        // o broto: 2 de fome e Regeneração I por 3 s
        CREEPING_SPROUT = ModItems.register("creeping_sprout", Item::new, new Item.Properties()
                .food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.5F).build(), Consumables.defaultFood()
                        .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0), 1.0F)).build())
                .compostable(COMPOST_60));
        SUMMONING_STAFF = ModItems.register("summoning_staff", Staff::new, new Item.Properties().stacksTo(1));
        String[] ids = {"firebird_feather", "firebird_feather_2", "firebird_feather_3", "firebird_feather_4"};
        for (int i = 0; i < 4; i++) {
            FEATHERS[i] = ModBlocks.registerWithItem(ids[i], Feather::new, BlockBehaviour.Properties.of().noCollision().instabreak().noOcclusion()
                    .lightLevel(state -> 15).pushReaction(PushReaction.POPPED), new Item.Properties());
        }
    }

    // ---------------------------------------------------------------- cajado

    /**
     * O cajado: clicado numa montaria domada (sem agachar), fica ligado a ela; usado no ar, chama a montaria se ela
     * estiver carregada na mesma dimensão (1 bloco ao lado). Na montaria ligada, dá as ordens do graveto.
     */
    static final class Staff extends Item {
        Staff(Item.Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level instanceof ServerLevel server) {
                UUID id = player.getItemInHand(hand).get(LINKED_MOUNT);
                Entity found = id != null ? server.getEntity(id) : null;
                if (found instanceof MountCreature mount && mount.isAlive()) {
                    play(server, player, "mounts.staff_teleports", 1.0F);
                    // 1 bloco ao lado, na direção do olhar girada (o original misturava graus e radianos)
                    Vec3 side = new Vec3(1.0, 0.0, 0.0).yRot(-player.getYRot() * Mth.DEG_TO_RAD);
                    mount.callTo(player.getX() + side.x, player.getY(), player.getZ() + side.z);
                    server.sendParticles(ParticleTypes.POOF, player.getX(), player.getY() + 0.5, player.getZ(), 20, 0.5, 0.5, 0.5, 0.02);
                } else {
                    play(server, player, "mounts.staff_fails", 1.0F);
                    server.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY() + 0.5, player.getZ(), 10, 0.3, 0.3, 0.3, 0.01);
                }
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Liga o cajado à montaria (com o nome dela no item), com o som e as partículas do original. */
    public static void link(ItemStack staff, MountCreature mount, Player player) {
        staff.set(LINKED_MOUNT, mount.getUUID());
        staff.set(DataComponents.CUSTOM_NAME, mount.getName().copy());
        if (mount.level() instanceof ServerLevel server) {
            play(server, player, "mounts.staff_links", 1.5F);
            server.sendParticles(ParticleTypes.HAPPY_VILLAGER, mount.getX(), mount.getY(0.5), mount.getZ(), 20, mount.getBbWidth() / 2.0, mount.getBbHeight() / 2.0,
                    mount.getBbWidth() / 2.0, 0.005);
        }
    }

    public static boolean linkedTo(ItemStack staff, Entity mount) {
        return mount.getUUID().equals(staff.get(LINKED_MOUNT));
    }

    private static void play(ServerLevel level, Player player, String event, float pitch) {
        SoundEvent sound = MysticalCreatures.sound(event);
        if (sound != null) level.playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 1.0F, pitch);
    }

    // ---------------------------------------------------------------- penas

    /** A pena reluzente: luz 15, sem colisão, quebra na hora, de pé na direção do olhar; solta faíscas de vez em quando. */
    static final class Feather extends DirectionalBlock {
        private static final VoxelShape SHAPE = Block.box(6.0, 0.0, 6.0, 10.0, 16.0, 10.0);

        Feather(BlockBehaviour.Properties properties) {
            super(properties);
            this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
            return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection());
        }

        @Override
        public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
            // além do som de pôr, o de neve, como no original
            if (by != null) level.playSound(null, pos, SoundEvents.SNOW.placeSound().map(h -> h.value()).orElse(SoundEvents.SNOW_GOLEM_AMBIENT), SoundSource.BLOCKS, 1.0F, 1.0F);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextInt(5) != 0) return;
            Direction facing = state.getValue(FACING);
            double g = 0.4 - (random.nextFloat() + random.nextFloat()) * 0.4;
            double x = pos.getX() + 0.55 - random.nextFloat() * 0.1 + facing.getStepX() * g;
            double y = pos.getY() + 0.55 - random.nextFloat() * 0.1 + facing.getStepY() * g;
            double z = pos.getZ() + 0.55 - random.nextFloat() * 0.1 + facing.getStepZ() * g;
            level.addParticle(ParticleTypes.END_ROD, x, y, z, random.nextGaussian() * 0.005, random.nextGaussian() * 0.005, random.nextGaussian() * 0.005);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }
    }

    /** A pena que a firebird solta, pela variante dela. */
    public static Block feather(int variant) {
        return FEATHERS[Math.floorMod(variant, FEATHERS.length)];
    }
}
