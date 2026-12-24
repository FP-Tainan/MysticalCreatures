package net.mysticalcreatures.entity.mowz;

import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.mysticalcreatures.MysticalCreatures;

/** O que as criaturas do Mowzie's Mobs põem no mundo além delas. */
public final class MowzEntities {
    public static EntityType<PopBlock> POP_BLOCK;
    public static EntityType<BlockSwap> BLOCK_SWAP;
    public static EntityType<IceBreath> ICE_BREATH;
    public static EntityType<IceBall> ICE_BALL;
    public static EntityType<AxeAttack> AXE_ATTACK;
    public static EntityType<Sunstrike> SUNSTRIKE;
    public static EntityType<SolarBeam> SOLAR_BEAM;
    public static EntityType<SuperNova> SUPER_NOVA;
    public static EntityType<FoliaathBaby> BABY_FOLIAATH;
    public static EntityType<NagaDart> NAGA_DART;
    public static EntityType<PoisonBall> POISON_BALL;
    public static EntityType<Fissure> FISSURE;
    public static EntityType<Fissure.Crack> CRACK;
    public static EntityType<EarthSpike> EARTH_SPIKE;
    public static EntityType<Boulder> BOULDER;
    public static EntityType<CourseRock> COURSE_ROCK;
    public static EntityType<RockSling> ROCK_SLING;
    public static EntityType<Pillar> PILLAR;
    public static EntityType<Pillar.Piece> PILLAR_PIECE;

    private MowzEntities() {}

    public static void register() {
        Puff.register();
        Rubble.register();
        Shake.register();
        MowzEffects.register();
        SunPower.register();
        EarthPower.register();
        POP_BLOCK = add("pop_block", PopBlock::new, 1.0F, 1.0F, type -> type.clientTrackingRange(6).updateInterval(2).noSave());
        BLOCK_SWAP = add("block_swap", BlockSwap::new, 0.1F, 0.1F, type -> type.clientTrackingRange(0));
        ICE_BREATH = add("ice_breath", IceBreath::new, 0.0F, 0.0F, type -> type.clientTrackingRange(8).updateInterval(1).noSave());
        ICE_BALL = add("ice_ball", IceBall::new, 0.5F, 0.5F, type -> type.clientTrackingRange(8).updateInterval(1).noSave());
        AXE_ATTACK = add("axe_attack", AxeAttack::new, 1.0F, 1.0F, type -> type.clientTrackingRange(8).updateInterval(1).noSave());
        SUNSTRIKE = add("sunstrike", Sunstrike::new, 0.1F, 0.1F, type -> type.clientTrackingRange(8).updateInterval(1).noSave());
        SOLAR_BEAM = add("solar_beam", SolarBeam::new, 0.1F, 0.1F, type -> type.clientTrackingRange(8).updateInterval(1).noSave());
        SUPER_NOVA = add("super_nova", SuperNova::new, 1.0F, 1.0F, type -> type.clientTrackingRange(8).updateInterval(1).noSave());
        BABY_FOLIAATH = add("baby_foliaath", FoliaathBaby::new, 0.4F, 0.4F, type -> type.clientTrackingRange(8).noLootTable());
        FabricDefaultAttributeRegistry.register(BABY_FOLIAATH, FoliaathBaby.attributes());
        POISON_BALL = add("poison_ball", PoisonBall::new, 0.5F, 0.5F, type -> type.clientTrackingRange(8).updateInterval(1).noSave());
        FISSURE = add("fissure", Fissure::new, 1.0F, 1.0F, type -> type.clientTrackingRange(8).updateInterval(1).noSave());
        CRACK = add("fissure_piece", Fissure.Crack::new, 2.0F, 0.1F, type -> type.clientTrackingRange(8).noSave());
        EARTH_SPIKE = add("earth_spike", EarthSpike::new, 1.0F, 1.0F, type -> type.clientTrackingRange(8).noSave());
        BOULDER = add("boulder", Boulder::new, 1.0F, 1.0F, type -> type.clientTrackingRange(8).updateInterval(1).noSave());
        COURSE_ROCK = add("course_rock", CourseRock::new, 1.0F, 1.0F, type -> type.clientTrackingRange(8).updateInterval(1).noSave());
        ROCK_SLING = add("rock_sling", RockSling::new, 1.0F, 1.0F, type -> type.clientTrackingRange(8).updateInterval(1).noSave());
        PILLAR = add("pillar", Pillar::new, 1.0F, 1.0F, type -> type.clientTrackingRange(8).updateInterval(1).noSave());
        PILLAR_PIECE = add("pillar_piece", Pillar.Piece::new, 1.0F, 1.0F, type -> type.clientTrackingRange(8).noSave());
        NAGA_DART = add("naga_dart", NagaDart::new, 0.5F, 0.5F, type -> type.clientTrackingRange(4).updateInterval(20));
    }

    private static <T extends Entity> EntityType<T> add(String id, EntityType.EntityFactory<T> factory, float width, float height, UnaryOperator<EntityType.Builder<T>> more) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id(id));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, more.apply(EntityType.Builder.of(factory, MobCategory.MISC).sized(width, height)).build(key));
    }
}
