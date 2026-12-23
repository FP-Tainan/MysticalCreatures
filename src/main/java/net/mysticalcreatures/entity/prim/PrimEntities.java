package net.mysticalcreatures.entity.prim;

import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.mixin.MobAccessor;
import net.mysticalcreatures.world.MimicChests;

/** O que o Primitive Mobs põe no mundo além das criaturas: o chão arremessado, o cuspe de fogo, a dinamite pequena e os ovos. */
public final class PrimEntities {
    public static EntityType<ThrownGround> THROWN_GROUND;
    public static EntityType<FlameSpit> FLAME_SPIT;
    public static EntityType<SmallTnt> SMALL_TNT;
    public static EntityType<ThrownPetEgg> PET_EGG;

    private PrimEntities() {}

    public static void register() {
        THROWN_GROUND = add("thrown_ground", ThrownGround::new, 0.98F, 0.98F, type -> type.clientTrackingRange(6).updateInterval(1));
        FLAME_SPIT = add("flame_spit", FlameSpit::new, 0.3125F, 0.3125F, type -> type.clientTrackingRange(4).updateInterval(10).fireImmune());
        SMALL_TNT = add("small_tnt", SmallTnt::new, 0.5F, 0.5F, type -> type.clientTrackingRange(6).updateInterval(2).fireImmune());
        PET_EGG = add("pet_egg", ThrownPetEgg::new, 0.25F, 0.25F, type -> type.clientTrackingRange(4).updateInterval(10));
        MimicChests.register();
        // o mineiro e o mercador eram aldeões: o zumbi os caça como caça os outros
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Zombie zombie && !(entity instanceof net.minecraft.world.entity.monster.zombie.ZombifiedPiglin)) {
                ((MobAccessor) zombie).mysticalcreatures$targetSelector().addGoal(3, new NearestAttackableTargetGoal<>(zombie, PrimTrader.class, 10, false, false, (target, world) -> !(target instanceof Sheepman)));
            }
        });
        // quem sai do jogo com uma gosma na cabeça a deixa para trás
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (handler.player.getFirstPassenger() instanceof BrainSlime) handler.player.ejectPassengers();
        });
    }

    private static <T extends Entity> EntityType<T> add(String id, EntityType.EntityFactory<T> factory, float width, float height, UnaryOperator<EntityType.Builder<T>> more) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id(id));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, more.apply(EntityType.Builder.of(factory, MobCategory.MISC).sized(width, height)).build(key));
    }
}
