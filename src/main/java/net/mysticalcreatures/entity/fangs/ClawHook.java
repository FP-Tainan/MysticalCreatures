package net.mysticalcreatures.entity.fangs;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.item.FangItems;
import org.jspecify.annotations.Nullable;

/**
 * O gancho da garra de captura: crava em quem acerta, ou no chão, e espera o puxão do dono. Cada jogador tem um só, que some
 * quando ele guarda a garra, se afasta demais ou demora.
 */
public class ClawHook extends ThrowableProjectile {
    public static final int LIFE = 800, EMPTY_COST = 1, CATCH_COST = 3;
    public static final double RANGE = 40.0;
    /** O número de quem está preso, mais um; zero é ninguém. */
    private static final EntityDataAccessor<Integer> CAUGHT = SynchedEntityData.defineId(ClawHook.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> STUCK = SynchedEntityData.defineId(ClawHook.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> NETHERITE = SynchedEntityData.defineId(ClawHook.class, EntityDataSerializers.BOOLEAN);

    public ClawHook(EntityType<? extends ClawHook> type, Level level) {
        super(type, level);
    }

    public ClawHook(Level level, Player owner, boolean netherite) {
        super(FangEntities.CLAW_HOOK, owner.getX(), owner.getEyeY() - 0.1, owner.getZ(), level);
        this.setOwner(owner);
        this.entityData.set(NETHERITE, netherite);
    }

    /** O gancho que este jogador tem no mundo agora. */
    public static @Nullable ClawHook of(Player player) {
        return player.level().getEntitiesOfClass(ClawHook.class, player.getBoundingBox().inflate(RANGE + 8.0), hook -> hook.getOwner() == player).stream().findFirst().orElse(null);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(CAUGHT, 0);
        builder.define(STUCK, false);
        builder.define(NETHERITE, false);
    }

    public boolean isNetherite() {
        return this.entityData.get(NETHERITE);
    }

    public boolean isStuck() {
        return this.entityData.get(STUCK);
    }

    public boolean hasCaught() {
        return this.entityData.get(CAUGHT) > 0;
    }

    public @Nullable Entity caught() {
        return this.hasCaught() ? this.level().getEntity(this.entityData.get(CAUGHT) - 1) : null;
    }

    /** O golpe da própria garra, e não o do que o dono tiver na outra mão. */
    private float damage() {
        return this.isNetherite() ? 4.0F : 3.0F;
    }

    private boolean isHeld() {
        return this.tickCount <= LIFE && this.getOwner() instanceof Player owner && owner.isAlive() && owner.level() == this.level() && owner.distanceToSqr(this) <= RANGE * RANGE
                && (FangItems.isCatchingClaw(owner.getMainHandItem()) || FangItems.isCatchingClaw(owner.getOffhandItem()));
    }

    @Override
    public void tick() {
        boolean server = !this.level().isClientSide();
        if (server && !this.isHeld()) {
            this.discard();
            return;
        }
        if (this.hasCaught()) {
            Entity caught = this.caught();
            if (caught != null && caught.isAlive()) this.setPos(this.grip(caught));
            else if (server) this.entityData.set(CAUGHT, 0);
        }
        // o bloco em que estava cravado sumiu
        if (server && this.isStuck() && this.level().noCollision(this.getBoundingBox().inflate(0.06))) this.entityData.set(STUCK, false);
        if (this.hasCaught() || this.isStuck()) {
            this.setDeltaMovement(Vec3.ZERO);
            this.baseTick();
        } else {
            super.tick();
        }
    }

    /** Cravado na beira do corpo, do lado do dono. */
    private Vec3 grip(Entity caught) {
        Vec3 middle = new Vec3(caught.getX(), caught.getY(0.5), caught.getZ());
        Entity owner = this.getOwner();
        return owner == null ? middle : middle.add(owner.position().subtract(caught.position()).horizontal().normalize().scale(caught.getBbWidth() * 0.5));
    }

    @Override
    protected float getAirDrag() {
        return 0.93F;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !(entity instanceof Player victim && this.getOwner() instanceof Player owner && !owner.canHarmPlayer(victim));
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!(this.level() instanceof ServerLevel level) || this.hasCaught()) return;
        Entity target = result.getEntity();
        target.hurtServer(level, this.damageSources().thrown(this, this.getOwner()), this.damage());
        this.setDeltaMovement(Vec3.ZERO);
        if (!(target instanceof LivingEntity)) {
            // num barco ou num pedaço do verme roxo não há onde cravar
            this.discard();
        } else if (target.isAlive()) {
            this.entityData.set(CAUGHT, target.getId() + 1);
            this.playSound(SoundEvents.TRIDENT_HIT, 0.6F, 1.4F);
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level().isClientSide()) return;
        this.setDeltaMovement(Vec3.ZERO);
        this.entityData.set(STUCK, true);
        this.playSound(SoundEvents.TRIDENT_HIT_GROUND, 0.5F, 1.4F);
    }

    /** O puxão: fere de novo quem está preso e o atira para onde o dono mira. Devolve o quanto a garra se gasta. */
    public int reel(ServerLevel level, Player owner) {
        Entity caught = this.caught();
        this.discard();
        if (!(caught instanceof LivingEntity target) || !target.isAlive()) return EMPTY_COST;
        target.damageCooldownTime = 0;
        target.hurtServer(level, this.damageSources().thrown(this, owner), this.damage());
        // quem nada empurra, como os chefes, só leva o golpe
        if (target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) < 1.0) {
            Vec3 back = owner.position().subtract(target.position());
            target.setDeltaMovement(owner.getLookAngle().scale(2.0).add(back.normalize()).normalize().scale(1.0 + Math.sqrt(back.length()) * 0.15));
            target.needsSync = true;
        }
        return CATCH_COST;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }
}
