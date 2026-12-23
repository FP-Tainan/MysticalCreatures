package net.mysticalcreatures.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableBallProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Luminous;

/**
 * Os tiros das feras do Luminous Beasts: a bola de neve do yeti (congela e deixa lento), a de terra do yeti do deserto
 * (lentidão), a bola assombrada das Sombras (Escuridão) e os feitiços dos feiticeiros, que deixam lento quem passa perto
 * e envenenam. No original são flechas a velocidade 2, que ferem o dano base vezes a velocidade; aqui o dano já vem
 * multiplicado.
 */
public class BeastBall extends ThrowableBallProjectile {
    public enum Type {
        SNOW(Items.SNOWBALL, 6, 1),
        DIRT(Items.DIRT, 10, 1),
        HAUNT(Items.WITHER_SKELETON_SKULL, 6, 0),
        BOGGED_HAUNT(Items.WITHER_SKELETON_SKULL, 6, 0),
        /** A da Sombra domada: dano 4 a velocidade 2, sem efeito. */
        TAMED_HAUNT(Items.WITHER_SKELETON_SKULL, 8, 0),
        /** O feitiço roxo do feiticeiro (o desenho é provisório: no original é uma bola própria). */
        SPELL(Items.POPPED_CHORUS_FRUIT, 4, 1),
        /** O feitiço verde do feiticeiro da floresta. */
        GREEN_SPELL(Items.SLIME_BALL, 8, 1),
        /** As bombas do engenheiro goblin (e as do jogador), desenhadas como os itens de bomba. */
        BOMB(Items.TNT, 0, 0),
        FIRE_BOMB(Items.FIRE_CHARGE, 0, 0),
        GAS_BOMB(Items.FERMENTED_SPIDER_EYE, 0, 0),
        /** A bola de fogo da fênix (fatia 12): dano 4 a velocidade 2, 5 s de fogo e explosão 2,5 que não quebra nada. */
        PHOENIX_FIRE(Items.FIRE_CHARGE, 8, 0),
        /** A do filhote de fênix: dano 1, 3 s de fogo e explosão 1, que só quebra com mobGriefing. */
        BABY_FIRE(Items.FIRE_CHARGE, 2, 0),
        /** O vento da fênix do vento: dano 5 e empurrão 3, sem fogo; a explosão 2 joga longe quem está a até 5 blocos. */
        WIND(Items.FEATHER, 10, 3),
        /** O do filhote da fênix do vento: dano 3, empurrão 3, explosão 1. */
        BABY_WIND(Items.FEATHER, 6, 3),
        /** O cuspe do rei cogumelo carmesim: dano 1 a velocidade 1; infecta todos a até 3,5 blocos de onde cai. */
        CRIMSON_SPIT(Items.CRIMSON_FUNGUS, 1, 1),
        /** O do rei distorcido: a infecção distorcida, e Náusea em quem leva o cuspe. */
        WARPED_SPIT(Items.WARPED_FUNGUS, 1, 1),
        /** A bola de cura do droblin (fatia 12): sem queda, atravessa tudo e só pega no dono dele (Regeneração III por 5 s). */
        HEALING(Items.SLIME_BALL, 0, 0),
        /** As bolas de fogo do barril ardente: dano 5, 5 s de fogo, e põem fogo onde caem. */
        BARREL_FIRE(Items.FIRE_CHARGE, 5, 0),
        /** A pedra que o guarda anão joga em quem ele não alcança (fatia 14): dano 1 e empurrão. */
        ROCK(Items.COBBLESTONE, 1, 1);

        final Item item;
        final int damage;
        final int knockback;

        Type(Item item, int damage, int knockback) {
            this.item = item;
            this.damage = damage;
            this.knockback = knockback;
        }
    }

    private Type type = Type.SNOW;

    public BeastBall(EntityType<? extends BeastBall> entityType, Level level) {
        super(entityType, level);
    }

