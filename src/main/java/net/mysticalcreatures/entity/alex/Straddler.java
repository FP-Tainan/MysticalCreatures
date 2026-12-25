package net.mysticalcreatures.entity.alex;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** O cavaleiro de basalto: anda por cima da lava e, de longe, atira um filhote nos chifres dele como numa atiradeira. */
public final class Straddler extends AlexCreature {
    private static final double RANGE = 16.0, NEAR = 9.0;
    private static final float THROW = 1.6F;
    private int wait, path;

    public Straddler(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(PathType.WATER, -1.0F);
        this.setPathfindingMalus(PathType.LAVA, 0.0F);
        this.setPathfindingMalus(PathType.FIRE_IN_NEIGHBOR, 0.0F);
        this.setPathfindingMalus(PathType.FIRE, 0.0F);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new HoldStill(this));
        this.goalSelector.addGoal(6, new RandomStrollGoal(this, 0.8, 60) {
            @Override
            public boolean canUse() {
                return Straddler.this.getTarget() == null && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, Stradpole.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof Straddler || other instanceof Stradpole || super.considersEntityAsAlly(other);
    }

    // ---------------------------------------------------------------- por cima da lava

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override
            public boolean isStableDestination(BlockPos pos) {
                return this.level.getFluidState(pos).is(FluidTags.LAVA) || super.isStableDestination(pos);
            }
        };
    }

    @Override
    public boolean canStandOnFluid(FluidState fluid) {
        return fluid.is(FluidTags.LAVA);
    }

    /** A tona que o sustenta, na mesma altura em que pisa o lavagante. */
    @Override
    public VoxelShape getLiquidCollisionShape() {
        return Block.column(16.0, 0.0, 8.0);
    }

    @Override
    protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {
        if (this.isInLava()) this.resetFallDistance();
        else super.checkFallDamage(onGround, state, pos);
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return !this.isInLava() && super.causeFallDamage(distance, multiplier, source);
    }

    @Override
    protected void tickBody() {
        if (!this.isInLava()) return;
        // o mesmo jeito do lavagante: pisa na tona, e se afundou volta a ela
        if (CollisionContext.of(this).isAbove(this.getLiquidCollisionShape(), this.blockPosition(), true) && !Liquid.lava(this.level(), this.blockPosition().above())) this.setOnGround(true);
        else this.setDeltaMovement(this.getDeltaMovement().scale(0.5).add(0.0, 0.05, 0.0));
    }

    // ---------------------------------------------------------------- a atiradeira

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        LivingEntity target = this.getTarget();
        if (target != null && !huntable(target)) this.setTarget(target = null);
        if (this.wait > 0) this.wait--;
        if (target == null || !this.idle()) return;
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        double far = this.distanceTo(target);
        boolean sees = this.hasLineOfSight(target);
        if (sees && far < RANGE && this.wait == 0) {
            this.navigation.stop();
            this.animate(MowzAnim.STRADDLER_LAUNCH);
            return;
        }
        if (--this.path > 0) return;
        this.path = 10;
        if (!sees || far > NEAR) this.navigation.moveTo(target, 1.2);
        else this.navigation.stop();
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        if (anim != MowzAnim.STRADDLER_LAUNCH) return;
        if (target != null) this.face(target, 20.0F);
        if (tick == 2) this.playSound(SoundEvents.CROSSBOW_LOADING_START.value(), 1.0F, 0.7F);
        if (tick != 20) return;
        this.playSound(SoundEvents.CROSSBOW_SHOOT, 1.0F, 0.7F);
        Vec3 from = this.ahead(0.6, 0.0, 2.2), to = target == null ? this.ahead(8.0, 0.0, 1.0) : target.getBoundingBox().getCenter(), way = to.subtract(from);
        // o filhote cai no caminho: mira um pouco acima
        Stradpole.launch(level, this, from, way.add(0.0, way.horizontalDistance() * way.horizontalDistance() * 0.008, 0.0).normalize().scale(THROW));
    }

    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        this.wait = 30;
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.alex.loaded = this.anim() == MowzAnim.STRADDLER_LAUNCH && this.animTick() > 6 && this.animTick() < 20;
    }
}
