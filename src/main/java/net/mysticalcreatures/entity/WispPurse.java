package net.mysticalcreatures.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A bolsa que o fogo-fátuo deixa ao morrer (Legendary Creatures): cai devagar, tem 1 de vida e guarda o XP do fogo-fátuo
 * (30, 80 ou 240), que sai quando o jogador a estoura. Usa a textura e o brilho do fogo-fátuo que a deixou.
 */
public class WispPurse extends Mob {
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(WispPurse.class, EntityDataSerializers.INT);
    /** Textura de cada variante, na ordem do {@link net.mysticalcreatures.Kind#purse}. */
    public static final String[] VARIANTS = {"wisp", "nether_wisp", "ender_wisp"};
    private static final int[] XP = {30, 80, 240};

    /** Tick (no relógio da bolsa) em que ela tocou o chão; -1 enquanto cai. Só para a animação. */
    private int landedAt = -1;

    public WispPurse(EntityType<? extends WispPurse> type, Level level) {
        super(type, level);
        this.xpReward = XP[0];
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.FOLLOW_RANGE, 0.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.0)
                // cai devagar, como a do original
                .add(Attributes.GRAVITY, 0.005);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VARIANT, 0);
    }

    public int getVariant() {
        return this.entityData.get(VARIANT);
    }

    public void setVariant(int variant) {
        int v = Math.clamp(variant, 0, VARIANTS.length - 1);
        this.entityData.set(VARIANT, v);
        this.xpReward = XP[v];
    }

    /** XP que a bolsa guarda. */
    public int xp() {
        return this.xpReward;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Variant", this.getVariant());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setVariant(input.getIntOr("Variant", 0));
    }

    /** Não se machuca caindo nem se afoga. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypes.FALL) || source.is(DamageTypes.DROWN)) return false;
        return super.hurtServer(level, source, damage);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.onGround()) this.landedAt = -1;
        else if (this.landedAt < 0) this.landedAt = this.tickCount;
    }

    /** Segundos da animação atual: caindo, desde que nasceu; no chão, desde que pousou. */
    public float animationSeconds(float partialTick) {
        int start = this.landedAt >= 0 ? this.landedAt : 0;
        return (this.tickCount - start + partialTick) / 20.0F;
    }
}
