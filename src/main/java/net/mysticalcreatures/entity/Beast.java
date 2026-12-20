package net.mysticalcreatures.entity;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/**
 * O que as feras do Luminous Beasts fazem além de andar, contado em ticks de jogo no servidor: o golpe em área com
 * atraso e a trava de 30 ticks em que a fera fica parada depois dele, o combo e o fôlego do yeti, as trocas de maldição
 * da múmia, as Sombras e o sumiço do stalker, a mordida do crocodilo, o ouro do ent dourado e o tiro das Sombras.
 */
public final class Beast {
    /** Trava depois de cada golpe: o contador do original vai até 30 antes de soltar a fera. */
    public static final int LOCK = 30;
    /** Modificador que para a fera (velocidade −100%) enquanto ela golpeia, troca de maldição ou some. */
    public static final Identifier STOP = MysticalCreatures.id("beast_stop");
    /** A pancada do yeti no 4º golpe: atraso, raio, duração da animação e o tempo parado (a lentidão do original). */
    private static final int HEAVY_DELAY = 20, HEAVY_ACTION = 35, HEAVY_HOLD = 40;
    private static final double HEAVY_RADIUS = 5.0;
    /** A troca de maldição da múmia: a cura sai 25 ticks depois do começo e a animação dura 45. */
    private static final int CHANGE_HEAL = 25, CHANGE_TICKS = 45;
    /** Fôlego do yeti: tiros a 30, 50 e 70 ticks; a cara volta a 90 e o golpe em área a 110. */
    private static final int[] BREATH_SHOTS = {30, 50, 70};
    private static final int BREATH_FACE = 90, BREATH_TICKS = 110;
    /** O stalker fica invisível e parado por 80 ticks depois de um golpe que acerta (metade das vezes). */
    private static final int VANISH_TICKS = 80;

    private final Creature mob;
    private final Kind kind;
    private int lockLeft;
    private int holdLeft;
    private int hitLeft;
    private int actionLeft;
    private boolean heavy;
    /** Golpes leves seguidos do yeti; o 4º é a pancada. */
    private int stage;
    private @Nullable LivingEntity victim;
    private @Nullable Vec3 victimAt;
    /** Fases já feitas, uma por bit. */
    private int phasesDone;
    /** Ticks da fase em curso (fôlego do yeti, troca da múmia); 0 = nenhuma. */
    private int phaseTicks;
    private int vanishLeft;
    /** Faixas de 25 de vida do ent dourado que já soltaram ouro, uma por bit. */
    private int goldDone;

    Beast(Creature mob) {
        this.mob = mob;
        this.kind = mob.kind();
    }

    // ---------------------------------------------------------------- golpe

    /** O golpe do MeleeAttackGoal do original: começa o golpe em área ou, sem ele (a múmia, o yeti no fôlego), bate normal. */
    void attack(ServerLevel level, LivingEntity target) {
        if (this.lockLeft > 0) return;
        // a múmia não bate enquanto troca de maldição
        if (this.kind.beast == Kind.Beast.MUMMY && this.phaseTicks > 0) return;
        Kind.Area area = this.kind.area;
        if (area == null || this.breathing()) {
            this.mob.swingForAttack(InteractionHand.MAIN_HAND);
            this.mob.doHurtTarget(level, target);
            return;
        }
        this.lockLeft = LOCK;
        this.victim = target;
        this.victimAt = target.position();
        if (this.kind.beast == Kind.Beast.YETI && this.stage == 3) {
            this.stage = 0;
            this.heavy = true;
            this.hitLeft = HEAVY_DELAY;
            this.holdLeft = HEAVY_HOLD;
            this.startAction(Creature.Action.ATTACK, HEAVY_ACTION);
        } else {
            if (this.kind.beast == Kind.Beast.YETI) this.stage++;
            this.heavy = false;
            this.hitLeft = area.delay();
            String role = area.roles().get(this.mob.getRandom().nextInt(area.roles().size()));
            this.startAction(Creature.Action.byRole(role), LOCK);
        }
    }

    private void startAction(Creature.Action action, int ticks) {
        this.mob.setAction(action);
        this.actionLeft = ticks;
    }

