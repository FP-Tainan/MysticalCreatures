package net.mysticalcreatures.entity.alex;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.block.AlexBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.AlexItems;
import org.jspecify.annotations.Nullable;

/**
 * O urso-do-mar: vive no fundo e não liga para ninguém, a não ser para quem entra na água de sombreiro. Contra ele só há um jeito: um
 * círculo riscado na areia. Quem está em cima do círculo ele aponta, reclama e deixa em paz.
 */
public final class SeaBear extends AlexCreature {
    private static final double REACH = 3.5;
    private int sulk;
    private @Nullable BlockPos circle;
    private @Nullable Vec3 course;

    public SeaBear(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, (other, level) -> this.sulk == 0 && isOffensive(other)));
    }

    /** De sombreiro, dentro da água. */
    public static boolean isOffensive(LivingEntity other) {
        return other.isInWater() && other.getItemBySlot(EquipmentSlot.HEAD).is(AlexItems.SOMBRERO);
    }

    /** Em cima de um círculo riscado na areia, ou logo ao lado do centro dele. */
    public static boolean isSafe(LivingEntity other) {
        BlockPos feet = other.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-1, -3, -1), feet.offset(1, 0, 1))) if (AlexBlocks.isCircle(other.level().getBlockState(pos))) return true;
        return false;
    }

    /** Quanto ainda falta para ele esquecer a afronta do círculo. */
    public boolean isSulking() {
        return this.sulk > 0;
    }

    @Override
    protected boolean floats() {
        return this.isInWater();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        LivingEntity target = this.getTarget();
        if (this.sulk > 0) {
            this.sulk--;
            if (target != null && this.anim() != MowzAnim.SEABEAR_POINT) this.setTarget(target = null);
        }
        if (target != null && (!huntable(target) || !isOffensive(target))) this.setTarget(target = null);
        if (!this.isInWater()) {
            if (this.onGround()) this.flop();
            return;
        }
        if (this.anim() == MowzAnim.SEABEAR_POINT) {
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.2, 0.6, 0.2));
            if (target != null) {
                this.face(target, 30.0F);
                this.getLookControl().setLookAt(target, 60.0F, 50.0F);
            }
            return;
        }
        if (target != null) this.hunt(target);
        else this.swim();
    }

    private void hunt(LivingEntity target) {
        if (isSafe(target)) {
            if (this.distanceTo(target) > 6.0F) {
                this.glide(target.position(), 0.35, 0.12, 12.0F);
                return;
            }
            this.sulk = 100 + this.random.nextInt(100);
            this.circle = target.blockPosition();
            this.course = null;
            this.animate(MowzAnim.SEABEAR_POINT);
            return;
        }
        if (this.distanceTo(target) < REACH && this.hasLineOfSight(target)) {
            this.face(target, 30.0F);
            this.setDeltaMovement(this.getDeltaMovement().scale(0.6));
            if (this.idle()) this.animate(MowzAnim.SEABEAR_ATTACK);
        } else {
            this.glide(target.position().add(0.0, target.getBbHeight() * 0.3, 0.0), 0.5, 0.12, 14.0F);
        }
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        if (anim != MowzAnim.SEABEAR_ATTACK || tick % 5 != 0 || tick == 0 || target == null || this.distanceTo(target) > REACH || isSafe(target)) return;
        this.strike(level, target, 1.0F, 0.2F, 0.0F);
    }

    /** Rente ao fundo; depois de um círculo, para longe dele. */
    private void swim() {
        if (this.course == null || this.course.distanceToSqr(this.position()) < 4.0 || this.horizontalCollision || this.random.nextInt(160) == 0) {
            this.course = null;
            for (int i = 0; i < 6 && this.course == null; i++) {
                Vec3 at = Liquid.course(this, 14.0, 5.0);
                if (at == null) break;
                double floor = this.ground(at);
                at = new Vec3(at.x, Math.max(floor + 1.0, Math.min(at.y, floor + 3.0)), at.z);
                if (this.sulk > 0 && this.circle != null && at.distanceToSqr(Vec3.atCenterOf(this.circle)) < this.distanceToSqr(Vec3.atCenterOf(this.circle))) continue;
                if (this.level().getFluidState(BlockPos.containing(at)).is(FluidTags.WATER)) this.course = at;
            }
        }
        if (this.course != null) this.glide(this.course, this.sulk > 0 ? 0.3 : 0.14, 0.05, 6.0F);
        else this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.005, 0.0));
    }

    private void flop() {
        this.setDeltaMovement(this.getDeltaMovement().add((this.random.nextFloat() - 0.5) * 0.4, 0.5, (this.random.nextFloat() - 0.5) * 0.4));
        this.setYRot(this.random.nextFloat() * 360.0F);
        this.yBodyRot = this.yHeadRot = this.getYRot();
        this.needsSync = true;
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {
        this.leans.toward(Lean.LAND, !this.isInWater(), 1.0F, 5.0F);
    }

    @Override
    protected @Nullable String lootName() {
        return "";
    }
}
