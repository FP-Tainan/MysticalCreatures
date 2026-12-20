package net.mysticalcreatures.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.mysticalcreatures.Kind;
import org.jspecify.annotations.Nullable;

/**
 * Os bichos de estimação: o creepling, os fantasmas, o kodama e os gnomos. Cada um tem as metas do original, que mudam
 * quando ele é domado, e a sua interação com a mão.
 */
public final class Pets {
    private Pets() {}

    /** O totem na mão de um fantasma do jogador o salva; verdadeiro quando salvou. */
    public static boolean saveWithGhostTotem(Player player) {
        return Ghosts.saveWithTotem(player);
    }

    /** O que cada bicho guarda entre um tick e outro; cada um usa só a sua parte. */
    static final class State {
        // fantasma: centro do vagar (modo 2), desencantar, última tocha, chunk que ele mantém carregado
        @Nullable BlockPos anchor;
        int unenchant;
        boolean shouldUnenchant;
        @Nullable BlockPos lastTorch;
        int nextTorch;
        long forcedChunk = Long.MIN_VALUE;
        // fantasminha: enterrado e a contagem de se enterrar
        boolean sleeping;
        int fullHide;
        // kodama: troca de ametista por muda e chocalho
        int barter, rattle;
        // fim da ação curta em curso (tocha, enterrar, chocalho), em tickCount
        int actionUntil = -1;
    }

    static void init(Creature mob) {
        switch (mob.kind().pet) {
            case GHOST, SMALL_GHOST -> Ghosts.init(mob);
            case KODAMA -> mob.setCanPickUpLoot(true);
            default -> { }
        }
    }

    /** O que os bichos de estimação registram na inicialização: o ticket de chunk dos fantasmas. */
    public static void register() {
        Ghosts.register();
    }

    /** O chunk tem o ticket que o fantasma domado põe para ficar carregado? */
    public static boolean holdsChunk(net.minecraft.server.level.ServerLevel level, long chunk) {
        return Ghosts.holdsChunk(level, chunk);
    }

    static void registerGoals(Creature mob, GoalSelector goals, GoalSelector targets) {
        switch (mob.kind().pet) {
            case CREEPLING -> creeplingGoals(mob, goals, targets);
            case GHOST -> Ghosts.ghostGoals(mob, goals);
            case SMALL_GHOST -> Ghosts.smallGoals(mob, goals);
            case KODAMA -> Kodamas.goals(mob, goals);
            case WARRIOR_GNOME, ARCHER_GNOME, HEALING_GNOME -> Gnomes.goals(mob, goals, targets);
            default -> { }
        }
    }

    /** O que a mão faz; null deixa para o jogo (etiqueta de nome, guia). */
    static @Nullable InteractionResult interact(Creature mob, Player player, InteractionHand hand) {
        return switch (mob.kind().pet) {
            case CREEPLING -> creeplingInteract(mob, player, hand);
            case GHOST -> Ghosts.ghostInteract(mob, player, hand);
            case SMALL_GHOST -> Ghosts.smallInteract(mob, player, hand);
            case KODAMA -> Kodamas.interact(mob, player, hand);
            case WARRIOR_GNOME, ARCHER_GNOME, HEALING_GNOME -> gnomeInteract(mob, player);
            default -> null;
        };
    }

