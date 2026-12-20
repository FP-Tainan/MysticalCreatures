package net.mysticalcreatures.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowMobGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/**
 * Os goblins do Goblins Tyranny, menos o combate ({@link GoblinCombat}) e a facção ({@link GoblinFaction}): as metas de
 * cada um, o sono em casa à noite, o grupo que acorda quando um apanha ou é tocado, o escudo dos guerreiros, a troca do
 * andarilho, a vida curta e a explosão do grobô, o glitteron que se doma com carne e junta o que acha no chão e o
 * glitteron gordo que qualquer um monta.
 *
 * <p>Até a fatia dos itens, a carne de goblin, a moeda e a armadura do glitteron são etiquetas de item: a carne vale
 * carne podre, a moeda vale pepita de ouro e a armadura ainda não tem item.
 */
public final class Goblins {
    public static final TagKey<Item> GLITTERON_FOOD = itemTag("glitteron_food");
    public static final TagKey<Item> GLITTERON_ARMOR = itemTag("glitteron_armor");
    public static final TagKey<Item> COIN = itemTag("goblin_coin");
    public static final TagKey<Item> PRIZES = itemTag("wanderer_prizes");

    /** Os prêmios do andarilho que ainda vão cair: onde ele estava no clique, 75 ticks depois. */
    private static final List<Prize> PENDING = new ArrayList<>();

    private record Prize(ResourceKey<Level> level, Vec3 pos, long due) {}

    private Goblins() {
    }

    private static TagKey<Item> itemTag(String name) {
        return TagKey.create(Registries.ITEM, MysticalCreatures.id(name));
    }

    /** O que cada goblin guarda além do que o jogo guarda. */
    public static final class State {
        public boolean hasHome;
        public double homeX, homeY, homeZ;
        public boolean acting, onBattle, interrupt;
        /** Ticks desde o começo da ação (o "IA" do original), que o escudo lê. */
        public int elapsed;
        public @Nullable UUID ignored;
        public long ignoreUntil;
        public long shieldDisabledUntil;
        public @Nullable UUID healer;
        public long healReservedUntil;
        /** A engenheira que invocou este grobô. */
        public @Nullable UUID engineer;
        public int goldTicks;
        /** O glitteron sentado (no original, agachado e com a marca "Sitting"). */
        public boolean sitting;
        /** Taverna: a recarga e os momentos da onda do bardo, a música, o aceno do taverneiro e o fim da animação de um golpe só. */
        public int cooldown, shockAt = -1, waveAt = -1, musicPausedUntil, note, hello, actionUntil;
        @Nullable SimpleContainer inventory;

        void setHome(Mob mob) {
            this.hasHome = true;
            this.homeX = mob.getX();
            this.homeY = mob.getY();
            this.homeZ = mob.getZ();
        }
    }

