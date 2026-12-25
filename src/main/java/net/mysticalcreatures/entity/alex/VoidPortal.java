package net.mysticalcreatures.entity.alex;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.ice.BodyPart;
import org.jspecify.annotations.Nullable;

/** O rasgo que o verme do vazio abre, e o que o talhador dele também abre: quem o atravessa sai pelo outro, ou no lugar marcado. */
public final class VoidPortal extends Entity {
    private static final EntityDataAccessor<Direction> SIDE = SynchedEntityData.defineId(VoidPortal.class, EntityDataSerializers.DIRECTION);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(VoidPortal.class, EntityDataSerializers.INT);
    /** Leva isto, em ticks, para abrir e para fechar. */
    public static final int GROW = 20;
    private static final double HALF = 1.5, THICK = 0.3;
    private @Nullable UUID sister;
    private @Nullable Vec3 exit;
    private @Nullable ResourceKey<Level> world;

    public VoidPortal(EntityType<? extends VoidPortal> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.noPhysics = true;
    }

    /** Um rasgo com o centro aqui, virado para este lado, que dura tantos ticks. */
    public static VoidPortal open(ServerLevel level, Vec3 center, Direction side, int life) {
        VoidPortal portal = new VoidPortal(AlexEntities.VOID_PORTAL, level);
        portal.entityData.set(SIDE, side);
        portal.entityData.set(LIFE, life);
        portal.setPos(center);
        level.addFreshEntity(portal);
        portal.sound("void_portal_open");
        return portal;
    }

    /** Quem entra em um sai pelo outro. */
    public static void pair(VoidPortal one, VoidPortal other) {
        one.sister = other.getUUID();
        other.sister = one.getUUID();
    }

    /** Quem entra sai neste lugar, que pode ser de outra dimensão. */
    public void leadTo(ResourceKey<Level> world, Vec3 exit) {
        this.world = world;
        this.exit = exit;
    }

    public Direction side() {
        return this.entityData.get(SIDE);
    }

    public int life() {
        return this.entityData.get(LIFE);
    }

    private void sound(String name) {
        SoundEvent sound = MysticalCreatures.sound("alex." + name);
        if (sound != null) this.level().playSound(null, this.getX(), this.getY(), this.getZ(), sound, SoundSource.HOSTILE, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SIDE, Direction.UP);
        builder.define(LIFE, 200);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (SIDE.equals(accessor)) this.setPos(this.position());
    }

    /** A posição é o centro do rasgo; a caixa acompanha o lado para que ele está virado. */
    @Override
    protected AABB makeBoundingBox(Vec3 at) {
        Direction side = this.entityData == null ? Direction.UP : this.side();
        double x = side.getAxis() == Direction.Axis.X ? THICK : HALF, y = side.getAxis() == Direction.Axis.Y ? THICK : HALF, z = side.getAxis() == Direction.Axis.Z ? THICK : HALF;
        return new AABB(at.x - x, at.y - y, at.z - z, at.x + x, at.y + y, at.z + z);
    }

    @Override
    public void tick() {
        super.tick();
        int life = this.life();
        if (!(this.level() instanceof ServerLevel level)) {
            if (this.random.nextInt(2) == 0) this.level().addParticle(ParticleTypes.PORTAL, this.getRandomX(0.5), this.getRandomY(), this.getRandomZ(0.5), 0.0, 0.0, 0.0);
            return;
        }
        this.entityData.set(LIFE, life - 1);
        if (life == GROW) this.sound("void_portal_close");
        if (life <= 0) {
            this.discard();
            return;
        }
        if (life < GROW || this.tickCount < GROW) return;
        List<Entity> inside = level.getEntities(this, this.getBoundingBox(), VoidPortal::passes);
        for (Entity entity : inside) this.carry(level, entity);
    }

    /** O verme passa por conta própria, e o que sustenta o End não passa. */
    private static boolean passes(Entity entity) {
        return entity.isAlive() && !entity.isSpectator() && !entity.isPassenger() && !entity.isOnPortalCooldown() && !(entity instanceof VoidPortal || entity instanceof BodyPart || entity instanceof VoidWorm || entity instanceof EnderDragon || entity instanceof EndCrystal);
    }

    private void carry(ServerLevel level, Entity entity) {
        if (this.sister != null) {
            if (!(level.getEntity(this.sister) instanceof VoidPortal other)) return;
            Vec3 way = new Vec3(other.side().step()), at = other.position().add(way.scale(0.9));
            double sink = other.side() == Direction.UP ? 0.0 : other.side() == Direction.DOWN ? entity.getBbHeight() : entity.getBbHeight() * 0.5;
            entity.setPortalCooldown(40);
            entity.teleportTo(at.x, at.y - sink, at.z);
            entity.setDeltaMovement(way.scale(0.5));
            entity.needsSync = true;
            other.sound("void_portal_close");
        } else if (this.exit != null) {
            ServerLevel to = this.world == null ? level : level.getServer().getLevel(this.world);
            if (to == null) return;
            entity.setPortalCooldown(200);
            entity.teleportTo(to, this.exit.x, this.exit.y, this.exit.z, Set.of(), entity.getYRot(), entity.getXRot(), true);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.store("Side", Direction.CODEC, this.side());
        output.putInt("Life", this.life());
        output.storeNullable("Sister", UUIDUtil.CODEC, this.sister);
        output.storeNullable("Exit", Vec3.CODEC, this.exit);
        output.storeNullable("World", ResourceKey.codec(Registries.DIMENSION), this.world);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(SIDE, input.read("Side", Direction.CODEC).orElse(Direction.UP));
        this.entityData.set(LIFE, input.getIntOr("Life", 0));
        this.sister = input.read("Sister", UUIDUtil.CODEC).orElse(null);
        this.exit = input.read("Exit", Vec3.CODEC).orElse(null);
        this.world = input.read("World", ResourceKey.codec(Registries.DIMENSION)).orElse(null);
    }
}
