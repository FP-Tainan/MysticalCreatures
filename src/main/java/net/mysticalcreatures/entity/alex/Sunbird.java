package net.mysticalcreatures.entity.alex;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.Lean;
import org.jspecify.annotations.Nullable;

/**
 * O sunbird: voa acima das nuvens e nunca pousa. Quem fica debaixo dele ganha a bênção, que amacia as quedas e empurra o élitro; quem o fere
 * leva a maldição, que o puxa para o chão. O brilho dele queima os mortos-vivos, e um farol aceso o chama.
 */
public final class Sunbird extends AlexCreature {
    private static final ParticleOptions FEATHER = new DustParticleOptions(0xFFD75E, 1.3F);
    /** A altura a que gosta de voar, quanto leva para acender, e quanto fica aceso. */
    private static final double LOW = 230.0, HIGH = 270.0;
    public static final int KINDLES = 20;
    private static final int BURNS = 30, GIFT = 600;
    private static final double FARTHEST = 64.0, ORBIT = 5.0;
    private @Nullable Vec3 course;
    private @Nullable BlockPos beacon;
    private int search = 20, burning;
    private float pitch, pitchBefore;

    public Sunbird(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {}

    @Override
    protected boolean floats() {
        return true;
    }

    public boolean isShining() {
        return this.marked(ACTIVE);
    }

    /** O farol que ele rodeia. */
    public @Nullable BlockPos beacon() {
        return this.beacon;
    }

    private AABB under() {
        return this.getBoundingBox().inflate(15.0, 32.0, 15.0);
    }

    private List<LivingEntity> cursed(ServerLevel level) {
        return level.getEntitiesOfClass(LivingEntity.class, this.under(), other -> other.isAlive() && other.is(beasts("sunbird_scorches")));
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.tickCount % 3 == 0) {
            Vec3 wing = Vec3.directionFromRotation(0.0F, this.yBodyRot + (this.random.nextBoolean() ? 90.0F : -90.0F)).scale(0.4 + this.random.nextDouble() * 3.0);
            level.sendParticles(FEATHER, this.getX() + wing.x, this.getY(0.3), this.getZ() + wing.z, 1, 0.1, 0.1, 0.1, 0.0);
        }
        if (this.tickCount % 100 == 0) this.bless(level);
        this.scorch(level);
        if (--this.search <= 0) {
            this.search = 100 + this.random.nextInt(200);
            this.beacon = this.seekBeacon(level);
        }
        if (this.beacon != null && this.tickCount % 20 == 0 && !isLit(level, this.beacon)) this.beacon = null;
        this.fly();
    }

    private void bless(ServerLevel level) {
        for (Player player : level.getEntitiesOfClass(Player.class, this.under(), player -> !player.isSpectator() && !player.hasEffect(AlexEffects.SUNBIRD_CURSE) && !player.hasEffect(AlexEffects.SUNBIRD_BLESSING))) {
            player.addEffect(new MobEffectInstance(AlexEffects.SUNBIRD_BLESSING, GIFT), this);
        }
        if (!this.isShining() && !this.cursed(level).isEmpty()) this.mark(ACTIVE, true);
    }

    /** Um segundo para acender, e então fogo em todo morto-vivo que ele alcança. */
    private void scorch(ServerLevel level) {
        if (!this.isShining() || this.lean(Lean.SWELL) < KINDLES) {
            this.burning = 0;
            return;
        }
        if (++this.burning > BURNS) {
            this.mark(ACTIVE, false);
            return;
        }
        if (this.burning % 5 != 1) return;
        for (LivingEntity victim : this.cursed(level)) {
            victim.igniteForSeconds(4.0F);
            if (victim.getType() == EntityTypes.PHANTOM) victim.addEffect(new MobEffectInstance(AlexEffects.SUNBIRD_CURSE, 200), this);
        }
    }

    private static boolean isLit(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof BeaconBlockEntity beacon && !beacon.getBeamSections().isEmpty();
    }

    private @Nullable BlockPos seekBeacon(ServerLevel level) {
        BlockPos best = null;
        double least = FARTHEST * FARTHEST;
        int x = SectionPos.blockToSectionCoord(this.getBlockX()), z = SectionPos.blockToSectionCoord(this.getBlockZ()), reach = (int) FARTHEST / 16;
        for (int i = -reach; i <= reach; i++) {
            for (int j = -reach; j <= reach; j++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x + i, z + j);
                if (chunk == null) continue;
                for (BlockEntity block : chunk.getBlockEntities().values()) {
                    if (!(block instanceof BeaconBlockEntity)) continue;
                    BlockPos pos = block.getBlockPos();
                    double across = Mth.square(pos.getX() + 0.5 - this.getX()) + Mth.square(pos.getZ() + 0.5 - this.getZ());
                    if (across >= least || !isLit(level, pos)) continue;
                    best = pos.immutable();
                    least = across;
                }
            }
        }
        return best;
    }

    private void fly() {
        double low = Math.min(LOW, this.level().getMaxY() - 50.0), high = low + HIGH - LOW;
        if (this.beacon != null) {
            double angle = this.tickCount * 0.05 + this.getId();
            Vec3 center = Vec3.atCenterOf(this.beacon);
            double height = Math.max(center.y + 8.0, Math.min(this.getY(), center.y + 24.0));
            this.glide(new Vec3(center.x + Math.cos(angle) * ORBIT, height, center.z + Math.sin(angle) * ORBIT), 0.4, 0.08, 9.0F);
            return;
        }
        if (this.course == null || this.course.distanceToSqr(this.position()) < 9.0 || this.horizontalCollision || this.verticalCollision || this.random.nextInt(200) == 0) {
            this.course = null;
            for (int i = 0; i < 6 && this.course == null; i++) {
                double angle = this.random.nextDouble() * Math.PI * 2.0, out = 16.0 + this.random.nextDouble() * 24.0;
                double up = Math.clamp(low + this.random.nextDouble() * (high - low), this.getY() - 14.0, this.getY() + 14.0);
                Vec3 at = new Vec3(this.getX() + Math.cos(angle) * out, up, this.getZ() + Math.sin(angle) * out);
                if (this.level().hasChunkAt(BlockPos.containing(at)) && this.isOpen(at)) this.course = at;
            }
            // cercado: sobe reto
            if (this.course == null && this.getY() < high) this.course = this.position().add(0.0, 6.0, 0.0);
        }
        if (this.course != null) this.glide(this.course, 0.45, 0.05, 6.0F);
    }

    // ---------------------------------------------------------------- ferido

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && source.getEntity() instanceof LivingEntity foe && foe != this) {
            foe.removeEffect(AlexEffects.SUNBIRD_BLESSING);
            foe.addEffect(new MobEffectInstance(AlexEffects.SUNBIRD_CURSE, GIFT), this);
        }
        return hurt;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {
        this.leans.toward(Lean.SWELL, this.isShining(), 1.0F, KINDLES);
        this.pitchBefore = this.pitch;
        this.pitch += (Math.clamp((float) (this.yo - this.getY()) * Mth.RAD_TO_DEG, -60.0F, 60.0F) - this.pitch) * 0.3F;
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.alex.dip = Mth.lerp(partialTick, this.pitchBefore, this.pitch);
        look.alex.swing = this.lean(Lean.SWELL) / KINDLES;
    }

    @Override
    protected @Nullable String lootName() {
        return "";
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Beacon", BlockPos.CODEC, this.beacon);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.beacon = input.read("Beacon", BlockPos.CODEC).orElse(null);
    }
}
