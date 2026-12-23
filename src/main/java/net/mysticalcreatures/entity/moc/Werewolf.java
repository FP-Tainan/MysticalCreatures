package net.mysticalcreatures.entity.moc;

import java.util.Optional;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * O lobisomem: de dia é uma pessoa que foge de briga; de noite vira lobo, e só a prata o fere de verdade. O lobo de fogo
 * não queima e põe fogo em quem morde.
 */
public class Werewolf extends MocCreature {
    private static final EntityDataAccessor<Boolean> HUMAN = SynchedEntityData.defineId(Werewolf.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HUNCHED = SynchedEntityData.defineId(Werewolf.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CHANGING = SynchedEntityData.defineId(Werewolf.class, EntityDataSerializers.BOOLEAN);
    /** As armas de prata, que o ferem de verdade. */
    public static final TagKey<Item> SILVER = TagKey.create(Registries.ITEM, MysticalCreatures.id("silver_weapons"));
    public static final int FIRE = 3;
    private static final String[] HUMANS = {"moc/were_dude", "moc/were_human", "moc/were_oldie", "moc/were_woman"};
    private static final String[] FLAMES = {"moc/wolf_fire1", "moc/wolf_fire2", "moc/wolf_fire3"};
    /** Os passos da virada, um a cada três ticks em média. */
    public static final int CHANGE_STEPS = 30;
    private int change;

    public Werewolf(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(3, new LeapAtTargetGoal(this, 0.4F));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HUMAN, false);
        builder.define(HUNCHED, false);
        builder.define(CHANGING, false);
    }

    public boolean isHuman() {
        return this.entityData.get(HUMAN);
    }

    public boolean isChanging() {
        return this.entityData.get(CHANGING);
    }

    /** Nasce já na forma da hora. */
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData data) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data);
        this.setHuman(!level.getLevel().isDarkOutside());
        return result;
    }

    /** A forma, com a vida e a velocidade dela. */
    public void setHuman(boolean human) {
        this.entityData.set(HUMAN, human);
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(human ? 15.0 : kind().health);
        this.setHealth(this.getMaxHealth());
        this.setHunched(false);
        if (human) this.setTarget(null);
    }

    private void setHunched(boolean hunched) {
        this.entityData.set(HUNCHED, hunched);
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(this.isHuman() ? 0.1 : hunched ? 0.35 : kind().speed);
    }

    @Override
    protected boolean huntsPlayers() {
        return !this.isHuman();
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !this.isHuman() && super.canAttack(target);
    }

    @Override
    public boolean fireImmune() {
        return super.fireImmune() || this.getVariant() == FIRE;
    }

    public void startChange() {
        this.entityData.set(CHANGING, true);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel level) || this.isNoAi() || !this.isAlive()) return;
        if (!this.isChanging() && level.isDarkOutside() == this.isHuman() && this.random.nextInt(250) == 0) this.startChange();
        LivingEntity target = this.getTarget();
        boolean hunched = !this.isHuman() && target != null && this.distanceToSqr(target) > 12.0;
        if (hunched != this.entityData.get(HUNCHED)) this.setHunched(hunched);
        if (!this.isChanging() || this.random.nextInt(3) != 0) return;
        this.change++;
        // a virada dói: o corpo se contorce, sem chegar a matar
        if (this.change % 2 == 0 && this.getHealth() > 2.0F) this.hurtServer(level, this.damageSources().mobAttack(this), 1.0F);
        if (this.change == 10) this.playMoc("were_transform");
        if (this.change > CHANGE_STEPS) this.finishChange(level);
    }

    public void finishChange(ServerLevel level) {
        this.change = 0;
        this.entityData.set(CHANGING, false);
        level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 1.0, this.getZ(), 30, 0.4, 0.6, 0.4, 0.05);
        this.setHuman(!this.isHuman());
    }

    /** Contra o lobo, a arma comum mal arranha: 1 de dano, 6 com um item de prata, 10 com a espada de prata. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (!this.isHuman() && source.getEntity() instanceof Player player) {
            ItemStack weapon = player.getMainHandItem();
            if (weapon.is(SILVER)) damage = weapon.is(ItemTags.SWORDS) ? 10.0F : 6.0F;
            else if (!weapon.isEmpty()) damage = 1.0F;
        }
        if (!super.hurtServer(level, source, damage)) return false;
        if (source.getEntity() instanceof LivingEntity attacker && attacker != this && this.canAttack(attacker)) this.setTarget(attacker);
        return true;
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target) {
        if (this.getVariant() == FIRE) target.igniteForSeconds(10.0F);
    }

    @Override
    protected void dropFromLootTable(ServerLevel level, DamageSource source, boolean playerKilled) {
        Optional<ResourceKey<LootTable>> own = this.getType().getDefaultLootTable();
        if (this.isHuman() && this.getLootTable().equals(own)) {
            this.dropFromLootTable(level, source, playerKilled, ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("entities/werewolf_human")));
        } else {
            super.dropFromLootTable(level, source, playerKilled);
        }
    }

    // a pessoa não resmunga: o som dela não veio com o mod original
    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isHuman() ? null : super.getAmbientSound();
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return this.isHuman() ? mocSound("were_human_hurt") : super.getHurtSound(source);
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return this.isHuman() ? mocSound("were_human_dying") : super.getDeathSound();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("HumanForm", this.isHuman());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        boolean human = input.getBooleanOr("HumanForm", false);
        this.entityData.set(HUMAN, human);
        super.readAdditionalSaveData(input);
    }

    @Override
    public void look(MocLook look, float partialTick) {
        super.look(look, partialTick);
        look.human = this.isHuman();
        look.hunched = this.entityData.get(HUNCHED);
        look.shaking = this.isChanging();
        if (look.human) look.texture = HUMANS[Math.clamp(this.getVariant(), 0, HUMANS.length - 1)];
        else if (this.getVariant() == FIRE) look.texture = FLAMES[this.tickCount / 4 % FLAMES.length];
    }
}
