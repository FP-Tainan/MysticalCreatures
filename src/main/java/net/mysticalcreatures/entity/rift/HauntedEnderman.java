package net.mysticalcreatures.entity.rift;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import org.jspecify.annotations.Nullable;

/** Os que mordem e os que carregam outros dentro: o do End atira longe quem morde, o do deserto solta escaravelhos ao morrer e o das almas, espíritos. */
public final class HauntedEnderman extends RiftEnderman {
    /** Metade das mordidas do enderman do End atira a vítima longe. */
    private static final float HURL = 0.5F;

    public HauntedEnderman(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    private boolean bites() {
        return this.kind().ice != Kind.Ice.DESERT_ENDERMAN;
    }

    @Override
    protected @Nullable MowzAnim blow() {
        return this.bites() ? MowzAnim.RIFT_BITE : super.blow();
    }

    @Override
    protected void sting(ServerLevel level, LivingEntity victim) {
        super.sting(level, victim);
        if (!this.bites()) return;
        this.playSound(SoundEvents.PHANTOM_BITE, 2.0F, 0.95F + this.random.nextFloat() * 0.1F);
        if (this.kind().ice == Kind.Ice.END_ENDERMAN && this.random.nextFloat() < HURL) Rifts.hurl(level, victim, 24);
    }

    @Override
    public void die(DamageSource source) {
        LivingEntity prey = this.getTarget();
        boolean first = !this.isRemoved() && !this.dead;
        super.die(source);
        if (!first || !(this.level() instanceof ServerLevel level) || this.kind().ice == Kind.Ice.END_ENDERMAN) return;
        boolean spirits = this.bites();
        for (int i = 0; i < 3; i++) {
            if (!(Kind.byId(spirits ? "spirit" : "scarab").type().create(level, EntitySpawnReason.TRIGGERED) instanceof Creature tenant)) return;
            tenant.snapTo(this.getX(), this.getY() + (spirits ? 2.0 : 0.0), this.getZ(), this.random.nextFloat() * 360.0F, 0.0F);
            if (spirits) tenant.setDeltaMovement((this.random.nextDouble() - 0.5) * 0.3, 0.5, (this.random.nextDouble() - 0.5) * 0.3);
            level.addFreshEntity(tenant);
            tenant.setTarget(prey);
        }
        level.sendParticles(spirits ? ParticleTypes.SOUL : ParticleTypes.LARGE_SMOKE, this.getX(), this.getY(0.4), this.getZ(), 10, 0.3, 0.6, 0.3, 0.05);
    }
}