    /** O fogo amigo e os prêmios do andarilho. */
    public static void register() {
        // goblin não fere goblin nem disfarçado; o golpe nos próprios goblins já foi barrado em Creature
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> GoblinFaction.canHarm(source.getEntity(), entity));
        ServerTickEvents.END_LEVEL_TICK.register(Goblins::dropPrizes);
        PackMenu.register();
    }

    // ---------------------------------------------------------------- metas

    static void registerGoals(Creature mob, GoalSelector goals, GoalSelector targets) {
        Kind.Goblin goblin = mob.kind().goblin;
        if (Tavern.handles(goblin)) {
            Tavern.registerGoals(mob, goblin, goals, targets);
            return;
        }
        // "acordado" é não estar agachado; as condições leem o estado tarde, porque o jogo chama isto no construtor
        BooleanSupplier awake = () -> !mob.isShiftKeyDown();
        BooleanSupplier idle = () -> mob.getTarget() == null && !mob.isShiftKeyDown();
        BooleanSupplier free = () -> !mob.goblinState().acting && !mob.isShiftKeyDown();
        GoblinCombat.Role role = GoblinCombat.roleOf(goblin);
        switch (goblin) {
            case HUNTER, HUNTSMAN, ENGINEER, ENGINEERESS -> {
                boolean archer = goblin == Kind.Goblin.HUNTER || goblin == Kind.Goblin.HUNTSMAN;
                goals.addGoal(0, new GoblinCombat(mob, role));
                goals.addGoal(1, when(new GoblinFaction.Look(mob, Player.class, 32.0F), idle));
                targets.addGoal(2, when(new GoblinFaction.PlayerTarget(mob), awake));
                float flee = archer ? 5.0F : goblin == Kind.Goblin.ENGINEER ? 6.0F : 8.0F;
                goals.addGoal(3, when(new GoblinFaction.Avoid<>(mob, Player.class, flee, archer ? 0.8 : 1.2, archer ? 1.0 : 1.4), free));
                goals.addGoal(5, when(new RandomStrollGoal(mob, goblin == Kind.Goblin.ENGINEER ? 1.0 : 0.8), idle));
                goals.addGoal(6, when(new RandomLookAroundGoal(mob), idle));
                goals.addGoal(7, new FloatGoal(mob));
            }
            case GOBS -> {
                goals.addGoal(0, new GoblinCombat(mob, role));
                targets.addGoal(1, when(new GoblinFaction.PlayerTarget(mob), awake));
                goals.addGoal(3, when(new RandomStrollGoal(mob, 1.0), awake));
                targets.addGoal(4, new HurtByTargetGoal(mob));
                goals.addGoal(5, new RandomLookAroundGoal(mob));
                goals.addGoal(6, new FloatGoal(mob));
            }
            case CAVE -> {
                // não passeia: só foge de qualquer bicho que não seja goblin
                goals.addGoal(1, new GoblinFaction.Avoid<>(mob, LivingEntity.class, 20.0F, 1.0, 1.0));
                goals.addGoal(2, new RandomLookAroundGoal(mob));
                goals.addGoal(3, new FloatGoal(mob));
            }
            case KNIGHT, CHAMPION, LEADER -> {
                goals.addGoal(0, new GoblinCombat(mob, role));
                goals.addGoal(1, when(new GoblinFaction.Look(mob, Player.class, 16.0F), idle));
                targets.addGoal(3, when(new GoblinFaction.PlayerTarget(mob), awake));
                goals.addGoal(4, when(new RandomStrollGoal(mob, 0.8), idle));
                goals.addGoal(5, when(new RandomLookAroundGoal(mob), idle));
                goals.addGoal(6, new FloatGoal(mob));
            }
            case SHAMAN -> {
                // o xamã mira e foge até "dormindo"; só o passeio respeita o sono
                goals.addGoal(0, new GoblinCombat(mob, role));
                goals.addGoal(1, when(new GoblinFaction.Avoid<>(mob, Player.class, 2.0F, 0.7, 0.7), () -> !mob.goblinState().acting));
                targets.addGoal(2, new GoblinFaction.PlayerTarget(mob));
                goals.addGoal(4, when(new WaterAvoidingRandomStrollGoal(mob, 0.7), idle));
                targets.addGoal(5, new HurtByTargetGoal(mob));
                goals.addGoal(6, new RandomLookAroundGoal(mob));
                goals.addGoal(7, new FloatGoal(mob));
            }
            case BLACKSMITH -> {
                // fica na forja: não passeia nem procura ninguém, só revida
                goals.addGoal(0, new GoblinCombat(mob, role));
                goals.addGoal(1, when(new GoblinFaction.Look(mob, Player.class, 6.0F), awake));
                targets.addGoal(3, new HurtByTargetGoal(mob));
                goals.addGoal(4, new FloatGoal(mob));
            }
            case WANDERER -> {
                goals.addGoal(1, new TemptGoal(mob, 0.5, stack -> stack.is(COIN), false));
                goals.addGoal(2, new RandomStrollGoal(mob, 0.5));
                goals.addGoal(3, new RandomLookAroundGoal(mob));
                goals.addGoal(4, new FloatGoal(mob));
            }
            case GROBOT -> goals.addGoal(0, new GoblinCombat(mob, role));
            case GLITTERON -> {
                goals.addGoal(1, when(new PetGoals.Follow(mob, 0.9, 6.0F, 2.0F), awake));
                goals.addGoal(2, when(new TemptGoal(mob, 0.7, stack -> stack.is(GLITTERON_FOOD), false), awake));
                goals.addGoal(3, when(new WaterAvoidingRandomStrollGoal(mob, 0.5), awake));
                goals.addGoal(4, when(new RandomLookAroundGoal(mob), awake));
                goals.addGoal(5, new FloatGoal(mob));
            }
            case CHUBBY -> {
                goals.addGoal(1, new WaterAvoidingRandomStrollGoal(mob, 1.0));
                goals.addGoal(2, new FollowMobGoal(mob, 1.0, 10.0F, 5.0F));
                goals.addGoal(3, new RandomLookAroundGoal(mob));
                goals.addGoal(4, new FloatGoal(mob));
            }
            default -> { }
        }
    }

    /** A meta só roda (e continua) enquanto a condição vale. */
    static Goal when(Goal goal, BooleanSupplier condition) {
        Goal gated = new Goal() {
            @Override
            public boolean canUse() {
                return condition.getAsBoolean() && goal.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return condition.getAsBoolean() && goal.canContinueToUse();
            }

            @Override
            public boolean isInterruptable() {
                return goal.isInterruptable();
            }

            @Override
            public void start() {
                goal.start();
            }

            @Override
            public void stop() {
                goal.stop();
            }

            @Override
            public boolean requiresUpdateEveryTick() {
                return goal.requiresUpdateEveryTick();
            }

            @Override
            public void tick() {
                goal.tick();
            }
        };
        gated.setFlags(goal.getFlags());
        return gated;
    }

    // ---------------------------------------------------------------- tick

    static void tick(Creature mob, ServerLevel level) {
        State state = mob.goblinState();
        Kind.Goblin goblin = mob.kind().goblin;
        if (GoblinFaction.isGoblin(mob)) GoblinFaction.updateCombat(mob);
        if (Tavern.handles(goblin)) {
            Tavern.tick(mob, level, state);
            return;
        }
        boolean canRest = mob.getTarget() == null && !state.acting;
        switch (goblin) {
            case HUNTER, HUNTSMAN, KNIGHT, CHAMPION, LEADER, SHAMAN, ENGINEER, ENGINEERESS -> GoblinFaction.updateRest(mob, canRest, true);
            case GOBS -> {
                // corre com alvo
                AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
                double wanted = mob.getTarget() != null ? 0.3 : 0.2;
                if (speed != null && speed.getBaseValue() != wanted) speed.setBaseValue(wanted);
                GoblinFaction.updateRest(mob, canRest, false);
            }
            case BLACKSMITH -> GoblinFaction.updateRest(mob, canRest, false);
            case GROBOT -> tickGrobot(mob, level, state);
            case WANDERER -> {
                if (state.goldTicks > 0 && --state.goldTicks == 0 && mob.action() == Creature.Action.GOLD) mob.setAction(Creature.Action.NONE);
            }
            case GLITTERON -> {
                if (mob.isTame()) tickGlitteron(mob, level, state);
            }
            default -> { }
        }
    }

    /**
     * Perde 0,005 de vida por tick (10 segundos, sem morte de verdade: sem som nem saque) e, sem alvo, anda reto a 0,1
     * bloco por tick para onde olha, soltando fumaça.
     */
    private static void tickGrobot(Creature mob, ServerLevel level, State state) {
        if (mob.isShiftKeyDown()) {
            mob.getNavigation().stop();
            mob.setDeltaMovement(mob.getDeltaMovement().multiply(0.0, 1.0, 0.0));
            return;
        }
        mob.setHealth(Math.max(0.0F, mob.getHealth() - 0.005F));
        if (mob.getTarget() == null && !state.acting) {
            Vec3 look = mob.getLookAngle();
            mob.setDeltaMovement(look.x * 0.1, mob.getDeltaMovement().y, look.z * 0.1);
        }
        if (mob.tickCount % 12 == 0) level.sendParticles(ParticleTypes.SMOKE, mob.getX(), mob.getY() + 0.6, mob.getZ(), 1, 0.2, 0.2, 0.2, 0.0);
    }

    /**
     * O glitteron domado: a armadura (20 de armadura e a textura dela), sentado não faz nada, e senão vai atrás do
     * item mais perto a até 12 blocos que caiba inteiro no bolso e não esteja a 4 blocos de um jogador (ou de uma
     * flecha, até as que o jogador não pegaria) e o engole ao chegar a 2 blocos.
     */
    private static void tickGlitteron(Creature mob, ServerLevel level, State state) {
        SimpleContainer pack = inventory(mob);
        boolean armored = pack.getItem(0).is(GLITTERON_ARMOR);
        if (mob.getSkin() != (armored ? 1 : -1)) mob.setSkin(armored ? 1 : -1);
        AttributeInstance armor = mob.getAttribute(Attributes.ARMOR);
        double wanted = armored ? 20.0 : mob.kind().armor;
        if (armor != null && armor.getBaseValue() != wanted) armor.setBaseValue(wanted);
        if (state.sitting) {
            mob.setShiftKeyDown(true);
            mob.setSprinting(false);
            mob.getNavigation().stop();
            return;
        }
        ItemStack stored = pack.getItem(1);
        int capacity = Math.min(64, stored.isEmpty() ? 64 : stored.getMaxStackSize());
        if (stored.getCount() >= capacity) {
            mob.setSprinting(false);
            return;
        }
        AABB area = AABB.ofSize(mob.position(), 24.0, 24.0, 24.0);
        List<Player> players = level.getEntitiesOfClass(Player.class, area.inflate(4.0), Player::isAlive);
        Entity target = nearest(mob, level.getEntitiesOfClass(ItemEntity.class, area,
                item -> item.isAlive() && fits(item.getItem(), stored, capacity) && awayFromPlayers(item, players)));
        if (target == null) {
            target = nearest(mob, level.getEntitiesOfClass(Arrow.class, area,
                    arrow -> arrow.isAlive() && fits(pickup(arrow), stored, capacity) && awayFromPlayers(arrow, players)));
        }
        if (target == null) {
            mob.setSprinting(false);
            return;
        }
        if (AABB.ofSize(mob.position(), 4.0, 4.0, 4.0).intersects(target.getBoundingBox())) {
            ItemStack taken = target instanceof ItemEntity item ? item.getItem() : pickup((Arrow) target);
            pack.setItem(1, stored.isEmpty() ? taken.copy() : stored.copyWithCount(stored.getCount() + taken.getCount()));
            target.discard();
            mob.setSprinting(false);
            return;
        }
        mob.setSprinting(true);
        if (mob.getNavigation().isDone() || mob.tickCount % 10 == 0) mob.getNavigation().moveTo(target, 1.0);
    }

    private static ItemStack pickup(AbstractArrow arrow) {
        return arrow.getPickupItemStackOrigin();
    }

    private static boolean fits(ItemStack stack, ItemStack stored, int capacity) {
        return !stack.isEmpty() && (stored.isEmpty() || ItemStack.isSameItemSameComponents(stored, stack))
                && stored.getCount() + stack.getCount() <= Math.min(capacity, stack.getMaxStackSize());
    }

    private static boolean awayFromPlayers(Entity item, List<Player> players) {
        AABB around = AABB.ofSize(item.position(), 8.0, 8.0, 8.0);
        for (Player player : players) if (player.getBoundingBox().intersects(around)) return false;
        return true;
    }

    private static <T extends Entity> @Nullable T nearest(Mob mob, List<T> candidates) {
        return candidates.stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
    }

    // ---------------------------------------------------------------- dano

    /** Antes do dano: imunidades do grobô e dos glitterons, o grupo que acorda, o fogo amigo e o escudo. */
    static boolean beforeHurt(Creature mob, ServerLevel level, DamageSource source) {
        Kind.Goblin goblin = mob.kind().goblin;
        if (Tavern.handles(goblin)) {
            if (!Tavern.beforeHurt(mob, level, source) || !GoblinFaction.canHarm(source.getEntity(), mob)) return false;
            Tavern.afterHurt(mob);
            return true;
        }
        Entity direct = source.getDirectEntity();
        if ((goblin == Kind.Goblin.GROBOT || goblin == Kind.Goblin.GLITTERON || goblin == Kind.Goblin.CHUBBY)
                && (direct instanceof AbstractThrownPotion || direct instanceof AreaEffectCloud)) {
            return false;
        }
        // acorda antes do dano, mesmo que o escudo ou o fogo amigo o barrem depois
        if (wakesUp(goblin)) wakeUp(mob, level, source.getEntity());
        if (!GoblinFaction.canHarm(source.getEntity(), mob)) return false;
        return !(goblin == Kind.Goblin.KNIGHT || goblin == Kind.Goblin.CHAMPION || goblin == Kind.Goblin.LEADER) || !shieldBlocks(mob, level, source);
    }

    /** Quem acorda o grupo ao apanhar ou ser tocado (o xamã, o das cavernas, o andarilho e o grobô não). */
    private static boolean wakesUp(Kind.Goblin goblin) {
        return switch (goblin) {
            case HUNTER, HUNTSMAN, GOBS, KNIGHT, CHAMPION, LEADER, BLACKSMITH, ENGINEER, ENGINEERESS -> true;
            default -> false;
        };
    }

    /** Tocar num goblin acorda o grupo, menos no ferreiro. */
    static void playerTouch(Creature mob, Player player) {
        Kind.Goblin goblin = mob.kind().goblin;
        if (mob.level() instanceof ServerLevel level && goblin != Kind.Goblin.BLACKSMITH && wakesUp(goblin)) wakeUp(mob, level, player);
    }

    /**
     * O jogador em sobrevivência (fora do pacífico) acorda e atrai os goblins a até 5 blocos que dormem ou estão sem
     * alvo; qualquer outro bicho, todos os goblins a até 15 blocos.
     */
    private static void wakeUp(Creature mob, ServerLevel level, @Nullable Entity source) {
        if (!(source instanceof LivingEntity attacker) || !GoblinFaction.validTarget(attacker)) return;
        if (attacker instanceof Player player) {
            if (player.gameMode() != GameType.SURVIVAL || level.getDifficulty() == Difficulty.PEACEFUL) return;
            for (Mob goblin : level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(5.0), entity -> entity.is(GoblinFaction.GOBLINS))) {
                if (goblin.getTarget() == null || goblin.isShiftKeyDown()) {
                    goblin.setTarget(player);
                    goblin.setShiftKeyDown(false);
                }
            }
        } else {
            for (Mob goblin : level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(15.0), entity -> entity.is(GoblinFaction.GOBLINS))) {
                goblin.setTarget(attacker);
                goblin.setShiftKeyDown(false);
            }
        }
    }

    /**
     * O escudo dos guerreiros: segura o golpe de frente entre o 3º e o 40º tick do bloqueio, menos o que fura escudo e a
     * flecha perfurante. O machado na mão de quem bate quebra o escudo por 5 segundos e interrompe o bloqueio.
     */
    private static boolean shieldBlocks(Creature mob, ServerLevel level, DamageSource source) {
        State state = mob.goblinState();
        long now = level.getGameTime();
        if (mob.action() != Creature.Action.BLOCK || state.elapsed < 3 || state.elapsed >= 40 || state.interrupt || state.shieldDisabledUntil > now) return false;
        if (source.is(DamageTypeTags.BYPASSES_SHIELD) || source.getDirectEntity() instanceof AbstractArrow arrow && arrow.getPierceLevel() > 0) return false;
        Vec3 from = source.getSourcePosition();
        if (from == null) return false;
        Vec3 look = mob.getLookAngle().multiply(1.0, 0.0, 1.0).normalize();
        Vec3 toAttacker = from.subtract(mob.position()).multiply(1.0, 0.0, 1.0).normalize();
        if (look.dot(toAttacker) < 0.2) return false;
        boolean axe = source.getDirectEntity() instanceof LivingEntity attacker && attacker.getMainHandItem().is(ItemTags.AXES);
        if (axe) {
            state.shieldDisabledUntil = now + 100L;
            state.interrupt = true;
        }
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), axe ? SoundEvents.SHIELD_BREAK.value() : SoundEvents.SHIELD_BLOCK.value(), SoundSource.HOSTILE, 0.9F, 1.0F);
        return true;
    }

    /**
     * A explosão do grobô no fim do fusível: 6 de dano (3 sem dono) em quem está a até 2 blocos e à vista, sem
     * quebrar nada; depois some. O domado não fere jogador, bicho domado nem aliado do dono, e só vai em monstro,
     * goblin ou no próprio alvo.
     */
    static void grobotBoom(Creature robot) {
        if (!(robot.level() instanceof ServerLevel level) || !robot.isAlive()) return;
        level.sendParticles(ParticleTypes.EXPLOSION, robot.getX(), robot.getY(), robot.getZ(), 2, 0.5, 0.5, 0.5, 0.0);
        level.playSound(null, robot.getX(), robot.getY(), robot.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.8F, 1.5F);
        LivingEntity owner = robot.getOwner();
        DamageSource source = level.damageSources().explosion(robot, owner != null ? owner : robot);
        float damage = robot.isTame() ? 6.0F : 3.0F;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, robot.getBoundingBox().inflate(2.0), entity -> entity != robot && entity.isAlive())) {
            if (robot.distanceToSqr(victim) > 4.0 || !robot.hasLineOfSight(victim)) continue;
            boolean enemy;
            if (robot.isTame()) {
                enemy = !(victim instanceof Player) && !(victim instanceof TamableAnimal pet && pet.isTame()) && !(victim instanceof Creature creature && creature.isTame())
                        && (owner == null || !owner.isAlliedTo(victim))
                        && (victim instanceof Enemy || GoblinFaction.isGoblin(victim) || victim == robot.getTarget());
            } else {
                enemy = GoblinFaction.isEnemy(robot, victim);
            }
            if (enemy) victim.hurtServer(level, source, damage);
        }
        robot.discard();
    }

    // ---------------------------------------------------------------- interação

    static @Nullable InteractionResult interact(Creature mob, Player player, InteractionHand hand) {
        return switch (mob.kind().goblin) {
            case WANDERER -> trade(mob, player, hand);
            case BLACKSMITH -> refuse(mob, player);
            case GLITTERON -> glitteron(mob, player, hand);
            case CHUBBY -> chubby(mob, player);
            default -> null;
        };
    }

    /**
     * A moeda na mão (fora da recarga de 85 ticks) é gasta, até no criativo; o andarilho para (Lentidão XI por 85
     * ticks), conta o ouro por 4 segundos e, 75 ticks depois, cai um item da etiqueta de prêmios onde ele estava.
     */
    private static @Nullable InteractionResult trade(Creature mob, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(COIN) || player.getCooldowns().isOnCooldown(stack)) return null;
        if (mob.level() instanceof ServerLevel level) {
            player.getCooldowns().addCooldown(stack, 85);
            stack.shrink(1);
            mob.setAction(Creature.Action.GOLD);
            mob.goblinState().goldTicks = 80;
            mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 85, 10, true, false));
            PENDING.add(new Prize(level.dimension(), new Vec3(mob.getX(), mob.getY() + 1.6, mob.getZ()), level.getGameTime() + 75L));
        }
        return InteractionResult.SUCCESS;
    }

    private static void dropPrizes(ServerLevel level) {
        if (PENDING.isEmpty()) return;
        for (Iterator<Prize> it = PENDING.iterator(); it.hasNext(); ) {
            Prize prize = it.next();
            if (!prize.level().equals(level.dimension()) || prize.due() > level.getGameTime()) continue;
            it.remove();
            BuiltInRegistries.ITEM.getRandomElementOf(PRIZES, level.getRandom()).ifPresent(item -> {
                ItemEntity drop = new ItemEntity(level, prize.pos().x, prize.pos().y, prize.pos().z, new ItemStack(item));
                drop.setPickUpDelay(10);
                level.addFreshEntity(drop);
            });
        }
    }

    /**
     * O ferreiro só trata com goblins: sem disfarce, recusa com a mensagem e o resmungo, que todos por perto ouvem. Com
     * disfarce, forja um lingote goblin com 1 barra de ouro, 1 sucata de netherita e 1 sucata de engenheiro do inventário
     * (o original abria uma tela com um botão; aqui o clique é o botão).
     */
    private static InteractionResult refuse(Creature mob, Player player) {
        if (mob.level() instanceof ServerLevel level && GoblinFaction.isDisguised(player)) {
            forge(mob, level, player);
            return InteractionResult.SUCCESS;
        }
        if (mob.level() instanceof ServerLevel level) {
            player.sendOverlayMessage(Component.translatable("entity.mysticalcreatures.goblin_blacksmith.refuse"));
            SoundEvent no = MysticalCreatures.sound("goblins.blacksmith_no");
            if (no != null) level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), no, SoundSource.HOSTILE, 1.0F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }

    private static void forge(Creature mob, ServerLevel level, Player player) {
        net.minecraft.world.entity.player.Inventory inventory = player.getInventory();
        net.minecraft.world.item.Item[] cost = {net.minecraft.world.item.Items.GOLD_INGOT, net.minecraft.world.item.Items.NETHERITE_SCRAP,
                net.mysticalcreatures.item.GoblinItems.ENGINEER_SCRAP};
        if (!player.hasInfiniteMaterials()) {
            for (net.minecraft.world.item.Item item : cost) {
                if (inventory.countItem(item) < 1) {
                    player.sendOverlayMessage(Component.translatable("entity.mysticalcreatures.goblin_blacksmith.not_enough"));
                    return;
                }
            }
            for (net.minecraft.world.item.Item item : cost) inventory.clearOrCountMatchingItems(stack -> stack.is(item), false, 1, player.inventoryMenu.getCraftSlots());
        }
        inventory.placeItemBackInInventory(new net.minecraft.world.item.ItemStack(net.mysticalcreatures.item.GoblinItems.GOBLIN_INGOT),
                net.minecraft.util.Prediction.SERVER_ONLY);
        SoundEvent sound = MysticalCreatures.sound("goblins.crafting");
        if (sound != null) level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), sound, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }

    /**
     * O glitteron, na ordem do original: o dono de pé abre o bolso; a carne cura o domado (6) ou doma o selvagem com 1
     * chance em 3 (corações ou fumaça); o dono agachado faz sentar ou levantar.
     */
    private static @Nullable InteractionResult glitteron(Creature mob, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean food = stack.is(GLITTERON_FOOD);
        boolean owner = mob.isOwnedBy(player);
        if (player instanceof ServerPlayer serverPlayer && mob.isTame() && owner && !player.isShiftKeyDown()) openPack(mob, serverPlayer);
        InteractionResult result;
        if (stack.getItem() instanceof SpawnEggItem) {
            result = null;
        } else if (!(mob.level() instanceof ServerLevel level)) {
            result = (!mob.isTame() || !owner) && !food ? InteractionResult.PASS : InteractionResult.SUCCESS;
        } else if (mob.isTame() && owner) {
            if (food && mob.getHealth() < mob.getMaxHealth()) {
                stack.consume(1, player);
                mob.heal(6.0F);
                result = InteractionResult.SUCCESS;
            } else {
                result = null;
            }
        } else if (mob.isTame()) {
            result = InteractionResult.CONSUME;
        } else if (food) {
            stack.consume(1, player);
            if (mob.getRandom().nextInt(3) == 0) {
                mob.tame(player);
                level.broadcastEntityEvent(mob, (byte) 7);
            } else {
                level.broadcastEntityEvent(mob, (byte) 6);
            }
            mob.setPersistenceRequired();
            result = InteractionResult.SUCCESS;
        } else {
            result = null;
        }
        if (owner && player.isShiftKeyDown() && mob.level() instanceof ServerLevel) {
            State state = mob.goblinState();
            state.sitting = !mob.isShiftKeyDown();
            mob.setShiftKeyDown(state.sitting);
            if (state.sitting) mob.getNavigation().stop();
            player.sendOverlayMessage(Component.translatable(state.sitting ? "entity.mysticalcreatures.glitteron.sitting" : "entity.mysticalcreatures.glitteron.following",
                    mob.getDisplayName()));
        }
        return result;
    }

    /** O glitteron gordo: agachado, qualquer um abre os 54 espaços; de pé, qualquer um monta, sem sela. */
    private static InteractionResult chubby(Creature mob, Player player) {
        if (player.isSecondaryUseActive()) {
            if (player instanceof ServerPlayer serverPlayer) openPack(mob, serverPlayer);
            return InteractionResult.SUCCESS;
        }
        if (!mob.level().isClientSide()) player.startRiding(mob);
        return InteractionResult.SUCCESS;
    }

    private static void openPack(Creature mob, ServerPlayer player) {
        SimpleContainer pack = inventory(mob);
        boolean glitteron = mob.kind().goblin == Kind.Goblin.GLITTERON;
        player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new PackMenu(glitteron ? PackMenu.GLITTERON : PackMenu.CHUBBY, id, inventory, pack, mob),
                mob.getDisplayName()));
    }

    /** O bolso do glitteron (armadura e o que ele juntou) ou os 54 espaços do gordo. */
    public static SimpleContainer inventory(Creature mob) {
        State state = mob.goblinState();
        if (state.inventory == null) state.inventory = new SimpleContainer(mob.kind().goblin == Kind.Goblin.CHUBBY ? 54 : 2);
        return state.inventory;
    }

    private static boolean hasInventory(Creature mob) {
        return mob.kind().goblin == Kind.Goblin.GLITTERON || mob.kind().goblin == Kind.Goblin.CHUBBY;
    }

    /** Na morte cai tudo o que levava, menos o que tem Maldição do Desaparecimento. */
    static void dropInventory(Creature mob, ServerLevel level) {
        if (!hasInventory(mob)) return;
        SimpleContainer pack = inventory(mob);
        for (int slot = 0; slot < pack.getContainerSize(); slot++) {
            ItemStack stack = pack.removeItemNoUpdate(slot);
            if (!stack.isEmpty() && !EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) mob.spawnAtLocation(level, stack);
        }
    }

    // ---------------------------------------------------------------- sons, nascimento, morte e gravação

    /**
     * O som de ambiente: a maioria resmunga 1 vez em 3 e ronca quando dorme; a engenheira dormindo fica quieta; o
     * glitteron fala 1 vez em 5; o xamã e o gordo sempre.
     */
    static @Nullable SoundEvent ambient(Creature mob) {
        Kind kind = mob.kind();
        if (Tavern.handles(kind.goblin)) return Tavern.ambient(mob);
        return switch (kind.goblin) {
            case HUNTER, HUNTSMAN, GOBS, KNIGHT, CHAMPION, LEADER, ENGINEER -> mob.getRandom().nextInt(3) != 0 ? null
                    : MysticalCreatures.sound(kind, mob.isShiftKeyDown() ? "sleep" : "ambient");
            case ENGINEERESS -> mob.getRandom().nextInt(3) != 0 || mob.isShiftKeyDown() ? null : MysticalCreatures.sound(kind, "ambient");
            case GLITTERON -> mob.getRandom().nextInt(5) != 0 ? null : MysticalCreatures.sound(kind, "ambient");
            default -> MysticalCreatures.sound(kind, "ambient");
        };
    }

    /** Nasce sabendo onde é a casa; o grobô sai de uma nuvem de fumaça. */
    static void finalizeSpawn(Creature mob, net.minecraft.world.level.ServerLevelAccessor level) {
        Kind.Goblin goblin = mob.kind().goblin;
        if (goblin != Kind.Goblin.CAVE && goblin != Kind.Goblin.WANDERER) mob.goblinState().setHome(mob);
        Tavern.finalizeSpawn(mob);
        if (goblin == Kind.Goblin.GROBOT) {
            level.getLevel().sendParticles(ParticleTypes.LARGE_SMOKE, mob.getX(), mob.getY() + 0.2, mob.getZ(), 5, 0.3, 0.3, 0.3, 0.01);
        }
    }

    /**
     * O fim da morte segurada, sem o "puf" do jogo: fumaça nos pés na maioria; nada no das cavernas, no andarilho e no
     * gordo; o xamã some numa coluna de fumaça com o som próprio e deixa o crânio.
     */
    static void vanish(Creature mob, ServerLevel level) {
        if (Tavern.handles(mob.kind().goblin)) {
            Tavern.vanish(mob, level);
            return;
        }
        switch (mob.kind().goblin) {
            case CAVE, WANDERER, CHUBBY -> { }
            case SHAMAN -> {
                SoundEvent sound = MysticalCreatures.sound(mob.kind(), "death");
                if (sound != null) level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), sound, SoundSource.HOSTILE, 1.0F, 1.0F);
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, mob.getX(), mob.getY() + 1.5, mob.getZ(), 15, 0.1, 0.3, 0.1, 0.02);
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, mob.getX(), mob.getY() + 0.5, mob.getZ(), 15, 0.1, 0.3, 0.1, 0.02);
                net.mysticalcreatures.item.GoblinItems.dropShamanSkull(level, mob);
            }
            default -> level.sendParticles(ParticleTypes.SMOKE, mob.getX(), mob.getY(), mob.getZ(), 10, 0.5, 0.5, 0.5, 0.01);
        }
    }

    /** Os corações (ou a fumaça) de domar, no cliente. */
    static void tameParticles(Creature mob, boolean tamed) {
        for (int i = 0; i < 7; i++) {
            mob.level().addParticle(tamed ? ParticleTypes.HEART : ParticleTypes.SMOKE, mob.getRandomX(1.0), mob.getRandomY() + 0.5, mob.getRandomZ(1.0),
                    mob.getRandom().nextGaussian() * 0.02, mob.getRandom().nextGaussian() * 0.02, mob.getRandom().nextGaussian() * 0.02);
        }
    }

    static void save(Creature mob, ValueOutput output) {
        State state = mob.goblinState();
        if (state.hasHome) {
            output.putDouble("GoblinHomeX", state.homeX);
            output.putDouble("GoblinHomeY", state.homeY);
            output.putDouble("GoblinHomeZ", state.homeZ);
        }
        if (state.engineer != null) output.store("GoblinEngineer", UUIDUtil.CODEC, state.engineer);
        if (state.sitting) output.putBoolean("GoblinSitting", true);
        if (hasInventory(mob)) ContainerHelper.saveAllItems(output, inventory(mob).getItems());
    }

    static void load(Creature mob, ValueInput input) {
        State state = mob.goblinState();
        double homeY = input.getDoubleOr("GoblinHomeY", Double.NaN);
        if (!Double.isNaN(homeY)) {
            state.hasHome = true;
            state.homeX = input.getDoubleOr("GoblinHomeX", 0.0);
            state.homeY = homeY;
            state.homeZ = input.getDoubleOr("GoblinHomeZ", 0.0);
        }
        state.engineer = input.read("GoblinEngineer", UUIDUtil.CODEC).orElse(null);
        state.sitting = input.getBooleanOr("GoblinSitting", false);
        if (state.sitting) mob.setShiftKeyDown(true);
        if (hasInventory(mob)) ContainerHelper.loadAllItems(input, inventory(mob).getItems());
    }
}
