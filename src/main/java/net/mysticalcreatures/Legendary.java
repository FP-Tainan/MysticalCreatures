package net.mysticalcreatures;

import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.mysticalcreatures.item.LegendaryItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.mysticalcreatures.block.DoomFireBlock;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.WispPurse;
import org.jspecify.annotations.Nullable;

/**
 * O que o Legendary Creatures traz além das criaturas: o efeito Raiz e o dano da raiz do cão, o Doom Fire que o devorador
 * deixa ao morrer, a bolsa de XP do fogo-fátuo e os nascimentos por evento (o devorador quando o jogador mata, os mojos
 * quando ele quebra flores, cacto ou arbusto seco). As chances são as padrão do original, fixas aqui (o original as lê
 * de um JSON de configuração).
 */
public final class Legendary {
    /** Dano da mordida de raiz: ignora armadura (etiqueta bypasses_armor). */
    public static final ResourceKey<DamageType> ROOT_ATTACK = ResourceKey.create(Registries.DAMAGE_TYPE, MysticalCreatures.id("root_attack"));
    /** Prende no lugar: no original, só o jogador, que fica como numa teia; aqui qualquer alvo, sem andar nem pular. */
    public static Holder<MobEffect> ROOT;
    public static Block DOOM_FIRE;
    public static EntityType<WispPurse> WISP_PURSE;
    /** Os corvos que voam quando o espantalho sai da terra e quando ele morre. */
    public static final SimpleParticleType CROWS = FabricParticleTypes.simple();

    /** Quem nasce por evento, na ordem do original: o primeiro que sair no sorteio nasce, e os outros não. */
    private static final List<String> EVENT_KINDS = List.of("corpse_eater", "forest_mojo", "desert_mojo", "field_scarecrow");
    /** Bichos que, mortos pelo jogador, não fazem nascer o devorador. */
    private static final Set<String> CORPSE_EATER_BLACKLIST = Set.of("minecraft:bee", "minecraft:cow", "minecraft:pig", "minecraft:chicken",
            "minecraft:cod", "minecraft:donkey", "minecraft:fox", "minecraft:horse", "minecraft:mooshroom", "minecraft:mule", "minecraft:ocelot",
            "minecraft:panda", "minecraft:parrot", "minecraft:polar_bear", "minecraft:pufferfish", "minecraft:rabbit", "minecraft:salmon",
            "minecraft:sheep", "minecraft:skeleton_horse", "minecraft:snow_golem", "minecraft:squid", "minecraft:strider",
            "minecraft:tropical_fish", "minecraft:turtle", "minecraft:trader_llama", "minecraft:villager", "minecraft:wandering_trader",
            "minecraft:axolotl", "minecraft:camel");

    private Legendary() {}

    private static final class RootEffect extends MobEffect {
        RootEffect() {
            super(MobEffectCategory.HARMFUL, 9730918);
        }
    }

