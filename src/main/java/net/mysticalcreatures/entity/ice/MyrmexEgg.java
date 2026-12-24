package net.mysticalcreatures.entity.ice;

import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.item.MyrmexItems;
import org.jspecify.annotations.Nullable;

/** O ovo de myrmex: longe do céu aberto, choca e solta a larva da casta que já estava escrita nele. */
public final class MyrmexEgg extends Entity {
    /** Quanto tempo leva, debaixo de um teto. */
    public static final int HATCHING = 3000;
    private static final EntityDataAccessor<Integer> CASTE = SynchedEntityData.defineId(MyrmexEgg.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> JUNGLE = SynchedEntityData.defineId(MyrmexEgg.class, EntityDataSerializers.BOOLEAN);

    public enum Caste {
        WORKER, SOLDIER, ROYAL, SENTINEL, QUEEN;

        public String id() {
            return "myrmex_" + this.name().toLowerCase(Locale.ROOT);
        }

        public static Caste of(int ordinal) {
            return values()[Math.clamp(ordinal, 0, values().length - 1)];
        }
    }

    private int age;
    private @Nullable UUID hive, keeper;

    public MyrmexEgg(EntityType<? extends MyrmexEgg> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    /** A casta, a raça e a colônia; só antes de ele entrar no mundo. */
    public void write(Caste caste, boolean jungle, @Nullable UUID hive) {
        this.entityData.set(CASTE, caste.ordinal());
        this.entityData.set(JUNGLE, jungle);
        this.hive = hive;
    }

    /** Põe um ovo no mundo; o de rainha guarda quem o pôs ali, a quem a colônia dela vai obedecer. */
    public static MyrmexEgg lay(ServerLevel level, Vec3 at, Caste caste, boolean jungle, @Nullable UUID hive, @Nullable Player keeper) {
        MyrmexEgg egg = new MyrmexEgg(IceEntities.MYRMEX_EGG, level);
        egg.write(caste, jungle, hive);
        egg.keeper = keeper == null ? null : keeper.getUUID();
        egg.setPos(at);
        level.addFreshEntity(egg);
        return egg;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(CASTE, 0);
        builder.define(JUNGLE, false);
    }

    public Caste caste() {
        return Caste.of(this.entityData.get(CASTE));
    }

    public boolean isJungle() {
        return this.entityData.get(JUNGLE);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.isPassenger()) return;
        this.applyGravity();
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().multiply(0.5, 0.98, 0.5));
        this.applyEffectsFromBlocks();
        if (!(this.level() instanceof ServerLevel level) || level.canSeeSky(this.blockPosition())) return;
        if (++this.age >= HATCHING) this.hatch(level);
    }

    @Override
    protected double getDefaultGravity() {
        return 0.08;
    }

    private void hatch(ServerLevel level) {
        if (!(Kind.byId(this.caste().id()).type().create(level, EntitySpawnReason.BREEDING) instanceof Myrmex larva)) return;
        Hive near = this.hive == null && this.caste() != Caste.QUEEN ? Hives.of(level).nearest(this.blockPosition(), 64.0) : null;
        larva.setVariant(this.isJungle() ? Myrmex.JUNGLE : Myrmex.DESERT);
        larva.setStage(Myrmex.Stage.LARVA);
        larva.join(this.hive != null ? this.hive : near != null && near.nest().jungle() == this.isJungle() ? near.id() : null);
        if (larva instanceof MyrmexQueen queen) queen.setKeeper(this.keeper);
        larva.snapTo(this.getX(), this.getY(), this.getZ(), this.random.nextFloat() * 360.0F, 0.0F);
        if (this.hasCustomName()) larva.setCustomName(this.getCustomName());
        level.addFreshEntity(larva);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.TURTLE_EGG_HATCH, this.getSoundSource(), 1.0F, 0.8F);
        this.discard();
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /** Só um golpe de alguém o tira do lugar, e ele volta a ser item; a colônia de onde ele saiu não gosta. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.isRemoved() || source.is(DamageTypes.IN_WALL) || source.getEntity() == null && !source.isCreativePlayer()) return false;
        if (this.hive != null && source.getEntity() instanceof Player thief && !thief.hasInfiniteMaterials()) {
            Hive robbed = Hives.of(level).get(this.hive);
            if (robbed != null) robbed.regard(thief, -5);
        }
        if (!source.isCreativePlayer()) this.spawnAtLocation(level, this.getPickResult());
        this.discard();
        return true;
    }

    @Override
    public ItemStack getPickResult() {
        return MyrmexItems.egg(this.isJungle(), this.caste());
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Caste", this.caste().ordinal());
        output.putBoolean("Jungle", this.isJungle());
        output.putInt("Age", this.age);
        output.storeNullable("Hive", UUIDUtil.CODEC, this.hive);
        output.storeNullable("Keeper", UUIDUtil.CODEC, this.keeper);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(CASTE, Caste.of(input.getIntOr("Caste", 0)).ordinal());
        this.entityData.set(JUNGLE, input.getBooleanOr("Jungle", false));
        this.age = input.getIntOr("Age", 0);
        this.hive = input.read("Hive", UUIDUtil.CODEC).orElse(null);
        this.keeper = input.read("Keeper", UUIDUtil.CODEC).orElse(null);
    }
}