    /**
     * Gnomo agachado e clicado (sem dono ou pelo dono) vira estátua, guardando tudo dele; acordá-lo de novo devolve o
     * mesmo gnomo, como no Gnyfty Gnomes.
     */
    private static @Nullable InteractionResult gnomeInteract(Creature mob, Player player) {
        if (!player.isShiftKeyDown() || mob.isTame() && !mob.isOwnedBy(player)) return null;
        if (mob.level().isClientSide()) return InteractionResult.SUCCESS;
        return net.mysticalcreatures.block.GnomeStatueBlock.sleep(mob) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    static void tick(Creature mob, ServerLevel level) {
        State state = mob.petState();
        if (state.actionUntil >= 0 && mob.tickCount >= state.actionUntil) {
            state.actionUntil = -1;
            mob.setAction(Creature.Action.NONE);
        }
        switch (mob.kind().pet) {
            case GHOST -> Ghosts.ghostTick(mob, level);
            case SMALL_GHOST -> Ghosts.smallTick(mob, level);
            case KODAMA -> Kodamas.tick(mob, level);
            case WARRIOR_GNOME, ARCHER_GNOME, HEALING_GNOME -> Gnomes.tick(mob, level);
            default -> { }
        }
    }

    static void clientTick(Creature mob) {
        switch (mob.kind().pet) {
            case WARRIOR_GNOME, ARCHER_GNOME, HEALING_GNOME -> Gnomes.clientTick(mob);
            default -> { }
        }
    }

    /** Toca uma ação curta, que acaba sozinha depois de tantos ticks. */
    static void play(Creature mob, Creature.Action action, int ticks) {
        mob.setAction(action);
        mob.petState().actionUntil = mob.tickCount + ticks;
    }

    static void beforeHurt(Creature mob, ServerLevel level, DamageSource source) {
        if (mob.kind().pet == Kind.Pet.SMALL_GHOST) Ghosts.flee(mob, source);
    }

    static boolean followsOwner(Creature mob) {
        // o fantasma só segue no modo 1
        return mob.kind().pet != Kind.Pet.GHOST || mob.petMode() == 1;
    }

    static double teleportDistance(Creature mob) {
        return switch (mob.kind().pet) {
            case GHOST -> 10.0;
            case WARRIOR_GNOME, ARCHER_GNOME, HEALING_GNOME -> 15.0;
            default -> 12.0;
        };
    }

    static void finalizeSpawn(Creature mob, ServerLevelAccessor level) {
        if (mob.kind().pet == Kind.Pet.KODAMA) Kodamas.pickVariant(mob, level);
    }

    static boolean wantsToPickUp(Creature mob, ItemStack stack) {
        return Kodamas.wantsToPickUp(mob, stack);
    }

    static void pickUp(Creature mob, ServerLevel level, ItemEntity entity) {
        Kodamas.pickUp(mob, level, entity);
    }

    static void onRemove(Creature mob, ServerLevel level, Entity.RemovalReason reason) {
        if (mob.kind().pet == Kind.Pet.GHOST) Ghosts.release(mob, level, reason);
    }

    static void save(Creature mob, ValueOutput output) {
        State state = mob.petState();
        switch (mob.kind().pet) {
            case GHOST -> {
                if (state.anchor != null) output.putLong("WanderAnchor", state.anchor.asLong());
                if (state.unenchant != 0) output.putInt("CdUnenchant", state.unenchant);
                if (state.forcedChunk != Long.MIN_VALUE) output.putLong("ForcedChunk", state.forcedChunk);
            }
            case SMALL_GHOST -> {
                if (state.fullHide != 0) output.putInt("CdFullHide", state.fullHide);
                if (state.sleeping) output.putBoolean("IsSleeping", true);
            }
            case KODAMA -> {
                if (state.barter != 0) output.putInt("BarterTicks", state.barter);
            }
            default -> { }
        }
    }

    static void load(Creature mob, ValueInput input) {
        State state = mob.petState();
        switch (mob.kind().pet) {
            case GHOST -> {
                state.anchor = input.getLong("WanderAnchor").map(BlockPos::of).orElse(null);
                // vagando sem centro gravado: o centro é onde está
                if (state.anchor == null && mob.isTame() && mob.petMode() == 2) state.anchor = mob.blockPosition();
                state.unenchant = input.getIntOr("CdUnenchant", 0);
                state.forcedChunk = input.getLongOr("ForcedChunk", Long.MIN_VALUE);
            }
            case SMALL_GHOST -> {
                state.fullHide = input.getIntOr("CdFullHide", 0);
                state.sleeping = input.getBooleanOr("IsSleeping", false);
                mob.setInSittingPose(state.sleeping);
            }
            case KODAMA -> state.barter = input.getIntOr("BarterTicks", 0);
            default -> { }
        }
    }

    // ---------------------------------------------------------------- creepling

    /**
     * Selvagem, é o molde do MCreator sem boiar (afunda na água) e com golpe a 2 blocos. Domado, não passeia nem revida:
     * ataca só quem fere o dono ou é ferido por ele, segue o dono de 10 até 2 blocos e boia.
     */
    private static void creeplingGoals(Creature mob, GoalSelector goals, GoalSelector targets) {
        if (!mob.isTame()) {
            goals.addGoal(1, new MeleeAttackGoal(mob, 1.2, false));
            targets.addGoal(2, new HurtByTargetGoal(mob));
            goals.addGoal(3, new RandomStrollGoal(mob, 0.8));
            goals.addGoal(4, new RandomLookAroundGoal(mob));
            targets.addGoal(5, new NearestAttackableTargetGoal<>(mob, Player.class, false, false));
            return;
        }
        goals.addGoal(0, new PetGoals.Sit(mob));
        targets.addGoal(1, new PetGoals.OwnerHurtBy(mob));
        targets.addGoal(2, new PetGoals.OwnerHurt(mob));
        goals.addGoal(3, new MeleeAttackGoal(mob, 1.2, false));
        goals.addGoal(4, new PetGoals.Follow(mob, 1.0, 10.0F, 2.0F));
        goals.addGoal(5, new RandomLookAroundGoal(mob));
        goals.addGoal(6, new FloatGoal(mob));
    }

    /**
     * Vela doma na hora (o som de zumbi infectando, lava e chamas, e a vida cheia, como o creepling domado novo do
     * original). Domado, farinha de osso cura 3, e o clique do dono manda sentar (agachado) ou seguir (de pé).
     */
    private static @Nullable InteractionResult creeplingInteract(Creature mob, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean server = mob.level() instanceof ServerLevel;
        if (!mob.isTame()) {
            if (!stack.is(ItemTags.CANDLES)) return null;
            if (mob.level() instanceof ServerLevel level) {
                level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.ZOMBIE_INFECT, SoundSource.NEUTRAL, 1.0F, 1.0F);
                level.sendParticles(ParticleTypes.LAVA, mob.getX(), mob.getY(), mob.getZ(), 5, 0.3, 0.3, 0.3, 0.0);
                level.sendParticles(ParticleTypes.FLAME, mob.getX(), mob.getY(), mob.getZ(), 5, 0.3, 0.3, 0.3, 0.0);
                stack.consume(1, player);
                mob.setHealth(mob.getMaxHealth());
                mob.tame(player);
            }
            return InteractionResult.SUCCESS;
        }
        boolean used = false;
        if (stack.is(Items.BONE_MEAL) && mob.getHealth() < mob.getMaxHealth()) {
            if (mob.level() instanceof ServerLevel level) {
                stack.consume(1, player);
                level.sendParticles(ParticleTypes.COMPOSTER, mob.getX(), mob.getY(), mob.getZ(), 5, 0.3, 0.3, 0.3, 0.0);
                level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.BONE_MEAL_USE, SoundSource.NEUTRAL, 1.0F, 1.0F);
                mob.heal(3.0F);
            }
            used = true;
        }
        if (mob.isOwnedBy(player)) {
            if (server) {
                boolean sit = player.isShiftKeyDown();
                mob.setOrderedToSit(sit);
                mob.getNavigation().stop();
                if (sit) mob.setTarget(null);
                player.sendOverlayMessage(Component.translatable(sit ? "info.mysticalcreatures.pet_stay" : "info.mysticalcreatures.pet_follow", mob.getDisplayName()));
            }
            used = true;
        }
        return used ? InteractionResult.SUCCESS : null;
    }
}