    static void register() {
        // o efeito do original prende o jogador a cada tick, mas no 26.4 o efeito só anda no servidor e quem move o
        // jogador é o cliente; um modificador de atributo vale dos dois lados
        ROOT = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, ResourceKey.create(Registries.MOB_EFFECT, MysticalCreatures.id("root")),
                new RootEffect()
                        .addAttributeModifier(Attributes.MOVEMENT_SPEED, MysticalCreatures.id("effect.root"), -0.99, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                        .addAttributeModifier(Attributes.JUMP_STRENGTH, MysticalCreatures.id("effect.root"), -0.99, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

        ResourceKey<Block> fireKey = ResourceKey.create(Registries.BLOCK, MysticalCreatures.id("doom_fire"));
        DOOM_FIRE = Registry.register(BuiltInRegistries.BLOCK, fireKey, new DoomFireBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_CYAN)
                .replaceable()
                .noCollision()
                .instabreak()
                .lightLevel(state -> 15)
                .sound(BlockSoundSets.FIRE)
                .noTerrainParticles()
                .noLootTable()
                .pushReaction(PushReaction.POPPED)
                .setId(fireKey)));

        ResourceKey<EntityType<?>> purseKey = ResourceKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id("wisp_purse"));
        WISP_PURSE = Registry.register(BuiltInRegistries.ENTITY_TYPE, purseKey,
                EntityType.Builder.<WispPurse>of(WispPurse::new, MobCategory.MISC).sized(0.4F, 0.4F).clientTrackingRange(10).build(purseKey));
        FabricDefaultAttributeRegistry.register(WISP_PURSE, WispPurse.attributes());
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, MysticalCreatures.id("crows"), CROWS);

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity.level() instanceof ServerLevel level) || !(source.getEntity() instanceof Player player) || player.isCreative() || player.isSpectator()) return;
            for (String id : EVENT_KINDS) {
                Kind kind = Kind.byId(id);
                float chance = killChance(kind, entity.getType());
                if (chance > 0.0F && level.getRandom().nextFloat() < chance) {
                    spawnFromEvent(level, kind, entity.getX(), entity.getY(), entity.getZ());
                    return;
                }
            }
        });
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world instanceof ServerLevel level) onBlockBroken(level, player, pos, state);
        });
    }

    // ---------------------------------------------------------------- nascimento por evento

    /** O jogador quebrou um bloco: sorteia quem nasce dele, na ordem do original, e devolve quem nasceu. */
    public static @Nullable Creature onBlockBroken(ServerLevel level, Player player, BlockPos pos, BlockState state) {
        if (player.isCreative() || player.isSpectator() || !player.hasCorrectToolForDrops(state)) return null;
        for (String id : EVENT_KINDS) {
            Kind kind = Kind.byId(id);
            float chance = breakChance(kind, state);
            // com o chapéu de palha, o espantalho não sai, e cada plantação quebrada gasta o chapéu (sem sorteio)
            ItemStack hat = chance > 0.0F && id.equals("field_scarecrow") ? LegendaryItems.strawHat(player) : ItemStack.EMPTY;
            if (!hat.isEmpty()) {
                hat.hurtAndBreak(1, player, EquipmentSlot.HEAD);
                continue;
            }
            if (chance > 0.0F && level.getRandom().nextFloat() < chance) return spawnFromEvent(level, kind, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        }
        return null;
    }

    /** Chance de a criatura nascer quando o jogador mata uma entidade deste tipo. */
    public static float killChance(Kind kind, EntityType<?> killed) {
        if (!kind.id.equals("corpse_eater")) return 0.0F;
        return CORPSE_EATER_BLACKLIST.contains(BuiltInRegistries.ENTITY_TYPE.getKey(killed).toString()) ? 0.0F : 0.005F;
    }

    /** Chance de a criatura nascer quando o jogador quebra este bloco. */
    public static float breakChance(Kind kind, BlockState state) {
        return switch (kind.id) {
            case "forest_mojo" -> state.is(BlockTags.FLOWERS) || state.is(BlockTags.SMALL_FLOWERS) ? 0.01F : 0.0F;
            case "desert_mojo" -> state.is(Blocks.CACTUS) || state.is(Blocks.DEAD_BUSH) ? 0.01F : 0.0F;
            // o espantalho: qualquer plantação, em qualquer fase de crescimento
            case "field_scarecrow" -> state.is(BlockTags.CROPS) ? 0.01F : 0.0F;
            default -> 0.0F;
        };
    }

    /** Faz nascer a criatura saindo da terra, como no evento do original. */
    public static @Nullable Creature spawnFromEvent(ServerLevel level, Kind kind, double x, double y, double z) {
        Creature creature = kind.type().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (creature == null) return null;
        creature.snapTo(x, y, z, level.getRandom().nextFloat() * 360.0F, 0.0F);
        creature.startBirth();
        creature.finalizeSpawn(level, level.getCurrentDifficultyAt(creature.blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
        level.addFreshEntityWithPassengers(creature);
        return creature;
    }

    // ---------------------------------------------------------------- ao morrer

    /** Cada casa de um quadrado de 5×5 em volta tem metade de chance de pegar fogo: no nível do corpo, um acima ou um abaixo. */
    public static void spreadDoomFire(ServerLevel level, Creature dead) {
        BlockPos center = dead.blockPosition();
        RandomSource random = dead.getRandom();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (random.nextFloat() >= 0.5F) continue;
                BlockPos pos = center.offset(dx, 0, dz);
                if (!placeDoomFire(level, pos) && !placeDoomFire(level, pos.above())) placeDoomFire(level, pos.below());
            }
        }
    }

    /** Põe o fogo onde não há nada que resista (ar, planta, outro fogo) e há bloco firme embaixo. */
    public static boolean placeDoomFire(ServerLevel level, BlockPos pos) {
        BlockPos below = pos.below();
        if (!DoomFireBlock.canSurviveOn(level.getBlockState(below), level, below)) return false;
        if (level.getBlockState(pos).getDestroySpeed(level, pos) != 0.0F) return false;
        level.setBlockAndUpdate(pos, DOOM_FIRE.defaultBlockState());
        return true;
    }

    /** O fogo-fátuo morto deixa a bolsa com o XP dele, virada para um lado qualquer. */
    public static void dropPurse(ServerLevel level, Creature dead, int variant) {
        WispPurse purse = WISP_PURSE.create(level, EntitySpawnReason.TRIGGERED);
        if (purse == null) return;
        purse.snapTo(dead.getX(), dead.getY(), dead.getZ(), dead.getRandom().nextFloat() * 360.0F, 0.0F);
        purse.setVariant(variant);
        if (dead.isPersistenceRequired()) purse.setPersistenceRequired();
        purse.setPermanentlyInvulnerable(dead.isPermanentlyInvulnerable());
        level.addFreshEntity(purse);
    }
}