    /** O dano do golpe em curso: todo ser vivo no raio, menos quem segura com o escudo. */
    private void hit(ServerLevel level) {
        Kind.Area area = this.kind.area;
        if (area == null || !this.mob.isAlive()) return;
        float damage = (float) this.mob.getAttributeValue(Attributes.ATTACK_DAMAGE);
        // sem fonte direta: como no original, o escudo não segura pela frente o que passa por ele
        DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
                .getOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, MysticalCreatures.id(area.damage()))), null, this.mob);
        if (this.kind.beast == Kind.Beast.GILDED) {
            this.gildedHit(level, source);
            return;
        }
        Vec3 center = this.mob.position();
        double radius = this.heavy ? HEAVY_RADIUS : area.radius();
        boolean landed = false;
        boolean victimHit = false;
        List<LivingEntity> around = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius), e -> e != this.mob && e.isAlive()));
        for (LivingEntity other : around) {
            double dx = other.getX() - center.x, dz = other.getZ() - center.z;
            double scale = 1.0 / (Math.max(Math.abs(dx), Math.abs(dz)) + 1.0);
            if (other.isBlocking()) {
                if (this.heavy) {
                    launch(other, dx * scale * 2.0, 0.2, dz * scale * 2.0);
                    other.hurtServer(level, source, damage / 4.0F);
                }
                block(level, other, damage, area.shieldTicks());
                continue;
            }
            if (this.heavy) launch(other, dx * scale * 3.3, 0.4, dz * scale * 3.3);
            other.hurtServer(level, source, damage);
            landed = true;
            if (other == this.victim) victimHit = true;
            if (this.kind.beast == Kind.Beast.GATOR) {
                level.playSound(null, other.getX(), other.getY(), other.getZ(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.NEUTRAL, 1.0F, 0.5F);
            } else if (!this.heavy) {
                level.playSound(null, other.getX(), other.getY(), other.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.NEUTRAL, 1.0F, 0.5F);
                level.playSound(null, other.getX(), other.getY(), other.getZ(), SoundEvents.RAVAGER_ATTACK, SoundSource.NEUTRAL, 1.0F, 0.5F);
            }
            // a Escuridão do stalker pega em todos; o veneno do crocodilo, só no alvo
            if (this.kind.hitEffect != null && this.kind.beast != Kind.Beast.GATOR && this.mob.getRandom().nextFloat() < this.kind.hitEffectChance) {
                other.addEffect(new MobEffectInstance(this.kind.hitEffect, this.kind.hitEffectTicks, 0), this.mob);
            }
        }
        if (this.heavy) {
            level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 1.0F, 0.5F);
            level.playSound(null, center.x, center.y, center.z, SoundEvents.RAVAGER_ATTACK, SoundSource.NEUTRAL, 1.0F, 0.5F);
            level.sendParticles(ParticleTypes.SNOWFLAKE, center.x, center.y, center.z, 65, 1.5, 0.7, 1.5, 0.1);
            level.sendParticles(ParticleTypes.CLOUD, center.x, center.y, center.z, 65, 1.5, 0.7, 1.5, 0.1);
        }
        // a mordida do crocodilo envenena (ou deixa lento) e joga o alvo para cima
        if (this.kind.beast == Kind.Beast.GATOR && victimHit && this.victim != null && this.victim.isAlive()) {
            if (this.kind.hitEffect != null && this.mob.getRandom().nextFloat() < this.kind.hitEffectChance) {
                this.victim.addEffect(new MobEffectInstance(this.kind.hitEffect, this.kind.hitEffectTicks, 0), this.mob);
            }
            if (this.mob.getRandom().nextFloat() < 0.6F) launch(this.victim, this.victim.getDeltaMovement().x, this.victim.getDeltaMovement().y + 0.7, this.victim.getDeltaMovement().z);
        }
        if (this.kind.beast == Kind.Beast.STALKER && landed && this.mob.getRandom().nextBoolean()) this.vanish(level);
    }

    /** O golpe do ent dourado: 12 no alvo, se ainda houver jogador perto de onde ele estava, e o escudo segura. */
    private void gildedHit(ServerLevel level, DamageSource source) {
        if (this.victim == null || this.victimAt == null || !this.victim.isAlive()) return;
        if (level.getEntitiesOfClass(Player.class, AABB.ofSize(this.victimAt, 4.0, 4.0, 4.0), e -> true).isEmpty()) return;
        if (this.victim.isBlocking()) {
            block(level, this.victim, 12.0F, 0);
            return;
        }
        this.victim.hurtServer(level, source, 12.0F);
        level.playSound(null, this.victim.getX(), this.victim.getY(), this.victim.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.NEUTRAL, 1.0F, 0.5F);
        level.playSound(null, this.victim.getX(), this.victim.getY(), this.victim.getZ(), SoundEvents.RAVAGER_ATTACK, SoundSource.NEUTRAL, 1.0F, 0.5F);
    }

    /** O escudo segurou: som de bloqueio, o escudo perde o dano em durabilidade e, no jogador, fica sem uso por um tempo. */
    private static void block(ServerLevel level, LivingEntity other, float damage, int shieldTicks) {
        level.playSound(null, other.getX(), other.getY(), other.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.NEUTRAL, 1.0F, 0.5F);
        ItemStack shield = other.getUseItem();
        InteractionHand hand = other.getUsedItemHand();
        if (other instanceof Player player) {
            if (shieldTicks > 0) player.getCooldowns().addCooldown(shield, shieldTicks);
            shield.hurtAndBreak((int) Math.floor(damage), other, hand);
            player.stopUsingItem();
        } else {
            shield.hurtAndBreak((int) Math.floor(damage), other, hand);
        }
    }

    /** Joga longe pela velocidade (o empurrão do original, que não olha a resistência). */
    private static void launch(Entity entity, double x, double y, double z) {
        entity.setDeltaMovement(x, y, z);
        entity.needsSync = true;
    }

    /** O stalker some (invisível e parado) e, metade das vezes, salta para trás. */
    private void vanish(ServerLevel level) {
        this.vanishLeft = VANISH_TICKS;
        this.holdLeft = Math.max(this.holdLeft, VANISH_TICKS);
        this.mob.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, VANISH_TICKS, 0, false, false));
        level.sendParticles(ParticleTypes.POOF, this.mob.getX(), this.mob.getY(), this.mob.getZ(), 45, 1.0, 2.0, 1.0, 0.0);
        if (this.mob.getRandom().nextBoolean()) {
            Vec3 look = this.mob.getLookAngle();
            launch(this.mob, look.x * -2.5, 0.1, look.z * -2.5);
            this.mob.addEffect(new MobEffectInstance(MobEffects.SPEED, VANISH_TICKS, 0, false, false));
        }
    }

    // ---------------------------------------------------------------- fases

    /** No fôlego, o yeti atira em vez de golpear em área e não passeia. */
    boolean breathing() {
        return this.kind.beast == Kind.Beast.YETI && this.phaseTicks > 0;
    }

    /** Parada: trocando de maldição, no fôlego do yeti ou sumida. */
    boolean busy() {
        return this.phaseTicks > 0 || this.vanishLeft > 0;
    }

    private void checkPhases(ServerLevel level) {
        for (int i = 0; i < this.kind.phases.length; i++) {
            if ((this.phasesDone & 1 << i) == 0 && this.mob.getHealth() <= this.kind.phases[i]) {
                this.phasesDone |= 1 << i;
                this.startPhase(level);
                return;
            }
        }
    }

    private void startPhase(ServerLevel level) {
        switch (this.kind.beast) {
            case YETI -> {
                this.phaseTicks = 1;
                this.mob.setSkin(1);
            }
            case MUMMY -> {
                this.phaseTicks = 1;
                this.startAction(Creature.Action.CHANGE, CHANGE_TICKS);
                this.holdLeft = Math.max(this.holdLeft, CHANGE_TICKS);
                level.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), SoundEvents.HUSK_AMBIENT, SoundSource.NEUTRAL, 1.0F, 1.0F);
            }
            case STALKER -> {
                if (this.kind.minion == null) return;
                for (int i = 0; i < 2; i++) {
                    Creature minion = Kind.byId(this.kind.minion).type().spawn(level, this.mob.blockPosition(), EntitySpawnReason.MOB_SUMMONED);
                    if (minion != null) minion.setYRot(this.mob.getRandom().nextFloat() * 360.0F);
                }
            }
            default -> { }
        }
    }

    private void tickPhase(ServerLevel level) {
        int t = ++this.phaseTicks;
        if (this.kind.beast == Kind.Beast.YETI) {
            for (int shot : BREATH_SHOTS) if (t == shot + 1) this.breathShot(level);
            if (t == BREATH_FACE + 1) this.mob.setSkin(-1);
            if (t >= BREATH_TICKS + 1) this.phaseTicks = 0;
        } else if (this.kind.beast == Kind.Beast.MUMMY) {
            if (t == CHANGE_HEAL + 1) {
                this.mob.setHealth(this.mob.getHealth() + 20.0F);
                level.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.NEUTRAL, 1.0F, 1.0F);
                level.sendParticles(ParticleTypes.HEART, this.mob.getX(), this.mob.getY(), this.mob.getZ(), 18, 0.5, 1.0, 0.5, 0.1);
                // outra maldição, nunca a mesma de antes
                int curses = this.kind.variants.size();
                int next = (this.mob.getVariant() + 1 + this.mob.getRandom().nextInt(curses - 1)) % curses;
                this.mob.setVariant(next);
            }
            if (t >= CHANGE_TICKS + 1) this.phaseTicks = 0;
        } else {
            this.phaseTicks = 0;
        }
    }

    /** Um tiro do fôlego: mira o alvo um bloco acima dos pés e ruge. */
    private void breathShot(ServerLevel level) {
        LivingEntity target = this.mob.getTarget();
        if (target == null || !this.mob.isAlive() || this.kind.ball == null) return;
        BeastBall ball = new BeastBall(level, this.mob, this.kind.ball);
        Vec3 aim = new Vec3(target.getX(), target.getY() + 1.0, target.getZ()).subtract(ball.position());
        this.mob.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, new Vec3(target.getX(), target.getY() + 1.0, target.getZ()));
        ball.shoot(aim.x, aim.y, aim.z, 2.0F, 0.0F);
        level.addFreshEntity(ball);
        level.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }

    /** O tiro da Sombra: a bola assombrada, mirada acima do alvo para cair nele, com um pouco de erro. */
    void shoot(ServerLevel level, LivingEntity target) {
        if (this.kind.ball == null) return;
        BeastBall ball = new BeastBall(level, this.mob, this.kind.ball);
        double dx = target.getX() - this.mob.getX();
        double dy = target.getY() + target.getEyeHeight() - 1.1;
        double dz = target.getZ() - this.mob.getZ();
        ball.shoot(dx, dy - ball.getY() + Math.hypot(dx, dz) * 0.2, dz, 2.0F, 12.0F);
        level.addFreshEntity(ball);
        SoundEvents.SOUL_SAND.placeSound().ifPresent(sound -> level.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), sound, SoundSource.HOSTILE,
                1.0F, 1.0F / (this.mob.getRandom().nextFloat() * 0.5F + 1.0F)));
    }

    // ---------------------------------------------------------------- golpe normal e dano recebido

    /** A maldição da múmia, pela textura (variante): confusão, veneno, fogo ou cura da própria múmia. */
    void onMeleeHit(ServerLevel level, Entity target) {
        if (this.kind.beast != Kind.Beast.MUMMY || !(target instanceof LivingEntity living)) return;
        switch (this.mob.getVariant()) {
            case 0 -> {
                living.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, this.kind.curseTicks, 0), this.mob);
                living.addEffect(new MobEffectInstance(MobEffects.NAUSEA, this.kind.curseTicks, 0), this.mob);
            }
            case 1 -> living.addEffect(new MobEffectInstance(MobEffects.POISON, this.kind.curseTicks, 0), this.mob);
            case 2 -> living.igniteForSeconds(this.kind.curseFire);
            default -> {
                this.mob.setHealth(this.mob.getHealth() + this.kind.curseHeal);
                level.sendParticles(ParticleTypes.HEART, this.mob.getX(), this.mob.getY(), this.mob.getZ(), 15, 0.8, 1.0, 0.8, 0.1);
            }
        }
    }

    /** O ent dourado solta ouro uma vez em cada faixa de 25 de vida em que cai. */
    void afterHurt(ServerLevel level) {
        if (this.kind.beast != Kind.Beast.GILDED || !this.mob.isAlive()) return;
        float health = this.mob.getHealth();
        for (int band = 0; band * 25 < this.kind.health; band++) {
            float top = (float) this.kind.health - 25.0F * band;
            if (health < top && health >= top - 25.0F && (this.goldDone & 1 << band) == 0) {
                this.goldDone |= 1 << band;
                this.dropGold(level);
            }
        }
    }

    /** A tabela do original: ouro, maçãs douradas, ferro, diamantes ou esmeraldas (e 1 em 100 de nada). */
    private void dropGold(ServerLevel level) {
        int roll = 1 + this.mob.getRandom().nextInt(100);
        if (roll < 20) this.drop(level, Items.GOLD_INGOT, 4);
        else if (roll < 40) {
            this.drop(level, Items.GOLD_INGOT, 6);
            this.drop(level, Items.GOLD_NUGGET, 5);
        } else if (roll < 55) {
            this.drop(level, Items.GOLDEN_APPLE, 2);
            this.drop(level, Items.ENCHANTED_GOLDEN_APPLE, 1);
        } else if (roll < 75) {
            this.drop(level, Items.IRON_INGOT, 6);
            this.drop(level, Items.IRON_NUGGET, 5);
        } else if (roll < 85) this.drop(level, Items.DIAMOND, 2);
        else if (roll < 100) this.drop(level, Items.EMERALD, 12);
    }

    private void drop(ServerLevel level, Item item, int count) {
        this.mob.spawnAtLocation(level, new ItemStack(item, count));
    }

    // ---------------------------------------------------------------- tick e gravação

    void tick(ServerLevel level) {
        if (!this.mob.isAlive()) return;
        if (this.lockLeft > 0) this.lockLeft--;
        if (this.actionLeft > 0 && --this.actionLeft == 0) this.mob.setAction(Creature.Action.NONE);
        if (this.hitLeft > 0 && --this.hitLeft == 0) this.hit(level);
        if (this.phaseTicks > 0) this.tickPhase(level);
        else this.checkPhases(level);
        if (this.vanishLeft > 0 && --this.vanishLeft == 0) {
            level.sendParticles(ParticleTypes.POOF, this.mob.getX(), this.mob.getY(), this.mob.getZ(), 45, 1.0, 2.0, 1.0, 0.0);
        }
        if (this.kind.beast == Kind.Beast.GATOR && this.mob.isInWater()) {
            this.mob.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 60, 1, false, false));
        }
        if (this.holdLeft > 0) this.holdLeft--;
        this.hold(this.lockLeft > 0 || this.holdLeft > 0);
    }

    private void hold(boolean stopped) {
        AttributeInstance speed = this.mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        if (stopped && !speed.hasModifier(STOP)) {
            speed.addTransientModifier(new AttributeModifier(STOP, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        } else if (!stopped && speed.hasModifier(STOP)) {
            speed.removeModifier(STOP);
        }
    }

    /** Está travada depois de um golpe (para as provas). */
    public boolean locked() {
        return this.lockLeft > 0;
    }

    void save(ValueOutput output) {
        if (this.phasesDone != 0) output.putInt("BeastPhases", this.phasesDone);
        if (this.goldDone != 0) output.putInt("BeastGold", this.goldDone);
        if (this.stage != 0) output.putInt("BeastStage", this.stage);
    }

    void load(ValueInput input) {
        this.phasesDone = input.getIntOr("BeastPhases", 0);
        this.goldDone = input.getIntOr("BeastGold", 0);
        this.stage = input.getIntOr("BeastStage", 0);
    }
}
