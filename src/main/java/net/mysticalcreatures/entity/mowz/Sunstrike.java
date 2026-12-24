package net.mysticalcreatures.entity.mowz;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** O raio de sol que cai do céu: o anel fecha por quase dois segundos, o raio fere e queima quem está a três blocos, e a marca fica no chão por um minuto. */
public class Sunstrike extends MagicEffect {
    public static final int BLAST = 35, LENGTH = 43, LINGER = 1243;

    public Sunstrike(EntityType<? extends Sunstrike> type, Level level) {
        super(type, level);
    }

    /** Cai em cima deste bloco. */
    public static void call(ServerLevel level, LivingEntity caster, BlockPos ground) {
        Sunstrike strike = new Sunstrike(MowzEntities.SUNSTRIKE, level);
        strike.setCaster(caster);
        strike.setPos(ground.getX() + 0.5, ground.getY() + 1.0625, ground.getZ() + 0.5);
        level.addFreshEntity(strike);
    }

    /** É quase do tamanho de um ponto, mas o clarão se vê de longe. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 4096.0;
    }

    /** Ainda vai cair ou está caindo. */
    public boolean strikes() {
        return this.tickCount < LENGTH;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            if (this.tickCount == 1) this.sound("sunstrike", 1.5F, 1.0F);
            if (!this.settle(level) || this.tickCount >= LINGER || !level.canSeeSkyFromBelowWater(this.blockPosition())) this.discard();
            else if (this.tickCount == BLAST) this.burst(level);
        } else this.show();
    }

    /** Desce até o chão; se o bloco marcado sumir, a marca some junto. */
    private boolean settle(ServerLevel level) {
        BlockHitResult hit = level.clip(new ClipContext(this.position(), new Vec3(this.getX(), level.getMinY(), this.getZ()), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (hit.getType() != HitResult.Type.BLOCK || hit.getDirection() != Direction.UP) return true;
        BlockState ground = level.getBlockState(hit.getBlockPos());
        if (this.tickCount > LENGTH && ground != level.getBlockState(this.blockPosition().below())) return false;
        boolean low = ground.getBlock() instanceof SlabBlock && ground.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.BOTTOM;
        this.setPos(this.getX(), hit.getBlockPos().getY() + (low ? 0.5625 : 1.0625), this.getZ());
        return true;
    }

    private void burst(ServerLevel level) {
        LivingEntity caster = this.caster();
        AABB column = new AABB(this.getX() - 3.0, this.getY() - 0.5, this.getZ() - 3.0, this.getX() + 3.0, level.getMaxY() + 20, this.getZ() + 3.0);
        for (Entity other : level.getEntities(this, column, other -> !(other instanceof ItemEntity) && !(other instanceof MagicEffect))) {
            double dx = other.getX() - this.getX(), dz = other.getZ() - this.getZ();
            if (dx * dx + dz * dz < 9.0 && this.burns(caster, other) && this.scorch(level, other, 2.0F, 2.0F)) other.igniteForSeconds(3.0F);
        }
    }

    private void show() {
        if (this.tickCount < 25) {
            float time = (float) this.tickCount / LENGTH;
            int bonus = (int) (time * 5.0F);
            for (int i = this.random.nextInt(4 + bonus) + bonus + 1; i > 0; i--) {
                double angle = this.random.nextFloat() * Mth.TWO_PI, far = 0.2 + this.random.nextFloat() * 1.7, up = 0.1 + this.random.nextFloat() * time * 6.0;
                this.level().addParticle(Puff.orb(0xFFF08C, 0.8, 16).moving(1.0, 0.0, 0.0), this.getX() + far * Math.cos(angle), this.getY() + up, this.getZ() + far * Math.sin(angle), -far * Math.cos(angle) / 16.0, 0.05, -far * Math.sin(angle) / 16.0);
            }
        } else if (this.tickCount == BLAST) embers(this.level(), this.position(), 10);
        else if (this.tickCount > BLAST && this.random.nextFloat() < 0.1F) {
            double angle = this.random.nextFloat() * Mth.TWO_PI, far = this.random.nextFloat() * 0.7;
            this.level().addParticle(ParticleTypes.LARGE_SMOKE, this.getX() + far * Math.cos(angle), this.getY() + 0.1, this.getZ() + far * Math.sin(angle), 0.0, 0.0, 0.0);
        }
    }

    /** Labaredas saindo em roda e pingos de lava. */
    static void embers(Level level, Vec3 at, int amount) {
        for (int i = 0; i < amount; i++) {
            double angle = i * Mth.TWO_PI / amount;
            level.addParticle(ParticleTypes.FLAME, at.x, at.y + 0.1, at.z, 0.1 * Math.cos(angle), level.getRandom().nextFloat() * 0.08, 0.1 * Math.sin(angle));
            if (i % 2 == 0) level.addParticle(ParticleTypes.LAVA, at.x, at.y + 0.1, at.z, 0.0, 0.0, 0.0);
        }
    }
}
