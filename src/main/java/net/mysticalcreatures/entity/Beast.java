package net.mysticalcreatures.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/**
 * O que as feras do Luminous Beasts fazem além de andar, contado em ticks de jogo no servidor: o golpe em área com
 * atraso e a trava em que a fera fica parada depois dele, o combo e o fôlego do yeti, as trocas de maldição da múmia, as
 * Sombras e o sumiço do stalker, a mordida do crocodilo, o ouro do ent dourado, o pisão e os embers da fornalha, o
 * machado e a pancada lenta do headsman e dos executores, o esconderijo do hermit king e o feitiço e a fuga do
 * feiticeiro. Os tempos do original (que agenda tarefas no servidor) viram contadores na própria fera.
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
    /** A fornalha chama os embers 15 ticks depois de começar a fase, um a cada 10; a animação dura 51. */
    private static final int EMBER_START = 15, SUMMON_EVERY = 10, SPAWN_ACTION = 51;
    /** A pancada lenta: o chão treme 30 ticks depois do começo, e os lacaios vêm a partir de 60, quando a animação acaba. */
    private static final int SLAM_HIT = 30, SLAM_END = 60;
    private static final double SLAM_RADIUS = 4.0;
    /** Depois da pancada, o headsman e o espantalho chamam mais um lacaio a cada 10 segundos enquanto lutam. */
    private static final int MINION_EVERY = 200;
    /** O hermit king entra na concha, chama os caranguejos 20 ticks depois e sai a 280 (a animação de saída dura 15). */
    private static final int HIDE_SUMMON = 20, HIDE_REVEAL = 280, REVEAL_TICKS = 15;
    /** O feiticeiro põe o capuz (20 ticks), chama os lacaios a 18 ou 25 ticks e foge invisível por 80. */
    private static final int HOOD_TICKS = 20, RETREAT_TICKS = 80;
    private static final int[] WITCH_SUMMON = {18, 25};
    /** O feitiço dura 15 ticks de animação. */
    private static final int CAST_TICKS = 15;

    private final Creature mob;
    private final Kind kind;
    private int lockLeft;
    /** Sem golpear, mas andando (depois da pancada lenta). */
    private int restLeft;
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
    /** Ticks da fase em curso; 0 = nenhuma. */
    private int phaseTicks;
    private int phaseIndex;
    private BlockPos phaseAt = BlockPos.ZERO;
    private int vanishLeft;
    /** Faixas de 25 de vida do ent dourado que já soltaram ouro, uma por bit. */
    private int goldDone;
    /** A vida já caiu à metade (a pancada lenta só vem depois disso). */
    private boolean half;
    private boolean slamDone;
    private int slamTicks;
    private BlockPos slamAt = BlockPos.ZERO;
    private @Nullable LivingEntity slamAttacker;
    private int minionTicks;
    /** Ticks dentro da concha do hermit king; 0 = fora. */
    private int hideTicks;
    private int retreatLeft;
    /** A fênix, a serpente do mar e os reis cogumelo (fatia 12); null nas outras feras. */
    private final @Nullable RareBeasts rare;

    Beast(Creature mob) {
        this.mob = mob;
        this.kind = mob.kind();
        this.rare = RareBeasts.handles(this.kind) ? new RareBeasts(mob) : null;
    }

    /** O comportamento das feras raras da fatia 12, ou null. */
    @Nullable RareBeasts rare() {
        return this.rare;
    }

    // ---------------------------------------------------------------- golpe

    /** O golpe do MeleeAttackGoal do original: começa o golpe em área ou, sem ele (a múmia, o yeti no fôlego), bate normal. */
    void attack(ServerLevel level, LivingEntity target) {
        if (this.rare != null && this.rare.spitting()) return;
        if (this.lockLeft > 0 || this.restLeft > 0 || this.slamTicks > 0 || this.hideTicks > 0) return;
        // a múmia não bate enquanto troca de maldição
        if (this.kind.beast == Kind.Beast.MUMMY && this.phaseTicks > 0) return;
        Kind.Area area = this.kind.area;
        if (area == null || this.breathing()) {
            this.mob.swingForAttack(InteractionHand.MAIN_HAND);
            this.mob.doHurtTarget(level, target);
            return;
        }
        this.lockLeft = area.lock();
        this.victim = target;
        this.victimAt = target.position();
        if (this.kind.beast == Kind.Beast.YETI && this.stage == 3) {
            this.stage = 0;
            this.heavy = true;
            this.hitLeft = HEAVY_DELAY;
            this.holdLeft = HEAVY_HOLD;
            this.startAction(Creature.Action.ATTACK, HEAVY_ACTION);
            return;
        }
        if (this.kind.beast == Kind.Beast.YETI) this.stage++;
        this.heavy = false;
        this.hitLeft = area.delay();
        String role = area.roles().get(this.mob.getRandom().nextInt(area.roles().size()));
        this.startAction(Creature.Action.byRole(role), this.actionTicks());
        switch (this.kind.beast) {
            case HEADSMAN -> sound(level, target.position(), SoundEvents.WITHER_SKELETON_AMBIENT, SoundSource.NEUTRAL, 1.0F, 1.0F);
            case EXECUTIONER -> sound(level, this.mob.position(), SoundEvents.PIGLIN_BRUTE_AMBIENT, SoundSource.HOSTILE, 1.0F, 1.0F);
            default -> { }
        }
    }

    /** Quanto dura a animação do golpe em área de cada fera. */
    private int actionTicks() {
        return switch (this.kind.beast) {
            case FURNACE -> 60;
            case HEADSMAN, EXECUTIONER -> 51;
            case HERMIT -> 20;
            default -> LOCK;
        };
    }

    private void startAction(Creature.Action action, int ticks) {
        this.mob.setAction(action);
        this.actionLeft = ticks;
    }

    /** O dano das feras, do tipo próprio delas, sem fonte direta. */
    private DamageSource source(ServerLevel level, String damage) {
        // sem fonte direta: como no original, o escudo não segura pela frente o que passa por ele
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
                .getOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, MysticalCreatures.id(damage))), null, this.mob);
    }

    /** O dano do golpe em curso: todo ser vivo no raio, menos a família da fera e quem segura com o escudo. */
    private void hit(ServerLevel level) {
        Kind.Area area = this.kind.area;
        if (area == null || !this.mob.isAlive() || this.slamTicks > 0) return;
        float damage = (float) this.mob.getAttributeValue(Attributes.ATTACK_DAMAGE);
        DamageSource source = this.source(level, area.damage());
        if (this.kind.beast == Kind.Beast.GILDED) {
            this.gildedHit(level, source);
            return;
        }
        Kind.Beast beast = this.kind.beast;
        Vec3 center = this.mob.position();
        double radius = this.heavy ? HEAVY_RADIUS : area.radius();
        // o pisão da fornalha, o machado e a pancada do yeti jogam longe todo mundo, até quem segura o escudo
        boolean knocks = this.heavy || beast == Kind.Beast.FURNACE || beast == Kind.Beast.HEADSMAN || beast == Kind.Beast.EXECUTIONER;
        TagKey<EntityType<?>> spared = area.spares() == null ? null : TagKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id(area.spares()));
        boolean landed = false;
        boolean touched = false;
        boolean victimHit = false;
        List<LivingEntity> around = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
                e -> e != this.mob && e.isAlive() && (spared == null || !e.is(spared))));
        for (LivingEntity other : around) {
            double dx = other.getX() - center.x, dz = other.getZ() - center.z;
            double scale = 1.0 / (Math.max(Math.abs(dx), Math.abs(dz)) + 1.0);
            touched = true;
            if (other.isBlocking()) {
                if (knocks) launch(other, dx * scale * 2.0, 0.2, dz * scale * 2.0);
                // a pancada do yeti passa um quarto pelo escudo, o pisão da fornalha um terço
                float through = this.heavy ? damage / 4.0F : beast == Kind.Beast.FURNACE ? damage * 0.3333F : 0.0F;
                if (through > 0.0F) other.hurtServer(level, source, through);
                float wear = beast == Kind.Beast.FURNACE ? damage * 0.6667F : damage;
                float pitch = beast == Kind.Beast.HEADSMAN || beast == Kind.Beast.HERMIT ? 1.0F : 0.5F;
                block(level, other, wear, area.shieldTicks(), pitch);
                if (beast == Kind.Beast.HEADSMAN || beast == Kind.Beast.EXECUTIONER && !this.kind.id.startsWith("basalt")) {
                    blockSound(level, center, SoundEvents.ANVIL.placeSound(), SoundSource.HOSTILE, 0.5F, 0.5F);
                }
                continue;
            }
            if (knocks) launch(other, dx * scale * 3.3, 0.4, dz * scale * 3.3);
            other.hurtServer(level, source, damage);
            landed = true;
            if (other == this.victim) victimHit = true;
            switch (beast) {
                case GATOR -> sound(level, other.position(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.NEUTRAL, 1.0F, 0.5F);
                case HEADSMAN -> blockSound(level, center, SoundEvents.ANVIL.placeSound(), SoundSource.HOSTILE, 0.3F, 0.5F);
                case FURNACE, EXECUTIONER, HERMIT -> { }
                default -> {
                    if (!this.heavy) {
                        sound(level, other.position(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.NEUTRAL, 1.0F, 0.5F);
                        sound(level, other.position(), SoundEvents.RAVAGER_ATTACK, SoundSource.NEUTRAL, 1.0F, 0.5F);
                    }
                }
            }
            // a Escuridão do stalker pega em todos; o veneno do crocodilo, só no alvo
            if (this.kind.hitEffect != null && beast != Kind.Beast.GATOR && this.mob.getRandom().nextFloat() < this.kind.hitEffectChance) {
                other.addEffect(new MobEffectInstance(this.kind.hitEffect, this.kind.hitEffectTicks, 0), this.mob);
            }
        }
        Vec3 struck = this.victimAt != null ? this.victimAt : center;
        switch (beast) {
            case FURNACE -> this.stomp(level, center, radius);
            case HEADSMAN -> {
                sound(level, center, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.NEUTRAL, 1.0F, 0.5F);
                sound(level, center, SoundEvents.WITHER_SKELETON_AMBIENT, SoundSource.NEUTRAL, 1.0F, 0.6F);
            }
            case EXECUTIONER -> {
                if (touched) blockSound(level, center, SoundEvents.ANVIL.placeSound(), SoundSource.HOSTILE, 1.0F, 0.5F);
                sound(level, struck, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.NEUTRAL, 1.0F, 0.5F);
            }
            case HERMIT -> sound(level, struck, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.NEUTRAL, 1.0F, 0.5F);
            default -> { }
        }
        if (this.heavy) {
            level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 1.0F, 0.5F);
            sound(level, center, SoundEvents.RAVAGER_ATTACK, SoundSource.NEUTRAL, 1.0F, 0.5F);
            level.sendParticles(ParticleTypes.SNOWFLAKE, center.x, center.y, center.z, 65, 1.5, 0.7, 1.5, 0.1);
            level.sendParticles(ParticleTypes.CLOUD, center.x, center.y, center.z, 65, 1.5, 0.7, 1.5, 0.1);
        }
        // a mordida do crocodilo envenena (ou deixa lento) e joga o alvo para cima
        if (beast == Kind.Beast.GATOR && victimHit && this.victim != null && this.victim.isAlive()) {
            if (this.kind.hitEffect != null && this.mob.getRandom().nextFloat() < this.kind.hitEffectChance) {
                this.victim.addEffect(new MobEffectInstance(this.kind.hitEffect, this.kind.hitEffectTicks, 0), this.mob);
            }
            if (this.mob.getRandom().nextFloat() < 0.6F) launch(this.victim, this.victim.getDeltaMovement().x, this.victim.getDeltaMovement().y + 0.7, this.victim.getDeltaMovement().z);
        }
        if (beast == Kind.Beast.STALKER && landed && this.mob.getRandom().nextBoolean()) this.vanish(level);
    }

    /** O pisão da fornalha: os itens no chão pulam, sai fumaça e lava, e o chão estala. */
    private void stomp(ServerLevel level, Vec3 center, double radius) {
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(center, center).inflate(radius))) item.push(0.0, 0.6, 0.0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, center.x, center.y, center.z, 30, 2.0, 0.5, 2.0, 0.1);
        level.sendParticles(ParticleTypes.LAVA, center.x, center.y, center.z, 30, 2.0, 0.5, 2.0, 0.1);
        level.sendParticles(ParticleTypes.SMOKE, center.x, center.y, center.z, 30, 2.0, 0.5, 2.0, 0.1);
        SoundEvent pound = MysticalCreatures.sound(this.kind, "slam");
        if (pound != null) sound(level, center, pound, SoundSource.NEUTRAL, 1.0F, 1.0F);
        blockSound(level, center, SoundEvents.ANVIL.placeSound(), SoundSource.NEUTRAL, 0.05F, 0.3F);
        blockSound(level, center, SoundEvents.NETHERITE_BLOCK.placeSound(), SoundSource.NEUTRAL, 0.3F, 0.7F);
        blockSound(level, center, SoundEvents.DEEPSLATE_BRICKS.breakSound(), SoundSource.NEUTRAL, 2.0F, 0.5F);
    }

    /** O golpe do ent dourado: 12 no alvo, se ainda houver jogador perto de onde ele estava, e o escudo segura. */
    private void gildedHit(ServerLevel level, DamageSource source) {
        if (this.victim == null || this.victimAt == null || !this.victim.isAlive()) return;
        if (level.getEntitiesOfClass(Player.class, AABB.ofSize(this.victimAt, 4.0, 4.0, 4.0), e -> true).isEmpty()) return;
        if (this.victim.isBlocking()) {
            block(level, this.victim, 12.0F, 0, 0.5F);
            return;
        }
        this.victim.hurtServer(level, source, 12.0F);
        sound(level, this.victim.position(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.NEUTRAL, 1.0F, 0.5F);
        sound(level, this.victim.position(), SoundEvents.RAVAGER_ATTACK, SoundSource.NEUTRAL, 1.0F, 0.5F);
    }

    /** O escudo segurou: som de bloqueio, o escudo perde durabilidade e, no jogador, fica sem uso por um tempo. */
    private static void block(ServerLevel level, LivingEntity other, float wear, int shieldTicks, float pitch) {
        sound(level, other.position(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.NEUTRAL, 1.0F, pitch);
        ItemStack shield = other.getUseItem();
        InteractionHand hand = other.getUsedItemHand();
        if (shield.isEmpty()) return;
        if (other instanceof Player player) {
            if (shieldTicks > 0) player.getCooldowns().addCooldown(shield, shieldTicks);
            shield.hurtAndBreak((int) Math.floor(wear), other, hand);
            player.stopUsingItem();
        } else {
            shield.hurtAndBreak((int) Math.floor(wear), other, hand);
        }
    }

    /** Joga longe pela velocidade (o empurrão do original, que não olha a resistência). */
    private static void launch(Entity entity, double x, double y, double z) {
        entity.setDeltaMovement(x, y, z);
        entity.needsSync = true;
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, SoundSource source, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, source, volume, pitch);
    }

    /** Os sons de bloco do 26.4 vêm em conjuntos e podem faltar. */
    private static void blockSound(ServerLevel level, Vec3 at, Optional<Holder<SoundEvent>> sound, SoundSource source, float volume, float pitch) {
        sound.ifPresent(s -> level.playSound(null, at.x, at.y, at.z, s, source, volume, pitch));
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

    // ---------------------------------------------------------------- invocações

    /** Chama quem a fase pede ({@code id} sem dois-pontos é uma criatura deste mod), parado e virado para um lado qualquer. */
    private void summon(ServerLevel level, String id, BlockPos at) {
        EntityType<?> type = id.contains(":") ? BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(id)) : Kind.byId(id).type();
        Entity minion = type.spawn(level, at, EntitySpawnReason.MOB_SUMMONED);
        if (minion == null) return;
        minion.setDeltaMovement(Vec3.ZERO);
        minion.setYRot(this.mob.getRandom().nextFloat() * 360.0F);
    }

    /** O k-ésimo invocado da fase em curso, contando todos os tipos dela em ordem. */
    private @Nullable String summonAt(int k) {
        if (this.phaseIndex >= this.kind.phases.size()) return null;
        for (Kind.Summon s : this.kind.phases.get(this.phaseIndex).summons()) {
            if (k < s.count()) return s.id();
            k -= s.count();
        }
        return null;
    }

    private int summonCount() {
        if (this.phaseIndex >= this.kind.phases.size()) return 0;
        int n = 0;
        for (Kind.Summon s : this.kind.phases.get(this.phaseIndex).summons()) n += s.count();
        return n;
    }

    // ---------------------------------------------------------------- fases

    /** No fôlego, o yeti atira em vez de golpear em área e não passeia. */
    boolean breathing() {
        return this.kind.beast == Kind.Beast.YETI && this.phaseTicks > 0;
    }

    /** Parada: trocando de maldição, no fôlego, invocando, na pancada lenta, na concha ou sumida. */
    boolean busy() {
        return this.phaseTicks > 0 || this.vanishLeft > 0 || this.slamTicks > 0 || this.hideTicks > 0 || this.rare != null && this.rare.spitting();
    }

    /** Sem alvo: o hermit king dentro da concha e o feiticeiro fugindo. */
    public boolean blind() {
        return this.hideTicks > 0 || this.retreatLeft > 0;
    }

    /** O feiticeiro está fugindo, invisível. */
    public boolean retreating() {
        return this.retreatLeft > 0;
    }

    private void checkPhases(ServerLevel level) {
        // o hermit king entra na concha quando é ferido, não pelo relógio
        if (this.kind.beast == Kind.Beast.HERMIT) return;
        for (int i = 0; i < this.kind.phases.size(); i++) {
            if ((this.phasesDone & 1 << i) == 0 && this.mob.getHealth() <= this.kind.phases.get(i).health()) {
                this.phasesDone |= 1 << i;
                this.phaseIndex = i;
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
                sound(level, this.mob.position(), SoundEvents.HUSK_AMBIENT, SoundSource.NEUTRAL, 1.0F, 1.0F);
            }
            case STALKER -> {
                for (int k = 0; k < this.summonCount(); k++) {
                    String id = this.summonAt(k);
                    if (id != null) this.summon(level, id, this.mob.blockPosition());
                }
            }
            case FURNACE -> {
                this.phaseTicks = 1;
                this.phaseAt = this.mob.blockPosition().above();
                this.mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 3, false, false));
                this.startAction(Creature.Action.SPAWN, SPAWN_ACTION);
            }
            case WITCH -> {
                this.phaseTicks = 1;
                this.phaseAt = this.mob.blockPosition();
                this.startAction(Creature.Action.HOOD, HOOD_TICKS);
            }
            default -> { }
        }
    }

    private void tickPhase(ServerLevel level) {
        int t = ++this.phaseTicks;
        switch (this.kind.beast) {
            case YETI -> {
                for (int shot : BREATH_SHOTS) if (t == shot + 1) this.breathShot(level);
                if (t == BREATH_FACE + 1) this.mob.setSkin(-1);
                if (t >= BREATH_TICKS + 1) this.phaseTicks = 0;
            }
            case MUMMY -> {
                if (t == CHANGE_HEAL + 1) {
                    this.mob.setHealth(this.mob.getHealth() + 20.0F);
                    sound(level, this.mob.position(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.NEUTRAL, 1.0F, 1.0F);
                    level.sendParticles(ParticleTypes.HEART, this.mob.getX(), this.mob.getY(), this.mob.getZ(), 18, 0.5, 1.0, 0.5, 0.1);
                    // outra maldição, nunca a mesma de antes
                    int curses = this.kind.variants.size();
                    int next = (this.mob.getVariant() + 1 + this.mob.getRandom().nextInt(curses - 1)) % curses;
                    this.mob.setVariant(next);
                }
                if (t >= CHANGE_TICKS + 1) this.phaseTicks = 0;
            }
            case FURNACE -> {
                int k = t - (EMBER_START + 1);
                if (k == 0) {
                    ParticleOptions fire = this.kind.id.startsWith("soul") ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.LAVA;
                    for (ParticleOptions p : List.of(ParticleTypes.SMOKE, ParticleTypes.CLOUD, fire)) {
                        level.sendParticles(p, this.mob.getX(), this.mob.getY(), this.mob.getZ(), 30, 1.2, 1.0, 1.2, 0.1);
                    }
                }
                if (k >= 0 && k % SUMMON_EVERY == 0) {
                    String id = this.summonAt(k / SUMMON_EVERY);
                    if (id != null) this.summon(level, id, this.phaseAt);
                }
                if (k >= SUMMON_EVERY * Math.max(0, this.summonCount() - 1)) this.phaseTicks = 0;
            }
            case WITCH -> {
                int at = WITCH_SUMMON[Math.min(this.phaseIndex, WITCH_SUMMON.length - 1)];
                if (t >= at + 1) {
                    for (int k = 0; k < this.summonCount(); k++) {
                        String id = this.summonAt(k);
                        if (id != null) this.summon(level, id, this.phaseAt);
                    }
                    this.retreat(level);
                    this.phaseTicks = 0;
                }
            }
            default -> this.phaseTicks = 0;
        }
    }

    /** O feiticeiro some com um estalo e foge do jogador por 4 segundos, sem alvo. */
    private void retreat(ServerLevel level) {
        this.retreatLeft = RETREAT_TICKS;
        this.mob.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, RETREAT_TICKS, 0, false, false));
        sound(level, Vec3.atBottomCenterOf(this.phaseAt), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.POOF, this.mob.getX(), this.mob.getY(), this.mob.getZ(), 50, 0.17, 1.0, 0.17, 0.0);
        this.mob.setTarget(null);
    }

    /** Um tiro do fôlego: mira o alvo um bloco acima dos pés e ruge. */
    private void breathShot(ServerLevel level) {
        LivingEntity target = this.mob.getTarget();
        if (target == null || !this.mob.isAlive() || this.kind.ball == null) return;
        // a Sombra domada atira a bola sem Escuridão
        BeastBall ball = new BeastBall(level, this.mob, this.kind.beast == Kind.Beast.SHADOW && this.mob.isTame() ? BeastBall.Type.TAMED_HAUNT : this.kind.ball);
        Vec3 aim = new Vec3(target.getX(), target.getY() + 1.0, target.getZ()).subtract(ball.position());
        this.mob.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, new Vec3(target.getX(), target.getY() + 1.0, target.getZ()));
        ball.shoot(aim.x, aim.y, aim.z, 2.0F, 0.0F);
        level.addFreshEntity(ball);
        sound(level, this.mob.position(), SoundEvents.RAVAGER_ROAR, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }

    /**
     * O tiro da Sombra (a bola assombrada) e o feitiço do feiticeiro: mirado acima do alvo para cair nele, com um pouco
     * de erro, como as flechas do original.
     */
    void shoot(ServerLevel level, LivingEntity target) {
        if (this.kind.ball == null || this.blind()) return;
        BeastBall ball = new BeastBall(level, this.mob, this.kind.ball);
        double dx = target.getX() - this.mob.getX();
        double dy = target.getY() + target.getEyeHeight() - 1.1;
        double dz = target.getZ() - this.mob.getZ();
        ball.shoot(dx, dy - ball.getY() + Math.hypot(dx, dz) * 0.2, dz, 2.0F, 12.0F);
        level.addFreshEntity(ball);
        float pitch = 1.0F / (this.mob.getRandom().nextFloat() * 0.5F + 1.0F);
        if (this.kind.beast == Kind.Beast.WITCH) {
            sound(level, this.mob.position(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 1.0F, pitch);
            if (this.phaseTicks == 0) this.startAction(Creature.Action.CAST, CAST_TICKS);
        } else {
            blockSound(level, this.mob.position(), SoundEvents.SOUL_SAND.placeSound(), SoundSource.HOSTILE, 1.0F, pitch);
        }
    }

    // ---------------------------------------------------------------- pancada lenta e concha

    /**
     * Antes do dano: a pancada lenta começa no primeiro golpe com autor depois de a vida cair à metade, e o hermit king
     * entra na concha (e o golpe some nela). Devolve false se o dano não deve passar.
     */
    boolean beforeHurt(ServerLevel level, DamageSource source) {
        if (!this.mob.isAlive()) return true;
        if (this.kind.beast == Kind.Beast.HERMIT) {
            if (this.hideTicks > 0) {
                sound(level, this.mob.position(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.NEUTRAL, 1.0F, 0.7F);
                return false;
            }
            if ((this.phasesDone & 1) == 0 && !this.kind.phases.isEmpty() && this.mob.getHealth() <= this.kind.phases.getFirst().health()) {
                this.phasesDone |= 1;
                this.phaseIndex = 0;
                this.hide(level);
                return false;
            }
            return true;
        }
        if (this.kind.slam != null && this.half && !this.slamDone && this.slamTicks == 0 && source.getEntity() != null) this.startSlam(level, source.getEntity());
        return true;
    }

    private void startSlam(ServerLevel level, Entity attacker) {
        this.slamDone = true;
        this.slamTicks = 1;
        this.slamAt = this.mob.blockPosition();
        this.slamAttacker = attacker instanceof LivingEntity living ? living : null;
        this.hitLeft = 0;
        this.mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 10, false, false));
        this.startAction(Creature.Action.SLAM, SLAM_END);
        Vec3 at = this.mob.position();
        if (this.kind.beast == Kind.Beast.EXECUTIONER) {
            sound(level, at, SoundEvents.PIGLIN_ANGRY, SoundSource.NEUTRAL, 1.0F, 1.0F);
            sound(level, at, SoundEvents.PIGLIN_ANGRY, SoundSource.NEUTRAL, 1.0F, 1.0F);
            sound(level, at, SoundEvents.PIGLIN_CONVERTED_TO_ZOMBIFIED, SoundSource.NEUTRAL, 1.0F, 0.5F);
            sound(level, at, SoundEvents.PIGLIN_BRUTE_HURT, SoundSource.NEUTRAL, 1.0F, 0.5F);
        } else {
            sound(level, at, SoundEvents.WITHER_SKELETON_AMBIENT, SoundSource.NEUTRAL, 1.0F, 1.0F);
        }
    }

    private void tickSlam(ServerLevel level) {
        Kind.Slam slam = this.kind.slam;
        if (slam == null) {
            this.slamTicks = 0;
            return;
        }
        int t = ++this.slamTicks;
        if (t == SLAM_HIT + 1 && this.slamAttacker != null && this.slamAttacker.isAlive()) this.slamHit(level, slam);
        int k = t - (SLAM_END + 1);
        if (k == 0) {
            this.mob.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 1));
            this.mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 180, 1));
            Vec3 at = Vec3.atBottomCenterOf(this.slamAt);
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, at.x, at.y, at.z, 10, 0.5, 0.5, 0.5, 0.1);
            level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 30, 1.0, 1.0, 1.0, 0.1);
            this.restLeft = this.kind.area != null ? this.kind.area.lock() : LOCK;
        }
        if (k >= 0 && k % SUMMON_EVERY == 0 && k / SUMMON_EVERY < slam.count()) this.summon(level, slam.minion(), this.slamAt);
        if (k >= SUMMON_EVERY * Math.max(0, slam.count() - 1)) {
            this.slamTicks = 0;
            this.slamAttacker = null;
        }
    }

    /** O chão treme: todo mundo a até 4 blocos pula, e quem não segura o escudo leva o dano fixo da pancada. */
    private void slamHit(ServerLevel level, Kind.Slam slam) {
        Vec3 center = this.mob.position();
        DamageSource source = this.source(level, this.kind.area != null ? this.kind.area.damage() : "executioner_damage");
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(SLAM_RADIUS), e -> e != this.mob && e.isAlive())) {
            Vec3 motion = other.getDeltaMovement();
            if (other.isBlocking()) {
                launch(other, motion.x, motion.y + 1.05, motion.z);
                other.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 0, false, false), this.mob);
                block(level, other, slam.wear(), 100, 0.5F);
                continue;
            }
            launch(other, motion.x, motion.y + 1.2, motion.z);
            other.hurtServer(level, source, slam.damage());
        }
        boolean nether = this.kind.beast == Kind.Beast.EXECUTIONER;
        ParticleOptions middle = nether ? ParticleTypes.LAVA : ParticleTypes.CAMPFIRE_COSY_SMOKE;
        for (ParticleOptions p : List.of(ParticleTypes.LARGE_SMOKE, middle, ParticleTypes.SMOKE)) {
            level.sendParticles(p, center.x, center.y, center.z, 30, 5.0, 0.5, 5.0, 0.1);
        }
        blockSound(level, center, SoundEvents.ANVIL.placeSound(), SoundSource.NEUTRAL, 1.0F, 0.8F);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 0.4F, 0.5F);
        blockSound(level, center, nether ? SoundEvents.NETHERRACK.breakSound() : SoundEvents.DEEPSLATE.breakSound(), SoundSource.NEUTRAL, 1.0F, 0.7F);
    }

    /** O hermit king se fecha na concha: parado e intocável, chama os caranguejos e se cura. */
    private void hide(ServerLevel level) {
        this.hideTicks = 1;
        this.phaseAt = this.mob.blockPosition();
        this.hitLeft = 0;
        this.mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 25, false, false));
        this.startAction(Creature.Action.HIDE, HIDE_REVEAL);
        this.mob.setTarget(null);
        this.mob.getNavigation().stop();
    }

    private void tickHide(ServerLevel level) {
        int t = ++this.hideTicks;
        Vec3 motion = this.mob.getDeltaMovement();
        this.mob.setDeltaMovement(0.0, Math.min(motion.y, 0.0), 0.0);
        if (t == HIDE_SUMMON + 1) {
            sound(level, Vec3.atBottomCenterOf(this.phaseAt), SoundEvents.BEEHIVE_ENTER, SoundSource.NEUTRAL, 1.0F, 1.0F);
            this.mob.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 300, 0));
            for (int k = 0; k < this.summonCount(); k++) {
                String id = this.summonAt(k);
                if (id != null) this.summon(level, id, this.phaseAt);
            }
        }
        if (t == HIDE_REVEAL + 1) this.startAction(Creature.Action.REVEAL, REVEAL_TICKS);
        if (t >= this.kind.hideTicks + 1) this.hideTicks = 0;
    }

    // ---------------------------------------------------------------- golpe normal, dano recebido e morte

    /** A maldição da múmia, pela textura (variante), e o fogo dos embers. */
    void onMeleeHit(ServerLevel level, Entity target) {
        if (!(target instanceof LivingEntity living)) return;
        if (this.rare != null) this.rare.onMeleeHit(living);
        if (this.kind.hitFireChance > 0.0F && this.mob.getRandom().nextFloat() < this.kind.hitFireChance) living.igniteForSeconds(this.kind.hitFireSeconds);
        if (this.kind.beast != Kind.Beast.MUMMY) return;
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
    void afterHurt(ServerLevel level, DamageSource source) {
        if (this.rare != null) this.rare.afterHurt(level, source);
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

    /** A cada tick da morte: a fornalha se apaga e solta fumaça e lava; o ember se desfaz em chamas. */
    void deathTick(ServerLevel level, int deathTime) {
        if (this.rare != null) this.rare.deathTick(level, deathTime);
        boolean soul = this.kind.id.startsWith("soul");
        if (deathTime == 1) {
            if (this.kind.deathSkin >= 0) this.mob.setSkin(this.kind.deathSkin);
            if (this.kind.hitFireChance > 0.0F) {
                level.sendParticles(soul ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SMALL_FLAME, this.mob.getX(), this.mob.getY(), this.mob.getZ(), 25, 1.5, 1.5, 1.5, 0.1);
                level.sendParticles(ParticleTypes.SMOKE, this.mob.getX(), this.mob.getY(), this.mob.getZ(), 10, 1.0, 1.0, 1.0, 0.1);
            }
        }
        if (this.kind.beast != Kind.Beast.FURNACE) return;
        if (deathTime == 10) {
            for (int i = 0; i < 3; i++) level.sendParticles(soul ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.LAVA, this.mob.getX(), this.mob.getY() + 1.5, this.mob.getZ(), 5, 0.5, 0.5, 0.5, 0.1);
            for (int i = 0; i < 2; i++) level.sendParticles(ParticleTypes.LARGE_SMOKE, this.mob.getX(), this.mob.getY() + 1.5, this.mob.getZ(), 5, 0.5, 0.5, 0.5, 0.1);
        }
        if (deathTime == 20) level.sendParticles(ParticleTypes.POOF, this.mob.getX(), this.mob.getY(), this.mob.getZ(), 50, 0.125, 0.7, 0.125, 0.0);
    }

    /** No cliente: a fumaça da chaminé da fornalha, a do headsman e as chamas dos embers. */
    void clientTick(Level level) {
        if (!this.mob.isAlive()) return;
        double x = this.mob.getX(), y = this.mob.getY(), z = this.mob.getZ();
        var random = this.mob.getRandom();
        if (this.kind.beast == Kind.Beast.FURNACE && random.nextFloat() < 0.2F) {
            level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y + 4.75, z, 0.0, 0.1, 0.0);
            level.addParticle(ParticleTypes.LARGE_SMOKE, x, y + 4.75, z, 0.0, 0.1, 0.0);
            level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y + 4.75, z, 0.0, 0.1, 0.0);
        } else if (this.kind.beast == Kind.Beast.HEADSMAN && random.nextFloat() < 0.7F) {
            level.addParticle(ParticleTypes.SMOKE, x, y + 0.5, z, 0.0, 0.01, 0.0);
        } else if (this.kind.hitFireChance > 0.0F && random.nextFloat() < 0.2F) {
            boolean soul = this.kind.id.startsWith("soul");
            level.addParticle(soul ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME, x, y, z, 0.0, 0.1, 0.0);
            level.addParticle(ParticleTypes.LARGE_SMOKE, x, y, z, 0.0, 0.1, 0.0);
            level.addParticle(soul ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SMALL_FLAME, x, y, z, 0.0, 0.1, 0.0);
        }
    }

    // ---------------------------------------------------------------- tick e gravação

    void tick(ServerLevel level) {
        if (!this.mob.isAlive()) return;
        if (this.rare != null) this.rare.tick(level);
        if (this.lockLeft > 0) this.lockLeft--;
        if (this.restLeft > 0) this.restLeft--;
        if (this.actionLeft > 0 && --this.actionLeft == 0) this.mob.setAction(Creature.Action.NONE);
        if (this.hitLeft > 0 && --this.hitLeft == 0) this.hit(level);
        if (!this.half && this.mob.getHealth() <= this.mob.getMaxHealth() / 2.0F) this.half = true;
        if (this.slamTicks > 0) this.tickSlam(level);
        if (this.hideTicks > 0) this.tickHide(level);
        if (this.phaseTicks > 0) this.tickPhase(level);
        else this.checkPhases(level);
        if (this.vanishLeft > 0 && --this.vanishLeft == 0) {
            level.sendParticles(ParticleTypes.POOF, this.mob.getX(), this.mob.getY(), this.mob.getZ(), 45, 1.0, 2.0, 1.0, 0.0);
        }
        if (this.retreatLeft > 0 && --this.retreatLeft == 0) {
            level.sendParticles(ParticleTypes.POOF, this.mob.getX(), this.mob.getY(), this.mob.getZ(), 50, 0.17, 1.0, 0.17, 0.0);
        }
        // depois da pancada lenta, um lacaio a cada 10 segundos enquanto houver alvo
        if (this.slamDone && this.slamTicks == 0 && this.kind.minion != null && this.mob.getTarget() != null && ++this.minionTicks >= MINION_EVERY) {
            this.minionTicks = 0;
            this.summon(level, this.kind.minion, this.mob.blockPosition());
            level.sendParticles(ParticleTypes.POOF, this.mob.getX(), this.mob.getY(), this.mob.getZ(), 50, 0.125, 0.7, 0.125, 0.0);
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

    /** Está na pancada lenta (para as provas). */
    public boolean slamming() {
        return this.slamTicks > 0;
    }

    /** Está dentro da concha (para as provas). */
    public boolean hiding() {
        return this.hideTicks > 0;
    }

    void save(ValueOutput output) {
        if (this.phasesDone != 0) output.putInt("BeastPhases", this.phasesDone);
        if (this.goldDone != 0) output.putInt("BeastGold", this.goldDone);
        if (this.stage != 0) output.putInt("BeastStage", this.stage);
        if (this.slamDone) output.putBoolean("BeastSlam", true);
    }

    void load(ValueInput input) {
        this.phasesDone = input.getIntOr("BeastPhases", 0);
        this.goldDone = input.getIntOr("BeastGold", 0);
        this.stage = input.getIntOr("BeastStage", 0);
        this.slamDone = input.getBooleanOr("BeastSlam", false);
    }
}
