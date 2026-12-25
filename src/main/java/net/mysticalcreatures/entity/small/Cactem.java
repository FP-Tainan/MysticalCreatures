package net.mysticalcreatures.entity.small;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.SmallItems;
import org.jspecify.annotations.Nullable;

/**
 * O cactem, povo de cacto do deserto. Os guerreiros atiram lanças em quem mexe com um deles; o ancião foge da briga, cura os feridos em
 * volta e troca um totem da imortalidade por um presente. Sem ancião por perto, um dos guerreiros vira o novo.
 */
public final class Cactem extends SmallCreature {
    private static final int ELDER = NEXT, BARE = NEXT << 1, DEALING = NEXT << 2, ARMED = NEXT << 3;
    /** Até onde o grupo conta como um só, e até onde vai a cura. */
    private static final double KIN = 32.0, MERCY = 16.0, SHOT = 16.0, SCARED = 7.0;
    private static final int THROW_REST = 60, DEAL = 54, RELEASE = 8, CAST = 20;
    private int wait, spell, deal, orphans, strafe;
    private boolean left;
    private @Nullable ItemEntity gift;

    public Cactem(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.3) {
            @Override
            public boolean canUse() {
                return Cactem.this.isBaby() && super.canUse();
            }
        });
        this.goalSelector.addGoal(5, new RandomStrollGoal(this, 0.9) {
            @Override
            public boolean canUse() {
                return !Cactem.this.isBusy() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !Cactem.this.isBusy() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, Cactem.class).setAlertOthers());
    }

    private boolean isBusy() {
        return this.getTarget() != null || this.deal > 0 || this.gift != null;
    }

    public boolean isElder() {
        return this.marked(ELDER);
    }

    public void setElder(boolean elder) {
        this.mark(ELDER, elder);
    }

    @Override
    protected float youngHealth() {
        return 20.0F;
    }

    /** Um em cada quatro nasce ancião, e um em cada dez, criança. */
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setElder(this.random.nextInt(4) == 0);
        if (!this.isElder() && reason != EntitySpawnReason.SPAWN_ITEM_USE && this.random.nextInt(10) == 0) this.setAge(-CHILDHOOD);
        return data;
    }

    @Override
    protected @Nullable String lootName() {
        return this.isBaby() ? "" : this.isElder() ? "cactem_elder" : null;
    }

    private List<Cactem> kin(double range) {
        return this.level().getEntitiesOfClass(Cactem.class, this.getBoundingBox().inflate(range), other -> other != this && other.isAlive());
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected boolean holds(MowzAnim anim) {
        return anim == MowzAnim.CACTEM_HEAL;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        LivingEntity target = this.getTarget();
        if (target != null && (!huntable(target) || this.isBaby() || this.distanceTo(target) > 40.0F)) this.setTarget(target = null);
        this.mark(ARMED, target != null && !this.isElder());
        if (this.wait > 0) this.wait--;
        if (this.wait < 20) this.mark(BARE, false);
        if (this.spell > 0) this.spell--;
        if (this.isBaby()) {
            this.tag(level);
            return;
        }
        if (this.isElder()) this.lead(level, target);
        else {
            if (target != null) this.fight(target);
            else this.tag(level);
            if (this.tickCount % 100 == 0) this.succeed();
        }
    }

    /** Longe demais do ancião, volta para perto dele. */
    private void tag(ServerLevel level) {
        if ((this.tickCount + this.getId()) % 40 != 0 || !this.navigation.isDone()) return;
        Cactem elder = null;
        for (Cactem other : this.kin(KIN)) if (other.isElder() && (elder == null || this.distanceToSqr(other) < this.distanceToSqr(elder))) elder = other;
        if (elder != null && this.distanceTo(elder) > 20.0F) this.navigation.moveTo(elder, 1.1);
    }

    /** Há quinze segundos sem ancião por perto: o mais velho dos guerreiros passa a ser. */
    private void succeed() {
        List<Cactem> kin = this.kin(KIN);
        if (kin.stream().anyMatch(Cactem::isElder)) {
            this.orphans = 0;
            return;
        }
        if (++this.orphans < 3 || kin.stream().anyMatch(other -> !other.isBaby() && other.getId() < this.getId())) return;
        this.orphans = 0;
        this.setElder(true);
        this.setTarget(null);
        this.playSound(net.minecraft.sounds.SoundEvents.ENCHANTMENT_TABLE_USE, 0.6F, 1.4F);
    }

    /** Anda de lado a meia distância e atira a lança a cada três segundos. */
    private void fight(LivingEntity target) {
        boolean sees = this.getSensing().hasLineOfSight(target);
        float far = this.distanceTo(target);
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (sees && far < SHOT - 2.0) {
            this.navigation.stop();
            if (++this.strafe >= 20) {
                this.strafe = 0;
                if (this.random.nextInt(3) == 0) this.left = !this.left;
            }
            this.getMoveControl().strafe(far < 6.0F ? -0.5F : far > 11.0F ? 0.5F : 0.0F, this.left ? 0.5F : -0.5F);
            this.face(target, 30.0F);
        } else if (this.tickCount % 10 == 0) {
            this.navigation.moveTo(target, 1.2);
        }
        if (this.wait > 0 || !sees || far > SHOT || !this.idle()) return;
        this.wait = THROW_REST;
        this.animate(MowzAnim.CACTEM_THROW);
    }

    /** O ancião: foge de quem o ataca, cura os seus e negocia. */
    private void lead(ServerLevel level, @Nullable LivingEntity target) {
        if (this.deal > 0) {
            this.navigation.stop();
            if (--this.deal == 0) this.pay(level);
            return;
        }
        if (this.spell == 0 && this.idle() && this.tickCount % 10 == 0 && this.kin(MERCY).stream().anyMatch(other -> other.getHealth() <= other.getMaxHealth() * 0.5F)) {
            this.navigation.stop();
            this.animate(MowzAnim.CACTEM_HEAL);
            this.spell = 100 + this.random.nextInt(61);
            this.say("cactem_heal", 1.0F, 1.0F);
            return;
        }
        if (!this.idle()) return;
        if (target != null) {
            this.gift = null;
            if (this.distanceTo(target) < SCARED && (this.tickCount % 10 == 0 || this.navigation.isDone())) {
                Vec3 away = DefaultRandomPos.getPosAway(this, 14, 6, target.position());
                if (away != null) this.navigation.moveTo(away.x, away.y, away.z, 1.4);
            }
            return;
        }
        if (this.gift != null && !this.gift.isAlive()) this.gift = null;
        if (this.gift == null) {
            if (this.tickCount % 10 != 0) return;
            this.gift = level.getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(8.0), item -> item.getItem().is(Items.TOTEM_OF_UNDYING) && !item.hasPickUpDelay()).stream().findFirst().orElse(null);
            if (this.gift == null) return;
        }
        if (this.distanceToSqr(this.gift) > 2.5) {
            if (this.tickCount % 10 == 0 || this.navigation.isDone()) this.navigation.moveTo(this.gift, 0, 1.1);
            return;
        }
        ItemStack left = this.gift.getItem().copy();
        left.shrink(1);
        if (left.isEmpty()) this.gift.discard();
        else this.gift.setItem(left);
        this.gift = null;
        this.accept();
    }

    /** Recebeu o totem e o examina. */
    public void accept() {
        this.navigation.stop();
        this.deal = DEAL;
        this.mark(DEALING, true);
        this.say("cactem_idle", 1.0F, 1.2F);
    }

    /** Dá em troca esmeraldas, o livro de cura ou, por azar, um arbusto seco. */
    private void pay(ServerLevel level) {
        this.mark(DEALING, false);
        float luck = this.random.nextFloat();
        ItemStack thanks = luck < 0.2F ? new ItemStack(Items.EMERALD, 15 + this.random.nextInt(10)) : new ItemStack(luck < 0.7F ? SmallItems.HEAL_SPELL_BOOK_1 : Items.DEAD_BUSH);
        Player near = level.getNearestPlayer(this, 16.0);
        BehaviorUtils.throwItem(this, thanks, near != null ? near.position() : this.position().add(this.getForward()));
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        if (anim == MowzAnim.CACTEM_THROW && tick == RELEASE && target != null) {
            this.mark(BARE, true);
            CactemSpear.hurl(level, this, target);
        } else if (anim == MowzAnim.CACTEM_HEAL && tick == CAST) {
            for (Cactem other : this.level().getEntitiesOfClass(Cactem.class, this.getBoundingBox().inflate(MERCY), LivingEntity::isAlive)) {
                other.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1), this);
                level.sendParticles(SmallEffects.CACTEM_HEAL, other.getX(), other.getY(0.6), other.getZ(), 8, 0.4, 0.4, 0.4, 0.02);
            }
        }
    }

    // ---------------------------------------------------------------- desenho

    @Override
    protected String pose() {
        if (this.marked(DEALING)) return "admire";
        if (this.moves()) return "walk";
        return (this.tickCount / 160 + this.getId()) % 4 == 0 ? "idle2" : "idle";
    }

    /** Não cruza, mas a tribo tem filhotes. */
    @Override
    protected boolean raisesYoung() {
        return true;
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.form = !this.isBaby() && this.isElder() ? 2 : 0;
        look.saint.over = this.marked(ARMED) && this.idle() ? "aim" : null;
        look.carrying = this.marked(DEALING);
        look.saint.armed = !this.marked(BARE);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Elder", this.isElder());
        // quem fecha o mundo no meio da troca não perde o totem
        output.putInt("Deal", this.deal);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setElder(input.getBooleanOr("Elder", false));
        this.deal = input.getIntOr("Deal", 0);
        this.mark(DEALING, this.deal > 0);
    }
}
