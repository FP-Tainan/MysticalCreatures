package net.mysticalcreatures.entity;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.item.LizardItems;
import org.jspecify.annotations.Nullable;

/**
 * Os homens-lagarto do tral. O comum e o guerreiro só golpeiam; o engenheiro atira com a escopeta, dá coronhada de perto
 * e cava quando fica preso; o bruto tem quatro golpes com recarga (esmagada, giro, pisão e o golpe da maça), a cauda que
 * bate em quem está atrás e o elmo que quebra na metade da vida; a mulher-lagarto não luta: foge, cura os parentes e choca
 * filhotes quando está sozinha. Quem usa a cabeça de lagarto engana todos menos o bruto, até bater num deles.
 */
public final class Lizards {
    public static EntityType<LizardBolt> LIZARD_BOLT;

    /** Quem bateu direto num lagarto e quando: o disfarce não vale por 60 s. Guarda só os 128 últimos. */
    private static final Map<UUID, Long> GRUDGES = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Long> eldest) {
            return this.size() > 128;
        }
    };
    static final int GRUDGE_TICKS = 1200;
    /** A espada envenenada custa 40 pepitas de ouro (o zlatnik do original). */
    public static final int SWORD_PRICE = 40;

    static final int SMASH = 2, SPIN = 3, STOMP = 1, SWING = 4;

    private Lizards() {}

    public static void register() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id("lizard_bolt"));
        LIZARD_BOLT = Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
                EntityType.Builder.<LizardBolt>of(LizardBolt::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(4).updateInterval(20).build(key));
    }

    /** O que cada lagarto guarda entre os ticks (nada disso é gravado, como no original). */
    public static final class State {
        int blast, shove, rearm, digTimer, nurtureTimer;
        int action, left, rest, smashCooldown, spinCooldown, stompCooldown;
        public boolean helmetBroken;
        @Nullable LivingEntity swingTarget;
    }

    public static boolean isLizard(@Nullable Entity entity) {
        return entity instanceof Creature creature && creature.kind().brain == Kind.Brain.LIZARD;
    }

    /** O jogador está com a cabeça de lagarto e não bateu em nenhum há 60 s. */
    public static boolean fooledBy(Player player) {
        if (!player.getItemBySlot(EquipmentSlot.HEAD).is(LizardItems.LIZARD_HEAD)) return false;
        Long last = GRUDGES.get(player.getUUID());
        return last == null || player.level().getGameTime() - last >= GRUDGE_TICKS;
    }

    /** Esquece todos os rancores (as provas). */
    public static void forgetGrudges() {
        GRUDGES.clear();
    }

    // ---------------------------------------------------------------- metas

    static void registerGoals(Creature mob, GoalSelector goals, GoalSelector targets) {
        Kind.Lizard lizard = mob.kind().lizard;
        goals.addGoal(1, new FloatGoal(mob));
        if (lizard == Kind.Lizard.WOMAN) {
            // foge de quem não está disfarçado; os golems ainda a atacam, por ser monstro
            goals.addGoal(2, new AvoidEntityGoal<>(mob, Player.class, target -> !(target instanceof Player player && fooledBy(player)), 6.0F, 1.1, 1.35,
                    EntitySelector.NO_CREATIVE_OR_SPECTATOR::test));
            goals.addGoal(3, new RandomStrollGoal(mob, 0.9));
            goals.addGoal(4, new RandomLookAroundGoal(mob));
            return;
        }
        switch (lizard) {
            // a escopeta: um tiro a cada 2 s, a até 14 blocos, sem desistir enquanto houver alvo
            case ENGINEER -> goals.addGoal(2, new RangedAttackGoal(mob, 1.25, 40, 14.0F) {
                @Override
                public boolean canContinueToUse() {
                    return this.canUse();
                }
            });
            // o golpe da maça começa pelo ataque comum e o dano sai depois; parado enquanto um golpe roda
            case BRUTE -> goals.addGoal(2, new MeleeAttackGoal(mob, 1.1, false) {
                @Override
                public boolean canUse() {
                    return ((Creature) this.mob).lizardState().left == 0 && super.canUse();
                }

                @Override
                public boolean canContinueToUse() {
                    return ((Creature) this.mob).lizardState().left == 0 && super.canContinueToUse();
                }
            });
            default -> goals.addGoal(2, new MeleeAttackGoal(mob, 1.3, false));
        }
        goals.addGoal(4, new RandomStrollGoal(mob, lizard == Kind.Lizard.BRUTE ? 0.9 : 1.0));
        goals.addGoal(5, new RandomLookAroundGoal(mob));
        targets.addGoal(6, new Revenge(mob));
        // o bruto não cai no disfarce
        boolean brute = lizard == Kind.Lizard.BRUTE;
        targets.addGoal(7, new NearestAttackableTargetGoal<>(mob, Player.class, 10, true, true,
                brute ? null : (target, level) -> !(target instanceof Player player && fooledBy(player))));
        targets.addGoal(8, new NearestAttackableTargetGoal<>(mob, Villager.class, true, true));
        targets.addGoal(9, new NearestAttackableTargetGoal<>(mob, IronGolem.class, true, true));
    }

    /** O revide avisa os da mesma espécie por perto, como no original (lá, os da mesma classe). */
    private static final class Revenge extends HurtByTargetGoal {
        Revenge(Creature mob) {
            super(mob);
            this.setAlertOthers();
        }

        @Override
        protected void alertOther(Mob other, LivingEntity hurtByMob) {
            if (other.getType() == this.mob.getType()) super.alertOther(other, hurtByMob);
        }
    }

    // ---------------------------------------------------------------- ganchos da criatura

    /** Bater direto num lagarto acaba com o disfarce por 60 s. */
    static void beforeHurt(Creature mob, ServerLevel level, DamageSource source) {
        if (source.getDirectEntity() instanceof Player player) GRUDGES.put(player.getUUID(), level.getGameTime());
    }

    static void tick(Creature mob, ServerLevel level) {
        switch (mob.kind().lizard) {
            case ENGINEER -> engineerTick(mob, level);
            case BRUTE -> bruteTick(mob, level);
            case WOMAN -> womanTick(mob, level);
            default -> { }
        }
    }

    /** O engenheiro só arma o tiro: o projétil sai 4 ticks depois, com o clarão do cano. */
    static void armShot(Creature mob) {
        State state = mob.lizardState();
        if (state.blast > 0 || state.shove > 0) return;
        state.blast = 9;
        mob.setAction(Creature.Action.SHOOT);
    }

    /** O bruto não bate na hora: começa o golpe da maça, que acerta no 18º tick. */
    static boolean startSwing(Creature mob, Entity target) {
        State state = mob.lizardState();
        if (state.left > 0 || !(target instanceof LivingEntity living)) return false;
        state.swingTarget = living;
        start(mob, state, SWING);
        return true;
    }

    /** A troca da mulher-lagarto: com o disfarce, 40 pepitas de ouro pela espada envenenada. */
    static @Nullable InteractionResult interact(Creature mob, Player player, InteractionHand hand) {
        if (mob.kind().lizard != Kind.Lizard.WOMAN || !fooledBy(player)) return null;
        if (!(mob.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        boolean free = player.hasInfiniteMaterials();
        if (!free && player.getInventory().countItem(Items.GOLD_NUGGET) < SWORD_PRICE) {
            player.sendOverlayMessage(Component.translatable("entity.mysticalcreatures.lizard_woman.not_enough", SWORD_PRICE));
            return InteractionResult.SUCCESS;
        }
        if (!free) player.getInventory().clearOrCountMatchingItems(stack -> stack.is(Items.GOLD_NUGGET), false, SWORD_PRICE, player.inventoryMenu.getCraftSlots());
        ItemStack sword = new ItemStack(LizardItems.POISONOUS_SWORD);
        player.getInventory().placeItemBackInInventory(sword, net.minecraft.util.Prediction.SERVER_ONLY);
        mob.playSound(SoundEvents.VILLAGER_YES, 1.0F, 0.8F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, mob.getX(), mob.getY() + 2.0, mob.getZ(), 8, 0.4, 0.4, 0.4, 0.0);
        player.sendOverlayMessage(Component.translatable("entity.mysticalcreatures.lizard_woman.trade_done"));
        return InteractionResult.SUCCESS;
    }

    // ---------------------------------------------------------------- engenheiro

    private static void engineerTick(Creature mob, ServerLevel level) {
        State state = mob.lizardState();
        LivingEntity target = mob.getTarget();
        if (target != null && isLizard(target)) {
            mob.setTarget(null);
            target = null;
        }
        boolean hasTarget = target != null && target.isAlive();
        mob.setAggressive(hasTarget);
        if (state.rearm > 0) state.rearm--;
        if (state.blast > 0) {
            state.blast--;
            if (state.blast == 4 && hasTarget) loose(mob, level, target);
            if (state.blast == 0 && mob.action() == Creature.Action.SHOOT) mob.setAction(Creature.Action.NONE);
        }
        if (state.shove > 0) {
            state.shove--;
            if (state.shove == 9 && hasTarget && mob.distanceToSqr(target) <= 4.4 * 4.4) {
                mob.doHurtTarget(level, target);
                float yaw = mob.getYRot() * Mth.DEG_TO_RAD;
                target.knockback(1.1, Mth.sin(yaw), -Mth.cos(yaw), mob.damageSources().mobAttack(mob), 0.0F);
                target.syncVelocity = true;
            }
            if (state.shove == 0 && mob.action() == Creature.Action.ATTACK) mob.setAction(Creature.Action.NONE);
        } else if (hasTarget && state.blast == 0 && state.rearm == 0 && mob.distanceToSqr(target) <= 3.8 * 3.8 && mob.getSensing().hasLineOfSight(target)) {
            // coronhada de perto: 17 ticks, o golpe sai no 8º
            state.shove = 17;
            state.rearm = 40;
            mob.setAction(Creature.Action.ATTACK);
        }
        if (hasTarget && ++state.digTimer >= 30) {
            state.digTimer = 0;
            dig(mob, level, target);
        }
    }

    private static void loose(Creature mob, ServerLevel level, LivingEntity target) {
        LizardBolt bolt = new LizardBolt(LIZARD_BOLT, mob, level);
        double dx = target.getX() - mob.getX();
        double dy = target.getY(1.0 / 3.0) - bolt.getY();
        double dz = target.getZ() - mob.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        bolt.shoot(dx, dy + horizontal * 0.2, dz, 1.6F, 14 - level.getDifficulty().getId() * 4);
        level.addFreshEntity(bolt);
        play(mob, "lizards.shot", 1.0F, 0.95F + mob.getRandom().nextFloat() * 0.1F);
    }

    /**
     * Preso a caminho do alvo, o engenheiro quebra o bloco à frente (pés, meio ou cabeça); com o alvo acima, o bloco à
     * frente um acima. Um por vez, sem soltar o bloco, e só com a regra de mobs destruírem blocos ligada.
     */
    private static void dig(Creature mob, ServerLevel level, LivingEntity target) {
        if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) return;
        Direction facing = mob.getDirection();
        BlockPos front = mob.blockPosition().relative(facing);
        if (mob.getNavigation().isDone() && mob.distanceToSqr(target) > 4.0) {
            for (BlockPos pos : List.of(front, front.above(), front.above(2))) {
                if (diggable(level, pos)) {
                    level.destroyBlock(pos, false, mob);
                    play(mob, "lizards.dig", 0.9F, 0.7F);
                    return;
                }
            }
        } else if (target.getY() > mob.getY() + 1.0 && diggable(level, front.above())) {
            level.destroyBlock(front.above(), false, mob);
            play(mob, "lizards.dig", 0.8F, 1.0F);
        }
    }

    private static boolean diggable(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty() || state.getPistonPushReaction() == PushReaction.IMMOVEABLE) return false;
        float hardness = state.getDestroySpeed(level, pos);
        return hardness >= 0.0F && hardness <= 5.0F;
    }

    // ---------------------------------------------------------------- bruto

    private static void bruteTick(Creature mob, ServerLevel level) {
        if (mob.isDeadOrDying()) return;
        State state = mob.lizardState();
        // o elmo cai na primeira vez que a vida chega à metade
        if (!state.helmetBroken && mob.getHealth() <= mob.getMaxHealth() / 2.0F) {
            state.helmetBroken = true;
            level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.ITEM_BREAK.value(), SoundSource.HOSTILE, 1.5F, 0.7F);
            level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.SHIELD_BREAK.value(), SoundSource.HOSTILE, 1.0F, 0.6F);
        }
        tail(mob, level);
        if (state.left > 0) {
            mob.getNavigation().stop();
            int elapsed = duration(state.action) - state.left + 1;
            state.left--;
            impact(mob, level, state, elapsed);
            if (state.left == 0) {
                state.action = 0;
                state.swingTarget = null;
                state.rest = 20;
                mob.setAction(Creature.Action.NONE);
            }
            return;
        }
        if (state.rest > 0) state.rest--;
        if (state.smashCooldown > 0) state.smashCooldown--;
        if (state.spinCooldown > 0) state.spinCooldown--;
        if (state.stompCooldown > 0) state.stompCooldown--;
        LivingEntity target = mob.getTarget();
        if (state.rest > 0 || target == null || !target.isAlive()) return;
        double distance = mob.distanceTo(target);
        if (mob.getHealth() <= 150.0F && distance < 5.0 && state.smashCooldown == 0) {
            state.smashCooldown = 260;
            start(mob, state, SMASH);
        } else if (state.spinCooldown == 0 && enemies(mob, level, 6.5).size() >= 2) {
            state.spinCooldown = 220;
            start(mob, state, SPIN);
        } else if (distance < 11.0 && state.stompCooldown == 0 && mob.getRandom().nextInt(60) == 0) {
            state.stompCooldown = 300;
            start(mob, state, STOMP);
        }
    }

    private static void start(Creature mob, State state, int action) {
        state.action = action;
        state.left = duration(action);
        mob.getNavigation().stop();
        mob.setAction(switch (action) {
            case STOMP -> Creature.Action.ATTACK2;
            case SMASH -> Creature.Action.ATTACK3;
            case SPIN -> Creature.Action.SLAM;
            default -> Creature.Action.ATTACK;
        });
    }

    static int duration(int action) {
        return switch (action) {
            case STOMP -> 48;
            case SMASH, SPIN -> 45;
            case SWING -> 32;
            default -> 0;
        };
    }

    private static void impact(Creature mob, ServerLevel level, State state, int tick) {
        switch (state.action) {
            case SMASH -> {
                if (tick != 24) return;
                for (LivingEntity enemy : enemies(mob, level, 5.0)) {
                    if (hit(mob, level, enemy, 20.0F, 1.4, -0.4)) enemy.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 200, 2), mob);
                }
                ripple(mob, level, 5.0);
                shake(mob, level, 9.0, 0.6);
                play(mob, "lizards.rumble", 1.4F, 1.1F);
            }
            case SPIN -> {
                if (tick != 20 && tick != 32) return;
                for (LivingEntity enemy : enemies(mob, level, 6.5)) hit(mob, level, enemy, 7.0F, 1.8, 0.0);
                play(mob, "lizard_brute.ambient", 1.2F, 0.9F);
            }
            case STOMP -> {
                if (tick != 30) return;
                for (LivingEntity enemy : enemies(mob, level, 11.0)) hit(mob, level, enemy, 5.0F, 2.6, 0.55);
                ripple(mob, level, 11.0);
                shake(mob, level, 15.0, 0.8);
                if (level.getGameRules().get(GameRules.MOB_GRIEFING)) liftBlocks(mob, level);
                play(mob, "lizard_brute.step", 1.6F, 0.7F);
                play(mob, "lizard_brute.ambient", 1.4F, 1.0F);
            }
            case SWING -> {
                LivingEntity target = state.swingTarget;
                if (tick != 18 || target == null || !target.isAlive() || mob.distanceTo(target) > 6.0) return;
                hit(mob, level, target, (float) mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE), 1.2, 0.0);
                shake(mob, level, 6.0, 0.15);
            }
            default -> { }
        }
    }

    /** Fere e empurra para longe do bruto (e para cima ou para baixo); o dano é de golpe de mob. */
    private static boolean hit(Creature mob, ServerLevel level, LivingEntity enemy, float damage, double push, double lift) {
        boolean hurt = enemy.hurtServer(level, mob.damageSources().mobAttack(mob), damage);
        if (hurt) {
            Vec3 away = enemy.position().subtract(mob.position()).multiply(1.0, 0.0, 1.0);
            away = away.lengthSqr() < 1.0E-4 ? Vec3.ZERO : away.normalize().scale(push * Math.max(0.0, 1.0 - enemy.getAttributeValue(
                    net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE)));
            enemy.push(away.x, lift, away.z);
            enemy.syncVelocity = true;
        }
        return hurt;
    }

    /** Os seres vivos numa caixa em volta do bruto, menos lagartos e jogadores no criativo ou espectador. */
    static List<LivingEntity> enemies(Creature mob, ServerLevel level, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(radius),
                entity -> entity != mob && entity.isAlive() && !isLizard(entity) && !(entity instanceof Player player && (player.isCreative() || player.isSpectator())));
    }

    /** A cauda bate em quem está atrás (a cada vez que o ferido pode apanhar de novo). */
    private static void tail(Creature mob, ServerLevel level) {
        Vec3 back = Vec3.directionFromRotation(0.0F, mob.getYRot()).scale(-1.0);
        Vec3 center = mob.position().add(back.scale(2.6)).add(0.0, 2.2, 0.0);
        AABB box = new AABB(center, center).inflate(1.2, 2.0, 1.2).expandTowards(back.scale(1.8));
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, box, entity -> entity != mob && entity.isAlive() && entity.hurtTime == 0
                && !isLizard(entity) && !(entity instanceof Player player && (player.isCreative() || player.isSpectator())))) {
            if (entity.hurtServer(level, mob.damageSources().mobAttack(mob), 5.0F)) {
                entity.push(back.x * 3.0, 0.4, back.z * 3.0);
                entity.syncVelocity = true;
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, entity.getX(), entity.getY(0.5), entity.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }

    /** Anéis de pedaços do chão em volta do bruto. */
    private static void ripple(Creature mob, ServerLevel level, double radius) {
        BlockState ground = level.getBlockState(mob.blockPosition().below());
        if (ground.isAir()) return;
        BlockParticleOption particle = new BlockParticleOption(ParticleTypes.BLOCK, ground);
        for (int ring = 1; ring <= 8; ring++) {
            double r = radius * ring / 8.0;
            int points = 6 + ring * 3;
            for (int i = 0; i < points; i++) {
                double angle = Math.PI * 2.0 * i / points;
                level.sendParticles(particle, mob.getX() + Math.cos(angle) * r, mob.getY() + 0.1, mob.getZ() + Math.sin(angle) * r, 2, 0.1, 0.05, 0.1, 0.0);
            }
            level.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY() + 0.2, mob.getZ(), 4, r * 0.5, 0.1, r * 0.5, 0.01);
        }
    }

    /** O tremor: empurra os jogadores por perto, mais forte quanto mais perto. */
    private static void shake(Creature mob, ServerLevel level, double radius, double strength) {
        for (Player player : level.getEntitiesOfClass(Player.class, mob.getBoundingBox().inflate(radius), player -> !player.isSpectator())) {
            double distance = player.distanceTo(mob);
            if (distance > radius) continue;
            double force = strength * (1.0 - distance / radius);
            Vec3 away = player.position().subtract(mob.position()).multiply(1.0, 0.0, 1.0);
            if (away.lengthSqr() > 1.0E-4) away = away.normalize();
            player.push(away.x * force * 0.5, force * 0.3, away.z * force * 0.5);
            player.syncVelocity = true;
        }
    }

    /** O pisão faz pular os blocos cheios do chão em volta (1 em 3 colunas), que voltam ao lugar sem ferir ninguém. */
    private static void liftBlocks(Creature mob, ServerLevel level) {
        BlockPos center = mob.blockPosition();
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance < 1.0 || distance > 4.5 || mob.getRandom().nextInt(3) != 0) continue;
                BlockPos pos = center.offset(dx, -1, dz);
                BlockState state = level.getBlockState(pos);
                if (!state.isCollisionShapeFullBlock(level, pos) || state.hasBlockEntity() || !level.getBlockState(pos.above()).isAir()) continue;
                if (state.getDestroySpeed(level, pos) < 0.0F) continue;
                FallingBlockEntity falling = FallingBlockEntity.fall(level, pos, state);
                falling.dropItem = false;
                falling.setDeltaMovement(0.0, 0.42 - distance * 0.05 + mob.getRandom().nextDouble() * 0.08, 0.0);
            }
        }
    }

    // ---------------------------------------------------------------- mulher-lagarto

    private static void womanTick(Creature mob, ServerLevel level) {
        Player near = level.getNearestPlayer(mob, 6.0);
        mob.setAggressive(near != null && !near.isCreative() && !near.isSpectator() && !fooledBy(near));
        State state = mob.lizardState();
        if (++state.nurtureTimer < 40) return;
        state.nurtureTimer = 0;
        // cura os lagartos por perto; sozinha, às vezes choca um filhote
        List<Creature> kin = level.getEntitiesOfClass(Creature.class, mob.getBoundingBox().inflate(17.0, 8.5, 17.0), Lizards::isKin);
        if (!kin.isEmpty()) {
            for (Creature lizard : kin) {
                lizard.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0), mob);
                level.sendParticles(ParticleTypes.HEART, lizard.getX(), lizard.getY() + 2.2, lizard.getZ(), 2, 0.3, 0.3, 0.3, 0.0);
            }
        } else if (mob.getRandom().nextInt(300) == 0) {
            hatch(mob, level);
        }
    }

    private static boolean isKin(Creature creature) {
        Kind.Lizard lizard = creature.kind().lizard;
        return creature.isAlive() && (lizard == Kind.Lizard.LIZARD || lizard == Kind.Lizard.WARRIOR || lizard == Kind.Lizard.ENGINEER);
    }

    /** Um lagarto, guerreiro ou engenheiro (um terço cada) nasce a até 2 blocos, com fumacinha. */
    public static @Nullable Creature hatch(Creature mob, ServerLevel level) {
        String id = switch (mob.getRandom().nextInt(3)) {
            case 0 -> "lizard";
            case 1 -> "lizard_warrior";
            default -> "lizard_engineer";
        };
        BlockPos pos = BlockPos.containing(mob.getX() + mob.getRandom().nextInt(5) - 2, mob.getY(), mob.getZ() + mob.getRandom().nextInt(5) - 2);
        Creature hatchling = Kind.byId(id).type().spawn(level, pos, EntitySpawnReason.MOB_SUMMONED);
        if (hatchling != null) level.sendParticles(ParticleTypes.POOF, hatchling.getX(), hatchling.getY() + 0.5, hatchling.getZ(), 10, 0.4, 0.4, 0.4, 0.02);
        return hatchling;
    }

    private static void play(Creature mob, String event, float volume, float pitch) {
        SoundEvent sound = MysticalCreatures.sound(event);
        if (sound != null) mob.playSound(sound, volume, pitch);
    }

    /** O dano do veneno da espada: Veneno II por 13 s em quem apanha. */
    public static void poison(LivingEntity target, LivingEntity attacker) {
        target.addEffect(new MobEffectInstance(MobEffects.POISON, 260, 1), attacker);
    }
}
