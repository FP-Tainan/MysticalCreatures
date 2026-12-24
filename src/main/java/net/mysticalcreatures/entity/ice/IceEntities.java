package net.mysticalcreatures.entity.ice;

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

/** O que o Ice and Fire põe no mundo além das criaturas, e as teclas de quem monta nelas. */
public final class IceEntities {
    public static EntityType<ThrownHippogryphEgg> HIPPOGRYPH_EGG;
    public static EntityType<BodyPart> BODY_PART;
    public static EntityType<DragonEgg> DRAGON_EGG;
    public static EntityType<DragonCharge> DRAGON_CHARGE;
    public static EntityType<Trophy> TROPHY;
    public static EntityType<StoneStatue> STONE_STATUE;
    public static EntityType<ThrownEgg> THROWN_EGG;
    public static EntityType<StymphalianFeather> STYMPHALIAN_FEATHER;
    public static EntityType<BeastShot> SERPENT_BUBBLES, HYDRA_BREATH;
    public static EntityType<DreadHorse> DREAD_HORSE;
    public static EntityType<DreadSkull> DREAD_SKULL;
    public static EntityType<MyrmexEgg> MYRMEX_EGG;

    private IceEntities() {}

    public static void register() {
        RideKeys.register();
        IceMenu.register();
        HIPPOGRYPH_EGG = add("hippogryph_egg", ThrownHippogryphEgg::new, 0.5F, 0.5F, type -> type.clientTrackingRange(4).updateInterval(10));
        BODY_PART = add("body_part", BodyPart::new, 0.5F, 0.5F, type -> type.noSave().noSummon().fireImmune().clientTrackingRange(10).updateInterval(1200));
        DRAGON_EGG = add("dragon_egg", DragonEgg::new, 0.45F, 0.55F, type -> type.fireImmune().clientTrackingRange(10));
        DRAGON_CHARGE = add("dragon_charge", DragonCharge::new, 0.9F, 0.9F, type -> type.clientTrackingRange(8).updateInterval(2));
        TROPHY = add("ice_skull", Trophy::new, 0.85F, 0.85F, type -> type.fireImmune().clientTrackingRange(10));
        StoneStatue.registerData();
        STONE_STATUE = add("stone_statue", StoneStatue::new, 0.6F, 1.8F, type -> type.fireImmune().clientTrackingRange(10));
        THROWN_EGG = add("thrown_egg", ThrownEgg::new, 0.5F, 0.5F, type -> type.clientTrackingRange(4).updateInterval(10));
        STYMPHALIAN_FEATHER = add("stymphalian_feather", StymphalianFeather::new, 0.5F, 0.5F, type -> type.clientTrackingRange(4).updateInterval(1));
        SERPENT_BUBBLES = add("sea_serpent_bubbles", BeastShot::new, 0.9F, 0.9F, type -> type.clientTrackingRange(8).updateInterval(2));
        HYDRA_BREATH = add("hydra_breath", BeastShot::new, 0.9F, 0.9F, type -> type.clientTrackingRange(8).updateInterval(2));
        DREAD_HORSE = add("dread_horse", DreadHorse::new, 1.4F, 1.6F, type -> type.eyeHeight(1.52F).passengerAttachments(1.31875F).clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(DREAD_HORSE, DreadHorse.attributes());
        DREAD_SKULL = add("dread_lich_skull", DreadSkull::new, 0.5F, 0.5F, type -> type.fireImmune().clientTrackingRange(8).updateInterval(2));
        MYRMEX_EGG = add("myrmex_egg", MyrmexEgg::new, 0.45F, 0.55F, type -> type.clientTrackingRange(10));
        BreathParticle.register();
        TintParticle.register();
        IceParticles.register();
        Fright.register();
        Alarm.register();
        Ghost.register();
        Siren.register();
        Cyclops.register();
    }

    private static <T extends Entity> EntityType<T> add(String id, EntityType.EntityFactory<T> factory, float width, float height, UnaryOperator<EntityType.Builder<T>> more) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id(id));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, more.apply(EntityType.Builder.of(factory, MobCategory.MISC).sized(width, height)).build(key));
    }
}
