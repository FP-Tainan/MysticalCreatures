package net.mysticalcreatures.entity.fangs;

import java.util.function.UnaryOperator;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.mysticalcreatures.MysticalCreatures;

/** O que o Fangs n' Claws põe no mundo além das criaturas: projéteis, gelo, ácido e os pedaços do verme roxo. */
public final class FangEntities {
    public static EntityType<FlungBlock> FLUNG_BLOCK;
    public static EntityType<PoisonousDart> POISONOUS_DART;
    public static EntityType<ThrownPitchfork> FIRE_PITCHFORK, HELLFIRE_PITCHFORK;
    public static EntityType<ThrownEvilEye> EVIL_EYE;
    public static EntityType<FrozenBox> FROZEN_BOX;
    public static EntityType<GiantFeather> GIANT_FEATHER;
    public static EntityType<AcidSplit> ACID_SPLIT;
    public static EntityType<AcidCloud> ACID_CLOUD;
    public static EntityType<WormPart> WORM_PART;
    public static EntityType<WormArm> WORM_ARM;
    public static EntityType<ClawHook> CLAW_HOOK;

    private FangEntities() {}

    public static void register() {
        FangParticles.register();
        FangEffects.register();
        AcidCloud.register();
        FLUNG_BLOCK = add("flung_block", FlungBlock::new, 1.5F, 1.5F, type -> type.clientTrackingRange(6).updateInterval(1));
        POISONOUS_DART = add("poisonous_dart", PoisonousDart::new, 0.5F, 0.5F, type -> type.clientTrackingRange(4).updateInterval(20));
        FIRE_PITCHFORK = add("fire_pitchfork", ThrownPitchfork::new, 0.5F, 0.5F, type -> type.clientTrackingRange(4).updateInterval(20).fireImmune());
        HELLFIRE_PITCHFORK = add("hellfire_pitchfork", ThrownPitchfork::new, 0.5F, 0.5F, type -> type.clientTrackingRange(4).updateInterval(20).fireImmune());
        EVIL_EYE = add("evil_eye", ThrownEvilEye::new, 0.25F, 0.25F, type -> type.clientTrackingRange(4).updateInterval(4));
        FROZEN_BOX = add("frozen_box", FrozenBox::new, 1.0F, 1.0F, type -> type.clientTrackingRange(8).updateInterval(1).noSave().noSummon());
        GIANT_FEATHER = add("giant_feather", GiantFeather::new, 0.5F, 0.5F, type -> type.clientTrackingRange(4).updateInterval(20));
        ACID_SPLIT = add("acid_split", AcidSplit::new, 1.5F, 1.5F, type -> type.clientTrackingRange(8).updateInterval(1).fireImmune());
        ACID_CLOUD = add("acid_cloud", AcidCloud::new, 12.0F, 6.0F, type -> type.clientTrackingRange(8).updateInterval(20).fireImmune());
        WORM_PART = add("purple_worm_part", WormPart::new, 3.0F, 3.0F, type -> type.clientTrackingRange(10).updateInterval(1).fireImmune().noSave().noSummon());
        WORM_ARM = add("purple_worm_arm", WormArm::new, 1.5F, 7.0F, type -> type.clientTrackingRange(8).updateInterval(1).fireImmune().noSave());
        CLAW_HOOK = add("claw_hook", ClawHook::new, 0.25F, 0.25F, type -> type.clientTrackingRange(4).updateInterval(5).fireImmune().noSave().noSummon());
    }

    private static <T extends Entity> EntityType<T> add(String id, EntityType.EntityFactory<T> factory, float width, float height, UnaryOperator<EntityType.Builder<T>> more) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id(id));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, more.apply(EntityType.Builder.of(factory, MobCategory.MISC).sized(width, height)).build(key));
    }
}
