package net.mysticalcreatures.entity.ice;

import java.util.function.Predicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.item.BeastItems;
import org.jspecify.annotations.Nullable;

/** Os olhares da cocatriz e da górgona: quem está olhando para quem, e quem não enxerga. */
public final class Gaze {
    /** Quem não tem olhos. */
    private static final TagKey<EntityType<?>> EYELESS = TagKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id("eyeless"));

    private Gaze() {}

    /** Ele tem o outro no centro da vista, sem parede no meio; quanto maior {@code width}, mais largo o centro, e mais ainda de longe. */
    public static boolean meets(LivingEntity looker, LivingEntity seen, double width) {
        Vec3 way = new Vec3(seen.getX() - looker.getX(), seen.getEyeY() - looker.getEyeY(), seen.getZ() - looker.getZ());
        double distance = way.length();
        if (distance < 1.0E-4) return true;
        double share = width * (1.0 + looker.distanceTo(seen) * 0.1);
        return looker.getViewVector(1.0F).normalize().dot(way.scale(1.0 / distance)) > 1.0 - share / distance && looker.hasLineOfSight(seen);
    }

    /** Vendado, cego ou sem olhos: olhar para ele não adianta. */
    public static boolean isBlind(@Nullable LivingEntity body) {
        return body != null && (body.getItemBySlot(EquipmentSlot.HEAD).is(BeastItems.BLINDFOLD) || body.hasEffect(MobEffects.BLINDNESS) || body.is(EYELESS));
    }

    /** A presa não consegue desviar os olhos. */
    static void hold(LivingEntity hunter, LivingEntity prey) {
        if (prey instanceof Mob mob) mob.getLookControl().setLookAt(hunter.getX(), hunter.getEyeY(), hunter.getZ(), mob.getMaxHeadYRot(), mob.getMaxHeadXRot());
    }

    /** O ponto a tantos blocos bem na frente dos olhos dele, na altura dos pés. */
    static Vec3 inFrontOf(LivingEntity prey, double radius, float turn) {
        double yaw = Math.toRadians(prey.getYHeadRot() + turn);
        return new Vec3(prey.getX() - Math.sin(yaw) * radius, prey.getY(), prey.getZ() + Math.cos(yaw) * radius);
    }

    /** Quem ele tem na mira a até {@code reach} blocos, com tanta folga em volta da caixa de cada um; parede não conta, como no original. */
    public static @Nullable LivingEntity aimed(LivingEntity looker, double reach, double slack, Predicate<LivingEntity> fit) {
        Vec3 eye = looker.getEyePosition(), way = looker.getViewVector(1.0F).scale(reach), end = eye.add(way);
        LivingEntity best = null;
        double near = reach;
        for (LivingEntity other : looker.level().getEntitiesOfClass(LivingEntity.class, looker.getBoundingBox().expandTowards(way).inflate(1.0), e -> e != looker && e.isAlive() && e.isPickable() && fit.test(e))) {
            AABB box = other.getBoundingBox().inflate(other.getPickRadius() + slack);
            double far = box.contains(eye) ? 0.0 : box.clip(eye, end).map(eye::distanceTo).orElse(Double.MAX_VALUE);
            if (far <= near) {
                best = other;
                near = far;
            }
        }
        return best;
    }

    /** Há parede entre os olhos dele e o ponto. */
    static boolean isWalledOff(LivingEntity body, Vec3 at) {
        return body.level().clip(new ClipContext(body.getEyePosition(), at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body)).getType() != HitResult.Type.MISS;
    }
}
