package net.mysticalcreatures.entity.ice;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import org.jspecify.annotations.Nullable;

/**
 * As criaturas do Ice and Fire (fatias 21 a 23). O corpo animado é o mesmo das do Mowzie's Mobs: uma animação por vez, contada em
 * ticks dos dois lados; por cima dele vão os {@link Leans progressos} das poses, que este mod usa para sentar, pairar e voar.
 */
public abstract class IceCreature extends MowzieCreature {
    protected final Leans leans = new Leans();

    protected IceCreature(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    /** A classe de cada espécie. */
    public static EntityType.EntityFactory<Creature> factory(Kind.Ice species) {
        return switch (species) {
            case HIPPOGRYPH -> Hippogryph::new;
            case AMPHITHERE -> Amphithere::new;
            case HIPPOCAMPUS -> Hippocampus::new;
            case FIRE_DRAGON, ICE_DRAGON, LIGHTNING_DRAGON -> Dragon::new;
            case TROLL -> Troll::new;
            case GHOST -> Ghost::new;
            case PIXIE -> Pixie::new;
            case COCKATRICE -> Cockatrice::new;
            default -> throw new IllegalArgumentException("sem espécie");
        };
    }

    /** O que cada espécie exige do lugar além da regra de luz, só para nascer sozinha no mundo. */
    public static boolean mayBeBorn(Kind kind, EntityType<Creature> type, ServerLevelAccessor level, BlockPos pos) {
        return switch (kind.ice) {
            case AMPHITHERE -> Amphithere.mayBeBorn(level, pos);
            case TROLL -> Troll.mayBeBorn(level, pos);
            default -> true;
        };
    }

    public final float lean(Lean lean) {
        return this.leans.get(lean);
    }

    /** O olhar que petrifica faz dela uma estátua. */
    public boolean turnsToStone() {
        return true;
    }

    /** A pose da estátua, para as que têm uma. */
    protected void petrify() {
        this.leans.set(Lean.STONE, 20.0F);
    }

    /** O tick dos progressos e do que mais existe dos dois lados, com a IA ligada ou não. */
    protected abstract void tickBody();

    @Override
    public void tick() {
        super.tick();
        if (this.isRemoved()) return;
        this.leans.begin();
        this.tickBody();
    }

    /** O que o desenho precisa saber além da animação; cada criatura completa. */
    public void look(IceLook look, float partialTick) {
        look.reset();
        this.leans.copyTo(look.leans, partialTick);
        look.variant = this.getVariant();
        look.baby = this.isBaby();
        look.onGround = this.onGround();
        look.inWater = this.isInWater();
    }

    protected static @Nullable SoundEvent iceSound(String event) {
        return MysticalCreatures.sound("ice." + event);
    }

    protected final void cry(String event, float volume, float pitch) {
        SoundEvent sound = iceSound(event);
        if (sound != null) this.playSound(sound, volume, pitch);
    }

    /** Não há bloco logo abaixo dos pés. */
    protected final boolean isOverAir() {
        return this.level().isEmptyBlock(BlockPos.containing(this.getX(), this.getBoundingBox().minY - 1.0, this.getZ()));
    }

    /** O domado não morde aldeão, golem, jogador nem o bicho de estimação dos outros. */
    protected static boolean fairGame(Entity entity) {
        if (entity instanceof AbstractVillager || entity instanceof AbstractGolem || entity instanceof Player) return false;
        if (entity instanceof TamableAnimal pet) return !pet.isTame();
        return !(entity instanceof Creature pet) || !pet.isTame();
    }

    /** Se este animal, ou aldeão, foge dela ao vê-la. */
    boolean scares(net.minecraft.world.entity.PathfinderMob other) {
        return false;
    }

    /** O golpe seco das mordidas: a força inteira, arredondada para baixo como no original. */
    protected final boolean bite(ServerLevel level, LivingEntity target, float share) {
        boolean hit = target.hurtServer(level, this.damageSources().mobAttack(this), (int) (this.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * share));
        if (hit) this.setLastHurtMob(target);
        return hit;
    }

    /** Quem o cavaleiro tem na mira a até {@code reach} blocos: a caixa de cada um conta com mais dois de folga. */
    protected final @Nullable LivingEntity sought(Player rider, double reach) {
        Vec3 eye = rider.getEyePosition(), way = rider.getViewVector(1.0F).scale(reach), end = eye.add(way);
        LivingEntity best = null;
        double near = reach;
        for (LivingEntity other : this.level().getEntitiesOfClass(LivingEntity.class, rider.getBoundingBox().expandTowards(way).inflate(1.0),
                e -> e != this && e != rider && e.isAlive() && e.isPickable() && !this.isAlliedTo(e) && e.getRootVehicle() != this)) {
            AABB box = other.getBoundingBox().inflate(other.getPickRadius() + 2.0);
            double far = box.contains(eye) ? 0.0 : box.clip(eye, end).map(eye::distanceTo).orElse(Double.MAX_VALUE);
            if (far <= near) {
                best = other;
                near = far;
            }
        }
        return best;
    }
}