    /** Sai dos olhos de quem atira, um pouco abaixo, como as flechas do original. */
    public BeastBall(Level level, LivingEntity owner, Type type) {
        // a bola de terra do yeti do deserto e as bombas têm desenho próprio (o item)
        super(Luminous.BEAST_BALL, owner, level, new ItemStack(java.util.Objects.requireNonNullElse(net.mysticalcreatures.item.GoblinItems.ballItem(type), type.item)));
        this.type = type;
    }

    /** Sem dono, saindo de um ponto (as bolas de fogo do barril ardente). */
    public BeastBall(Level level, double x, double y, double z, Type type) {
        super(Luminous.BEAST_BALL, x, y, z, level, new ItemStack(java.util.Objects.requireNonNullElse(net.mysticalcreatures.item.GoblinItems.ballItem(type), type.item)));
        this.type = type;
    }

    public Type type() {
        return this.type;
    }

    @Override
    protected Item getDefaultItem() {
        return Items.SNOWBALL;
    }

    /** A queda das flechas, que o tiro da Sombra compensa mirando acima do alvo. */
    @Override
    protected double getDefaultGravity() {
        return this.type == Type.HEALING ? 0.0 : 0.05;
    }

    @Override
    protected int getDamage(EntityHitResult hitResult) {
        return this.type.damage;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level && !this.isRemoved()) {
            switch (this.type) {
                case SNOW -> {
                    level.sendParticles(this.getParticle(), this.getX(), this.getY(), this.getZ(), 12, 0.3, 0.3, 0.3, 0.1);
                    level.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY(), this.getZ(), 12, 0.3, 0.3, 0.3, 0.1);
                }
                case DIRT -> level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, this.getX(), this.getY(), this.getZ(), 8, 0.3, 0.3, 0.3, 0.1);
                case HAUNT, TAMED_HAUNT -> level.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY(), this.getZ(), 25, 0.3, 0.3, 0.3, 0.0);
                case BOGGED_HAUNT -> {
                    level.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY(), this.getZ(), 25, 0.3, 0.3, 0.3, 0.0);
                    level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, this.getX(), this.getY(), this.getZ(), 12, 0.3, 0.3, 0.3, 0.0);
                }
                case SPELL -> this.spellTick(level, ParticleTypes.WITCH, 1.0, 1, 60);
                case GREEN_SPELL -> this.spellTick(level, ParticleTypes.HAPPY_VILLAGER, 1.5, 2, 80);
                case PHOENIX_FIRE, BABY_FIRE -> level.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY(), this.getZ(), 12, 0.3, 0.3, 0.3, 0.1);
                case WIND, BABY_WIND -> {
                    if (this.random.nextFloat() < 0.5F) level.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY(), this.getZ(), 12, 0.3, 0.3, 0.3, 0.1);
                }
                case CRIMSON_SPIT, WARPED_SPIT -> level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(this.spitColor(), 1.0F),
                        this.getX(), this.getY(), this.getZ(), 2, 0.1, 0.1, 0.1, 0.0);
                case HEALING -> this.healingTick(level);
                case BARREL_FIRE -> level.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY(), this.getZ(), 2, 0.1, 0.1, 0.1, 0.0);
            }
        }
    }

    /** O feitiço em voo: partículas e lentidão em todo jogador que passa perto. */
    private void spellTick(ServerLevel level, net.minecraft.core.particles.ParticleOptions particle, double radius, int amplifier, int ticks) {
        level.sendParticles(particle, this.getX(), this.getY(), this.getZ(), 8, 0.2, 0.2, 0.2, 0.0);
        for (net.minecraft.world.entity.player.Player player : level.getEntitiesOfClass(net.minecraft.world.entity.player.Player.class, this.getBoundingBox().inflate(radius))) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, amplifier), this.getEffectSource());
        }
    }

    /**
     * A bola de cura não bate em ninguém pelo caminho: olha o trecho que acabou de voar e, se passou pelo dono do
     * droblin, cura e some; em 3 segundos some sozinha.
     */
    private void healingTick(ServerLevel level) {
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY(), this.getZ(), 1, 0.05, 0.05, 0.05, 0.0);
        LivingEntity patient = this.getOwner() instanceof Creature drone ? drone.getOwner() : null;
        if (patient != null && patient.isAlive() && this.getBoundingBox().expandTowards(this.getDeltaMovement().scale(-1.0)).inflate(0.3).intersects(patient.getBoundingBox())) {
            patient.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 2, false, false), this.getEffectSource());
            this.discard();
        } else if (this.tickCount > 60) {
            this.discard();
        }
    }

    private boolean bomb() {
        return this.type == Type.BOMB || this.type == Type.FIRE_BOMB || this.type == Type.GAS_BOMB;
    }

    /** O tiro de goblin atravessa goblins e disfarçados. */
    @Override
    protected boolean canHitEntity(net.minecraft.world.entity.Entity target) {
        return this.type != Type.HEALING && super.canHitEntity(target) && GoblinFaction.canHarm(this, target);
    }

    @Override
    protected void onHitBlock(net.minecraft.world.phys.BlockHitResult hitResult) {
        super.onHitBlock(hitResult);
        // no bloco, a explosão sai no canto dele, como no original
        if (this.bomb() && this.level() instanceof ServerLevel level) this.explode(level, Vec3.atLowerCornerOf(hitResult.getBlockPos()));
        // a bola do barril põe fogo do lado do bloco em que bate, como a bola de fogo pequena do jogo
        if (this.type == Type.BARREL_FIRE && this.level() instanceof ServerLevel level) {
            net.minecraft.core.BlockPos fire = hitResult.getBlockPos().relative(hitResult.getDirection());
            if (level.isEmptyBlock(fire)) level.setBlockAndUpdate(fire, net.minecraft.world.level.block.BaseFireBlock.getState(level, fire));
        }
        if (this.level() instanceof ServerLevel level) RareBeasts.ballLanded(level, this, hitResult.getLocation(), null, false);
    }

    /**
     * A explosão das bombas, que não quebra nada nem fere goblin: a comum dá 6 de dano de explosão (sem autor, então
     * sem empurrão) numa caixa de 8 blocos; a de fogo põe 5 segundos de fogo numa de 6; a de gás dá Cegueira II e
     * Veneno II por 4 segundos numa de 8.
     */
    private void explode(ServerLevel level, Vec3 at) {
        AABB box = new AABB(at, at);
        switch (this.type) {
            case BOMB -> {
                level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 3, 1.0, 1.0, 1.0, 0.0);
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
                level.playSound(null, at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(), net.minecraft.sounds.SoundSource.NEUTRAL, 2.0F, 1.5F);
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box.inflate(4.0), victim -> GoblinFaction.canHarm(this, victim))) {
                    victim.hurtServer(level, level.damageSources().explosion(null, null), 6.0F);
                }
            }
            case FIRE_BOMB -> {
                // no original, uma partícula própria em três rajadas
                level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 1.0, at.z, 75, 2.0, 1.0, 2.0, 0.0);
                level.playSound(null, at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.FIREWORK_ROCKET_BLAST, net.minecraft.sounds.SoundSource.NEUTRAL, 3.0F, 0.5F);
                for (net.minecraft.world.entity.Entity victim : level.getEntities(this, box.inflate(3.0), victim -> GoblinFaction.canHarm(this, victim))) {
                    victim.igniteForSeconds(5.0F);
                }
            }
            case GAS_BOMB -> {
                // no original, uma nuvem própria
                level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(0x7A9A3A, 2.0F), at.x, at.y + 4.0, at.z, 60, 2.0, 2.0, 2.0, 0.0);
                level.playSound(null, at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, net.minecraft.sounds.SoundSource.NEUTRAL, 3.0F, 0.5F);
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box.inflate(4.0), victim -> GoblinFaction.canHarm(this, victim))) {
                    victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 1, false, false), this.getEffectSource());
                    victim.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1, false, false), this.getEffectSource());
                }
            }
            default -> { }
        }
    }

    /** A cor do cuspe dos reis cogumelo. */
    private int spitColor() {
        return this.type == Type.CRIMSON_SPIT ? 0x941717 : 0x12A68C;
    }

    private boolean spell() {
        return this.type == Type.SPELL || this.type == Type.GREEN_SPELL;
    }

    /** O feitiço some onde bate, com o estalo e o pó colorido do original. */
    @Override
    protected void onHit(net.minecraft.world.phys.HitResult hitResult) {
        if (this.spell() && this.level() instanceof ServerLevel level) {
            int color = this.type == Type.SPELL ? 0xAB54AB : 0x00FF59;
            level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(color, 2.0F), this.getX(), this.getY() + 1.0, this.getZ(), 50, 0.5, 0.5, 0.5, 0.0);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), net.minecraft.sounds.SoundEvents.EVOKER_CAST_SPELL, net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 2.0F);
        }
        super.onHit(hitResult);
    }

    @Override
    protected void onHitEntity(EntityHitResult hitResult) {
        boolean blocking = hitResult.getEntity() instanceof LivingEntity living && living.isBlocking();
        super.onHitEntity(hitResult);
        if (this.bomb() && this.level() instanceof ServerLevel level) {
            this.explode(level, this.position());
            return;
        }
        if (!(this.level() instanceof ServerLevel level) || !(hitResult.getEntity() instanceof LivingEntity target)) return;
        if (this.spell()) {
            this.spellHit(level, target, blocking);
            return;
        }
        RareBeasts.ballLanded(level, this, this.position(), target, blocking);
        switch (this.type) {
            case BARREL_FIRE -> target.igniteForSeconds(5.0F);
            case SNOW -> {
                target.setTicksFrozen(target.getTicksFrozen() + 40);
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 1), this.getEffectSource());
            }
            case DIRT -> target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1), this.getEffectSource());
            case HAUNT -> target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 140, 0), this.getEffectSource());
            case BOGGED_HAUNT -> target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 160, 0), this.getEffectSource());
            default -> { }
        }
        // o empurrão de flecha com força 1: 0,6 na direção do voo, menos a resistência do alvo
        if (this.type.knockback > 0) {
            double resist = Math.max(0.0, 1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            Vec3 push = this.getDeltaMovement().multiply(1.0, 0.0, 1.0).normalize().scale(this.type.knockback * 0.6 * resist);
            if (push.lengthSqr() > 0.0) target.push(push.x, 0.1, push.z);
        }
    }

    /**
     * O feitiço que acerta: quem segura o escudo perde 10 (o verde, 12) de durabilidade nele; os outros ficam
     * envenenados por mais 3 segundos além do que já tinham.
     */
    private void spellHit(ServerLevel level, LivingEntity target, boolean blocking) {
        if (blocking) {
            net.minecraft.world.item.ItemStack shield = target.getUseItem();
            if (!shield.isEmpty()) shield.hurtAndBreak(this.type == Type.SPELL ? 10 : 12, target, target.getUsedItemHand());
            level.playSound(null, target.getX(), target.getY(), target.getZ(), net.minecraft.sounds.SoundEvents.SHIELD_BLOCK.value(), net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
        } else {
            MobEffectInstance poison = target.getEffect(MobEffects.POISON);
            int left = poison == null ? 0 : poison.getDuration();
            target.addEffect(new MobEffectInstance(MobEffects.POISON, left + 60, 0), this.getEffectSource());
        }
        if (this.type.knockback > 0) {
            double resist = Math.max(0.0, 1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            Vec3 push = this.getDeltaMovement().multiply(1.0, 0.0, 1.0).normalize().scale(this.type.knockback * 0.6 * resist);
            if (push.lengthSqr() > 0.0) target.push(push.x, 0.1, push.z);
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("BallType", this.type.name());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        try {
            this.type = Type.valueOf(input.getStringOr("BallType", Type.SNOW.name()));
        } catch (IllegalArgumentException e) {
            this.type = Type.SNOW;
        }
    }
}
