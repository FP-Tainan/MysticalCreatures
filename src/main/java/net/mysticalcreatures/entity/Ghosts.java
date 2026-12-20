package net.mysticalcreatures.entity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.util.AirRandomPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.TicketStorage;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/**
 * O fantasma e o fantasminha do Ghosts. Os dois flutuam sempre, atravessam blocos quando vagam ou buscam algo do outro
 * lado de uma parede, se curam com baga brilhante e viram o corpo para onde andam.
 */
final class Ghosts {
    private Ghosts() {}

    /** Itens que o fantasma põe no escuro (no original, a tag {@code ghosts:placeable}). */
    static final TagKey<Item> PLACEABLE = TagKey.create(net.minecraft.core.registries.Registries.ITEM, MysticalCreatures.id("ghost_placeable"));
    /** Raio do vagar em volta do centro, ao quadrado (30 blocos). */
    private static final double WANDER_RADIUS_SQR = 900.0;

    static void init(Creature mob) {
        mob.setNoGravity(true);
        for (PathType type : List.of(PathType.POWDER_SNOW, PathType.ON_TOP_OF_POWDER_SNOW, PathType.LAVA, PathType.WATER, PathType.BLOCKED, PathType.LEAVES)) {
            mob.setPathfindingMalus(type, -1.0F);
        }
        if (mob.getNavigation() instanceof FlyingPathNavigation navigation) {
            navigation.setCanOpenDoors(false);
            navigation.setCanFloat(true);
        }
    }

    // ---------------------------------------------------------------- comum

    /** O corpo e a cabeça viram para onde ele anda, e inclinam com a subida e a descida. */
    private static void rotateBody(Creature mob) {
        Vec3 v = mob.getDeltaMovement();
        if (v.lengthSqr() < 1.0E-4) return;
        float yaw = (float) (Mth.atan2(v.z, v.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(v.y, Math.sqrt(v.x * v.x + v.z * v.z)) * Mth.RAD_TO_DEG);
        mob.setYRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.yRotO = yaw;
        mob.yBodyRotO = yaw;
        mob.setXRot(pitch);
        mob.xRotO = pitch;
    }

    /** Baga brilhante cura 2 corações de quem está ferido. */
    private static boolean healWithBerries(Creature mob, Player player, ItemStack stack) {
        if (!stack.is(Items.GLOW_BERRIES) || mob.getHealth() >= mob.getMaxHealth()) return false;
        if (mob.level() instanceof ServerLevel level) {
            mob.heal(4.0F);
            stack.consume(1, player);
            mob.gameEvent(net.minecraft.world.level.gameevent.GameEvent.EAT);
        }
        return true;
    }

    /** Põe o item na mão; o encantado começa a ser desencantado. */
    private static void holdItem(Creature mob, ItemStack stack) {
        Pets.State state = mob.petState();
        if (state.shouldUnenchant) {
            state.shouldUnenchant = false;
            state.unenchant = 0;
            mob.setAction(Creature.Action.NONE);
        }
        mob.holdItem(EquipmentSlot.MAINHAND, stack);
        if (mob.kind().pet == Kind.Pet.GHOST && stack.isEnchanted()) startUnenchant(mob);
    }

    private static void startUnenchant(Creature mob) {
        Pets.State state = mob.petState();
        state.shouldUnenchant = true;
        state.unenchant = 82;
        mob.setAction(Creature.Action.UNENCHANT);
    }

    /** Guia suave até o ponto (o fantasminha atrás das mudas): mais devagar perto, sem navegação. */
    private static void steer(Creature mob, Vec3 target) {
        Vec3 to = target.subtract(mob.position());
        double d = to.length();
        if (d < 1.0E-4) return;
        Vec3 desired = to.scale(0.43 * Math.clamp(d / 2.2, 0.15, 1.0) / d);
        mob.setDeltaMovement(mob.getDeltaMovement().lerp(desired, 0.1));
    }

    private static boolean blocked(Creature mob, Vec3 from, Vec3 to) {
        return mob.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getType() != HitResult.Type.MISS;
    }

    /** Centro do vagar: só vale para o fantasma domado no modo 2. */
    private static @Nullable BlockPos anchor(Creature mob) {
        return mob.isTame() && mob.petMode() == 2 ? mob.petState().anchor : null;
    }

    // ---------------------------------------------------------------- fantasma

    static void ghostGoals(Creature mob, GoalSelector goals) {
        goals.addGoal(1, new FloatGoal(mob));
        goals.addGoal(2, new PetGoals.Sit(mob));
        goals.addGoal(3, new ApproachBerries(mob));
        goals.addGoal(6, new PlaceTorch(mob));
        goals.addGoal(7, new FollowOwner(mob));
        goals.addGoal(9, new Wander(mob, true));
        goals.addGoal(10, new RandomLookAroundGoal(mob));
        goals.addGoal(10, new LookAtPlayerGoal(mob, Player.class, 6.0F));
    }

    static void ghostTick(Creature mob, ServerLevel level) {
        mob.setNoGravity(true);
        rotateBody(mob);
        if (mob.isTame()) keepChunk(mob, level);
        Pets.State state = mob.petState();
        if (state.unenchant > 0) state.unenchant--;
        if (state.shouldUnenchant && state.unenchant == 10) unenchant(mob, level);
        // carregado do disco segurando item encantado: recomeça quando a contagem acaba
        else if (!state.shouldUnenchant && state.unenchant <= 0 && mob.getMainHandItem().isEnchanted()) startUnenchant(mob);
    }

    /**
     * Desencantar: XP pelo custo mínimo de cada encantamento que não é maldição, sai um encantamento sorteado (maldição
     * também), saem os encantamentos guardados, o custo de reparo sobe como na bigorna e o item cai no chão.
     */
    private static void unenchant(Creature mob, ServerLevel level) {
        Pets.State state = mob.petState();
        ItemStack stack = mob.getMainHandItem().copy();
        int xp = 0;
        for (ItemEnchantments enchantments : List.of(stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY),
                stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY))) {
            for (var entry : enchantments.entrySet()) {
                if (!entry.getKey().is(EnchantmentTags.CURSE) && entry.getIntValue() > 0) xp += entry.getKey().value().getMinCost(entry.getIntValue());
            }
        }
        if (xp > 0) ExperienceOrb.award(level, mob.position(), xp);
        List<Holder<Enchantment>> present = new ArrayList<>(stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).keySet());
        if (!present.isEmpty()) {
            Holder<Enchantment> chosen = present.get(mob.getRandom().nextInt(present.size()));
            EnchantmentHelper.updateEnchantments(stack, mutable -> mutable.removeIf(holder -> holder.equals(chosen)));
        }
        stack.remove(DataComponents.STORED_ENCHANTMENTS);
        stack.set(DataComponents.REPAIR_COST, AnvilMenu.calculateIncreasedRepairCost(stack.getOrDefault(DataComponents.REPAIR_COST, 0)));
        mob.spawnAtLocation(level, stack, 0.5F);
        mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        state.shouldUnenchant = false;
        mob.setAction(Creature.Action.NONE);
    }

    /**
     * O ticket do fantasma domado: carrega o chunk como o forçado do jogo (e também fica gravado), mas é só dos fantasmas.
     * Soltá-lo não desfaz o chunk forçado por mais ninguém, como o {@code /forceload} ou o das provas, o que o
     * {@code setChunkForced} fazia: o chunk forçado é um só por chunk, sem dono.
     */
    public static final TicketType CHUNK_TICKET = Registry.register(BuiltInRegistries.TICKET_TYPE, MysticalCreatures.id("tamed_ghost"),
            new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_PERSIST | TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION | TicketType.FLAG_KEEP_DIMENSION_ACTIVE));

    /** Registra o ticket na inicialização, antes de os registros fecharem. */
    static void register() {
    }

    /** O chunk tem o ticket dos fantasmas? */
    public static boolean holdsChunk(ServerLevel level, long chunk) {
        TicketStorage tickets = level.getDataStorage().get(TicketStorage.TYPE);
        return tickets != null && tickets.getTickets(chunk).stream().anyMatch(ticket -> ticket.getType() == CHUNK_TICKET);
    }

    /**
     * O domado mantém o chunk onde está carregado, para o totem dele salvar o dono de longe. Ao contrário do original, o
     * chunk é solto quando ele muda de chunk, morre ou some (o original o deixava carregado para sempre).
     */
    private static void keepChunk(Creature mob, ServerLevel level) {
        Pets.State state = mob.petState();
        ChunkPos chunk = mob.chunkPosition();
        long key = chunk.pack();
        if (state.forcedChunk == key && holdsChunk(level, key)) return;
        if (state.forcedChunk != Long.MIN_VALUE && state.forcedChunk != key) letGo(mob, level, state.forcedChunk);
        level.getChunkSource().addTicketWithRadius(CHUNK_TICKET, chunk, 2);
        state.forcedChunk = key;
    }

    static void release(Creature mob, ServerLevel level, Entity.RemovalReason reason) {
        Pets.State state = mob.petState();
        if (state.forcedChunk == Long.MIN_VALUE || !(reason.shouldDestroy() || reason == Entity.RemovalReason.CHANGED_DIMENSION)) return;
        letGo(mob, level, state.forcedChunk);
        state.forcedChunk = Long.MIN_VALUE;
    }

    /** Solta o ticket do chunk, a não ser que outro fantasma domado ainda dependa dele (o ticket é um só por chunk). */
    private static void letGo(Creature mob, ServerLevel level, long key) {
        ChunkPos chunk = ChunkPos.unpack(key);
        AABB area = new AABB(chunk.getMinBlockX(), level.getMinY(), chunk.getMinBlockZ(), chunk.getMaxBlockX() + 1, level.getMaxY() + 1, chunk.getMaxBlockZ() + 1);
        boolean shared = !level.getEntitiesOfClass(Creature.class, area,
                other -> other != mob && other.isAlive() && other.kind().pet == Kind.Pet.GHOST && other.petState().forcedChunk == key).isEmpty();
        if (!shared) level.getChunkSource().removeTicketWithRadius(CHUNK_TICKET, chunk, 2);
    }

    /**
     * O totem na mão de um fantasma do jogador salva ele da morte, em qualquer mundo e distância. Volta verdadeiro quando
     * salvou.
     */
    static boolean saveWithTotem(Player player) {
        var server = player.level().getServer();
        if (server == null) return false;
        for (ServerLevel level : server.getAllLevels()) {
            for (Creature ghost : level.getEntities(Kind.byId("ghost").type(), ghost -> ghost.isAlive() && ghost.getOwnerReference() != null
                    && ghost.getOwnerReference().matches(player) && ghost.getMainHandItem().is(Items.TOTEM_OF_UNDYING))) {
                player.setHealth(1.0F);
                player.removeAllEffects();
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
                player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
                player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 800, 0));
                player.level().broadcastEntityEvent(player, (byte) 35);
                ghost.getMainHandItem().shrink(1);
                return true;
            }
        }
        return false;
    }

    /**
     * Selvagem, baga brilhante doma 1 vez em 3 (corações) ou falha (fumaça). Do dono agachado: baga cura, capacete ou
     * cogumelo vai na cabeça, outro item vai inteiro na mão, e mão vazia devolve o que ele segura (ou o da cabeça). Do dono
     * de pé: troca o modo entre sentar, seguir e vagar.
     */
    static @Nullable InteractionResult ghostInteract(Creature mob, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean server = mob.level() instanceof ServerLevel;
        if (!mob.isTame() && stack.is(Items.GLOW_BERRIES)) {
            if (!(mob.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
            stack.consume(1, player);
            if (mob.getRandom().nextInt(3) == 0) {
                mob.tame(player);
                mob.getNavigation().stop();
                mob.setOrderedToSit(true);
                tamingParticles(mob, level, true);
                return InteractionResult.SUCCESS;
            }
            tamingParticles(mob, level, false);
            return InteractionResult.FAIL;
        }
        if (!mob.isTame() || !mob.isOwnedBy(player)) return null;
        if (!server) return InteractionResult.SUCCESS;
        if (player.isShiftKeyDown()) {
            if (healWithBerries(mob, player, stack)) return InteractionResult.SUCCESS;
            ItemStack head = mob.getItemBySlot(EquipmentSlot.HEAD);
            boolean wearable = player.getEquipmentSlotForItem(stack) == EquipmentSlot.HEAD || stack.is(Items.BROWN_MUSHROOM) || stack.is(Items.RED_MUSHROOM);
            ItemStack held = mob.getMainHandItem();
            if (head.isEmpty() && !stack.isEmpty() && wearable) {
                mob.holdItem(EquipmentSlot.HEAD, stack.copyWithCount(1));
                stack.consume(1, player);
            } else if (!stack.isEmpty() && held.isEmpty()) {
                holdItem(mob, stack.copy());
                stack.setCount(0);
            } else if (!held.isEmpty()) {
                mob.spawnAtLocation((ServerLevel) mob.level(), held.copy(), 0.5F);
                holdItem(mob, ItemStack.EMPTY);
            } else if (!head.isEmpty()) {
                mob.spawnAtLocation((ServerLevel) mob.level(), head.copy(), 0.5F);
                mob.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            }
            return InteractionResult.SUCCESS;
        }
        int mode = (mob.petMode() + 1) % 3;
        mob.setPetMode(mode);
        mob.setOrderedToSit(mode == 0);
        mob.petState().anchor = mode == 2 ? mob.blockPosition() : null;
        player.sendOverlayMessage(Component.translatable("info.mysticalcreatures.ghost_mode_" + mode, mob.getDisplayName()));
        return InteractionResult.SUCCESS;
    }

    /** Corações ao domar, fumaça ao falhar (os do lobo e do gato). */
    private static void tamingParticles(Creature mob, ServerLevel level, boolean tamed) {
        level.sendParticles(tamed ? ParticleTypes.HEART : ParticleTypes.SMOKE, mob.getX(), mob.getY(0.5) + 0.5, mob.getZ(), 7,
                mob.getBbWidth() / 2.0, mob.getBbHeight() / 2.0, mob.getBbWidth() / 2.0, 0.02);
    }

    /** Vaga pelo ar até um ponto livre perto (ou em volta do centro, no modo 2), atravessando blocos no caminho. */
    static final class Wander extends Goal {
        private final Creature mob;
        // o fantasma atravessa blocos enquanto vaga; o fantasminha não
        private final boolean throughWalls;
        private @Nullable Vec3 target;

        Wander(Creature mob, boolean throughWalls) {
            this.mob = mob;
            this.throughWalls = throughWalls;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        private boolean allowed() {
            if (this.mob.isVehicle() || this.mob.isInSittingPose() || this.mob.petState().sleeping) return false;
            if (!this.mob.isTame()) return true;
            int mode = this.mob.petMode();
            if (mode == 2) return true;
            if (mode != 1) return false;
            // no modo 1, vaga quando o dono para (no servidor o jogador quase sempre parece parado, como no original)
            LivingEntity owner = this.mob.getOwner();
            return owner != null && owner.getDeltaMovement().lengthSqr() < 0.01;
        }

        @Override
        public boolean canUse() {
            if (!this.allowed()) return false;
            BlockPos anchor = anchor(this.mob);
            boolean outside = anchor != null && this.mob.position().distanceToSqr(Vec3.atCenterOf(anchor)) > WANDER_RADIUS_SQR;
            if (!outside && this.mob.getRandom().nextInt(60) != 0) return false;
            this.target = this.pick(anchor, outside);
            return this.target != null;
        }

        private @Nullable Vec3 pick(@Nullable BlockPos anchor, boolean outside) {
            var random = this.mob.getRandom();
            Vec3 here = this.mob.position();
            for (int attempt = 0; attempt < 12; attempt++) {
                Vec3 point;
                if (outside) {
                    Vec3 to = Vec3.atCenterOf(anchor).subtract(here);
                    double d = to.length();
                    double step = Math.min(d, 4.0 + random.nextDouble() * 4.0);
                    point = here.add(to.scale(step / d)).add((random.nextDouble() * 2.0 - 1.0) * 1.5, random.nextDouble() * 2.0 - 1.0, (random.nextDouble() * 2.0 - 1.0) * 1.5);
                } else {
                    point = here.add((random.nextDouble() * 2.0 - 1.0) * 4.0, random.nextDouble() * 2.0 - 1.0, (random.nextDouble() * 2.0 - 1.0) * 4.0);
                    if (anchor != null && point.distanceToSqr(Vec3.atCenterOf(anchor)) > WANDER_RADIUS_SQR) continue;
                }
                point = new Vec3(point.x, Math.clamp(point.y, this.mob.level().getMinY() + 1.0, this.mob.level().getMaxY() - 1.0), point.z);
                if (this.free(point)) return point;
            }
            return null;
        }

        /** Sem colisão e sem bloco nenhum na caixa (planta, tocha...), só ar ou líquido. */
        private boolean free(Vec3 point) {
            AABB box = this.mob.getBoundingBox().move(point.subtract(this.mob.position()));
            if (!this.mob.level().noCollision(this.mob, box)) return false;
            for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
                BlockState state = this.mob.level().getBlockState(pos);
                if (!state.isAir() && state.getFluidState().isEmpty()) return false;
            }
            return true;
        }

        @Override
        public void start() {
            if (this.throughWalls) this.mob.noPhysics = true;
        }

        @Override
        public boolean canContinueToUse() {
            return this.target != null && this.allowed() && this.mob.position().distanceToSqr(this.target) > 1.0;
        }

        @Override
        public void tick() {
            if (this.target == null) return;
            this.mob.lookAt(EntityAnchorArgument.Anchor.EYES, this.target);
            Vec3 to = this.target.subtract(this.mob.position());
            if (to.lengthSqr() > 1.0E-8) this.mob.setDeltaMovement(this.mob.getDeltaMovement().lerp(to.normalize().scale(0.43), 0.1));
        }

        @Override
        public void stop() {
            this.mob.noPhysics = false;
            this.target = null;
        }
    }

    /** O selvagem vem pairar diante de quem segura baga brilhante, atravessando a parede quando ela está no caminho. */
    static final class ApproachBerries extends Goal {
        private final Creature mob;
        private @Nullable Player player;
        private boolean phasing;

        ApproachBerries(Creature mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        private static boolean holds(Player player) {
            return player.getMainHandItem().is(Items.GLOW_BERRIES) || player.getOffhandItem().is(Items.GLOW_BERRIES);
        }

        @Override
        public boolean canUse() {
            if (this.mob.isTame() || this.mob.isVehicle() || this.mob.isInSittingPose()) return false;
            Player nearest = null;
            for (Player candidate : this.mob.level().getEntitiesOfClass(Player.class, this.mob.getBoundingBox().inflate(12.0),
                    p -> p.isAlive() && !p.isSpectator() && holds(p))) {
                if (nearest == null || this.mob.distanceToSqr(candidate) < this.mob.distanceToSqr(nearest)) nearest = candidate;
            }
            this.player = nearest;
            return nearest != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.player != null && this.player.isAlive() && !this.mob.isTame() && !this.mob.isInSittingPose() && !this.mob.isVehicle()
                    && this.mob.distanceToSqr(this.player) <= 144.0 && holds(this.player);
        }

        @Override
        public void tick() {
            if (this.player == null) return;
            Vec3 hover = this.player.getEyePosition().add(0.0, 0.6, 0.0);
            Vec3 to = hover.subtract(this.mob.position());
            double d = to.length();
            this.mob.getLookControl().setLookAt(this.player, 30.0F, 30.0F);
            if (d < 1.0E-4) return;
            Vec3 point = hover.subtract(to.scale(1.6 / d));
            Vec3 toPoint = point.subtract(this.mob.position());
            double theta = d >= 6.0 ? 1.0 : Math.clamp((d - 1.6) / 4.4, 0.0, 1.0);
            Vec3 desired = toPoint.lengthSqr() < 1.0E-8 ? Vec3.ZERO : toPoint.normalize().scale(0.6 * theta);
            Vec3 velocity = this.mob.getDeltaMovement().lerp(desired, 0.1);
            if (d <= 1.85) velocity = velocity.scale(0.85);
            this.mob.setDeltaMovement(velocity);
            this.phasing = blocked(this.mob, this.mob.getEyePosition(), point);
            this.mob.noPhysics = this.phasing;
        }

        @Override
        public void stop() {
            if (this.phasing) this.mob.noPhysics = false;
            this.phasing = false;
            this.player = null;
            this.mob.getNavigation().stop();
        }
    }

    /** No modo 1, voa até 2 blocos acima do dono, para a 3 dele e se teleporta a 10. */
    static final class FollowOwner extends Goal {
        private final Creature mob;

        FollowOwner(Creature mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        private @Nullable LivingEntity owner() {
            LivingEntity owner = this.mob.getOwner();
            return this.mob.isTame() && this.mob.petMode() == 1 && owner != null && owner.isAlive() ? owner : null;
        }

        @Override
        public boolean canUse() {
            LivingEntity owner = this.owner();
            return owner != null && this.mob.distanceToSqr(owner) >= 49.0;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity owner = this.owner();
            return owner != null && this.mob.distanceToSqr(owner) > 9.0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity owner = this.owner();
            if (owner == null) return;
            if (this.mob.distanceToSqr(owner) >= 100.0) {
                this.mob.tryToTeleportToOwner();
                return;
            }
            this.mob.getLookControl().setLookAt(owner, 30.0F, 30.0F);
            Vec3 above = owner.position().add(0.0, 2.0, 0.0);
            Vec3 to = above.subtract(this.mob.position());
            double d = to.length();
            if (d <= 3.0) {
                this.mob.setDeltaMovement(this.mob.getDeltaMovement().scale(0.9));
                if (this.mob.getDeltaMovement().lengthSqr() < 0.01) {
                    this.mob.getNavigation().stop();
                    this.mob.getMoveControl().setWantedPosition(this.mob.getX(), this.mob.getY(), this.mob.getZ(), 0.0);
                }
                this.mob.noPhysics = false;
                return;
            }
            Vec3 dir = to.scale(1.0 / d);
            Vec3 point = above.subtract(dir.scale(3.0));
            double theta = d >= 7.0 ? 1.0 : Math.clamp((d - 3.0) / 4.0, 0.0, 1.0);
            this.mob.setDeltaMovement(this.mob.getDeltaMovement().lerp(dir.scale(0.6 * theta), 0.2));
            this.mob.noPhysics = blocked(this.mob, this.mob.getEyePosition(), point);
        }
    }

    /**
     * No modo 1, com tocha na mão, põe tochas no escuro em volta do dono: no lugar mais escuro, mais perto e à frente
     * dele, longe da última que pôs.
     */
    static final class PlaceTorch extends Goal {
        private final Creature mob;
        private @Nullable BlockPos spot;
        private int renavigate;

        PlaceTorch(Creature mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        private @Nullable Player owner() {
            return this.mob.getOwner() instanceof Player player && player.isAlive() && !player.isRemoved() ? player : null;
        }

        private @Nullable BlockState torch() {
            ItemStack held = this.mob.getMainHandItem();
            return held.is(PLACEABLE) && held.getItem() instanceof BlockItem block ? block.getBlock().defaultBlockState() : null;
        }

        private boolean active() {
            return this.mob.isTame() && this.mob.petMode() == 1 && !this.mob.isInSittingPose() && !this.mob.isPassenger();
        }

        @Override
        public boolean canUse() {
            if (!this.active() || this.mob.tickCount < this.mob.petState().nextTorch) return false;
            Player owner = this.owner();
            BlockState torch = this.torch();
            if (owner == null || torch == null) return false;
            BlockPos last = this.mob.petState().lastTorch;
            if (last != null && owner.blockPosition().distManhattan(last) < 4) return false;
            this.spot = this.find(owner, torch);
            return this.spot != null;
        }

        private @Nullable BlockPos find(Player owner, BlockState torch) {
            Vec3 front = new Vec3(owner.getDeltaMovement().x, 0.0, owner.getDeltaMovement().z);
            if (front.lengthSqr() < 5.0E-4) front = new Vec3(owner.getLookAngle().x, 0.0, owner.getLookAngle().z);
            front = front.lengthSqr() < 1.0E-8 ? Vec3.ZERO : front.normalize();
            BlockPos feet = owner.blockPosition();
            BlockPos best = null;
            double bestScore = Double.MAX_VALUE;
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    for (int down = 1; down <= 4; down++) {
                        BlockPos base = feet.offset(dx, -down, dz);
                        BlockPos place = base.above();
                        if (!this.valid(place, torch)) continue;
                        double horizontal = Math.sqrt(dx * dx + dz * dz);
                        Vec3 dir = horizontal < 1.0E-4 ? Vec3.ZERO : new Vec3(dx / horizontal, 0.0, dz / horizontal);
                        double behind = (1.0 - front.dot(dir)) * 2.0;
                        double score = this.mob.level().getMaxLocalRawBrightness(place) * 1000.0 + horizontal * 25.0 + behind * 200.0;
                        if (score < bestScore) {
                            bestScore = score;
                            best = place.immutable();
                        }
                    }
                }
            }
            return best;
        }

        private boolean valid(BlockPos place, BlockState torch) {
            var level = this.mob.level();
            if (!level.getBlockState(place).isAir() || level.getBlockState(place.below()).isAir()) return false;
            BlockPos last = this.mob.petState().lastTorch;
            if (last != null && Math.abs(place.getX() - last.getX()) <= 1 && Math.abs(place.getY() - last.getY()) <= 1 && Math.abs(place.getZ() - last.getZ()) <= 1) return false;
            return level.getMaxLocalRawBrightness(place) <= 6 && torch.canSurvive(level, place);
        }

        @Override
        public boolean canContinueToUse() {
            Player owner = this.owner();
            BlockState torch = this.torch();
            return this.spot != null && this.active() && owner != null && torch != null && owner.distanceToSqr(Vec3.atCenterOf(this.spot)) <= 36.0
                    && this.valid(this.spot, torch);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.renavigate = 0;
            if (this.spot != null) this.mob.getNavigation().moveTo(this.spot.getX() + 0.5, this.spot.getY() + 0.1, this.spot.getZ() + 0.5, 0.75);
        }

        @Override
        public void tick() {
            BlockPos spot = this.spot;
            BlockState torch = this.torch();
            if (spot == null || torch == null) return;
            Vec3 center = Vec3.atCenterOf(spot);
            double d = this.mob.distanceToSqr(center);
            if (d <= 9.0) this.mob.getLookControl().setLookAt(center);
            if (d <= 1.96) {
                this.mob.getNavigation().stop();
                var hit = this.mob.level().clip(new ClipContext(this.mob.getEyePosition(), center, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.mob));
                if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(spot)) this.place(spot, torch);
            } else if (++this.renavigate >= 12) {
                this.renavigate = 0;
                this.mob.getNavigation().moveTo(spot.getX() + 0.5, spot.getY() + 0.1, spot.getZ() + 0.5, 0.75);
            }
        }

        private void place(BlockPos spot, BlockState torch) {
            Pets.play(this.mob, Creature.Action.PLACE, 9);
            this.mob.level().setBlock(spot, torch, 3);
            ItemStack held = this.mob.getMainHandItem();
            held.shrink(1);
            if (held.isEmpty()) this.mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            this.mob.petState().lastTorch = spot;
            this.mob.petState().nextTorch = this.mob.tickCount + 10;
            this.spot = null;
        }

        @Override
        public void stop() {
            this.mob.getNavigation().stop();
            this.spot = null;
            this.mob.petState().nextTorch = Math.max(this.mob.petState().nextTorch, this.mob.tickCount + 10);
        }
    }

    // ---------------------------------------------------------------- fantasminha

    static void smallGoals(Creature mob, GoalSelector goals) {
        goals.addGoal(1, new FloatGoal(mob));
        goals.addGoal(2, new PlantSapling(mob));
        goals.addGoal(3, new TakeSapling(mob));
        goals.addGoal(4, new PickUpSapling(mob));
        goals.addGoal(9, new Wander(mob, false));
        goals.addGoal(10, new LookAtPlayerGoal(mob, Player.class, 6.0F));
        goals.addGoal(10, new RandomLookAroundGoal(mob));
    }

    private static boolean plantVariant(Creature mob) {
        return mob.getVariant() == 1;
    }

    private static void setSleeping(Creature mob, boolean sleeping) {
        mob.petState().sleeping = sleeping;
        if (mob.isInSittingPose() != sleeping) mob.setInSittingPose(sleeping);
    }

    private static boolean soil(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT);
    }

    /**
     * Segurando muda, acorda. A variante com planta, de mão vazia, à noite e sobre grama ou terra, se enterra: desce no
     * bloco, e dez ticks depois sai terra e o som de quebrar o bloco.
     */
    static void smallTick(Creature mob, ServerLevel level) {
        mob.setNoGravity(true);
        Pets.State state = mob.petState();
        ItemStack held = mob.getMainHandItem();
        if (held.is(ItemTags.SAPLINGS)) {
            setSleeping(mob, false);
            state.fullHide = 0;
        }
        BlockPos below = mob.blockPosition().below();
        BlockState ground = level.getBlockState(below);
        if (state.sleeping && state.fullHide == 36 && !ground.isAir()) {
            mob.noPhysics = true;
            mob.setDeltaMovement(Vec3.ZERO);
            mob.setPos(mob.getX(), below.getY() + 1 + 0.15 - mob.getBbHeight() / 2.0, mob.getZ());
        }
        rotateBody(mob);
        if (state.fullHide > 0) state.fullHide--;
        if (plantVariant(mob) && held.isEmpty() && level.isDarkOutside() && soil(ground)) {
            if (!state.sleeping) {
                state.fullHide = 36;
                Pets.play(mob, Creature.Action.BURY, 36);
            }
            setSleeping(mob, true);
        } else {
            setSleeping(mob, false);
        }
        if (mob.noPhysics && mob.getDeltaMovement().lengthSqr() < 1.0E-4) {
            mob.noPhysics = false;
            mob.setDeltaMovement(Vec3.ZERO);
        }
        if (state.sleeping && state.fullHide == 26 && !ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), mob.getX(), mob.getY() + 0.05 + 0.075, mob.getZ(), 10, 0.3, 0.075, 0.3, 0.0);
            float pitch = 0.9F + mob.getRandom().nextFloat() * 0.2F;
            ground.getSounds(level).breakSound().ifPresent(sound -> level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), sound, mob.getSoundSource(), 0.8F, pitch));
        }
    }

    /** Ferido por alguém, um impulso só para um ponto no ar, longe e para cima (não há meta de fuga). */
    static void flee(Creature mob, DamageSource source) {
        if (source.getEntity() == null) return;
        Vec3 point = AirRandomPos.getPosTowards(mob, 32, 32, 32, new Vec3(32.0, 32.0, 32.0), 32.0);
        if (point == null) return;
        Vec3 to = point.subtract(mob.position());
        if (to.lengthSqr() < 1.0E-8) return;
        mob.setDeltaMovement(mob.getDeltaMovement().lerp(to.normalize().scale(0.55), 0.6));
        mob.lookAt(EntityAnchorArgument.Anchor.EYES, point);
    }

    /** Baga brilhante cura qualquer um que dê (ele não é domável). */
    static @Nullable InteractionResult smallInteract(Creature mob, Player player, InteractionHand hand) {
        return healWithBerries(mob, player, player.getItemInHand(hand)) ? InteractionResult.SUCCESS : null;
    }

    /** As metas de muda: só acordado; ao começar, acorda de vez, e ao parar, freia. */
    abstract static class SaplingGoal extends Goal {
        final Creature mob;

        SaplingGoal(Creature mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        boolean awake() {
            return this.mob.level() instanceof ServerLevel && !this.mob.petState().sleeping;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.mob.noPhysics = false;
            setSleeping(this.mob, false);
            this.mob.petState().fullHide = 0;
        }

        @Override
        public void stop() {
            this.mob.setDeltaMovement(this.mob.getDeltaMovement().scale(0.6));
        }

        void lookAt(Vec3 point) {
            this.mob.getLookControl().setLookAt(point);
        }
    }

    /** Arranca uma muda plantada perto (qualquer uma, até a do jogador) e fica com ela na mão. */
    static final class TakeSapling extends SaplingGoal {
        private @Nullable BlockPos sapling;
        private int nextScan;

        TakeSapling(Creature mob) {
            super(mob);
        }

        @Override
        public boolean canUse() {
            if (!this.awake() || !this.mob.getMainHandItem().isEmpty() || this.mob.tickCount < this.nextScan) return false;
            this.nextScan = this.mob.tickCount + 20;
            var random = this.mob.getRandom();
            BlockPos here = this.mob.blockPosition();
            BlockPos best = null;
            for (int i = 0; i < 48; i++) {
                BlockPos pos = here.offset(random.nextIntBetweenInclusive(-10, 10), random.nextIntBetweenInclusive(-3, 3), random.nextIntBetweenInclusive(-10, 10));
                if (this.mob.level().getBlockState(pos).is(BlockTags.SAPLINGS)
                        && (best == null || this.mob.distanceToSqr(Vec3.atCenterOf(pos)) < this.mob.distanceToSqr(Vec3.atCenterOf(best)))) best = pos.immutable();
            }
            this.sapling = best;
            return best != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.sapling != null && this.mob.getMainHandItem().isEmpty() && this.mob.level().getBlockState(this.sapling).is(BlockTags.SAPLINGS)
                    && this.mob.distanceToSqr(Vec3.atCenterOf(this.sapling)) <= 144.0;
        }

        @Override
        public void tick() {
            if (this.sapling == null) return;
            Vec3 point = Vec3.atCenterOf(this.sapling).add(0.0, 0.15, 0.0);
            this.lookAt(point);
            if (this.mob.distanceToSqr(point) <= 1.8225) {
                BlockState state = this.mob.level().getBlockState(this.sapling);
                holdItem(this.mob, new ItemStack(state.getBlock().asItem()));
                this.mob.level().setBlock(this.sapling, Blocks.AIR.defaultBlockState(), 3);
                this.sapling = null;
            } else {
                steer(this.mob, point);
            }
        }
    }

    /** Pega uma muda caída no chão (uma da pilha). */
    static final class PickUpSapling extends SaplingGoal {
        private @Nullable ItemEntity item;
        private int nextScan;

        PickUpSapling(Creature mob) {
            super(mob);
        }

        @Override
        public boolean canUse() {
            if (!this.awake() || !this.mob.getMainHandItem().isEmpty() || this.mob.tickCount < this.nextScan) return false;
            this.nextScan = this.mob.tickCount + 20;
            ItemEntity best = null;
            for (ItemEntity candidate : this.mob.level().getEntitiesOfClass(ItemEntity.class, this.mob.getBoundingBox().inflate(10.0),
                    e -> e.isAlive() && e.getItem().is(ItemTags.SAPLINGS))) {
                if (best == null || this.mob.distanceToSqr(candidate) < this.mob.distanceToSqr(best)) best = candidate;
            }
            this.item = best;
            return best != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.item != null && this.mob.getMainHandItem().isEmpty() && this.item.isAlive() && this.item.getItem().is(ItemTags.SAPLINGS)
                    && this.mob.distanceToSqr(this.item) <= 144.0;
        }

        @Override
        public void tick() {
            if (this.item == null) return;
            Vec3 point = Vec3.atCenterOf(this.item.blockPosition()).add(0.0, 0.15, 0.0);
            this.lookAt(point);
            if (this.mob.distanceToSqr(point) <= 1.5625) {
                ItemStack stack = this.item.getItem();
                holdItem(this.mob, stack.copyWithCount(1));
                if (stack.getCount() > 1) {
                    stack.shrink(1);
                    this.item.setItem(stack);
                    this.mob.take(this.item, 1);
                } else {
                    this.mob.take(this.item, 1);
                    this.item.discard();
                }
                this.item = null;
            } else {
                steer(this.mob, point);
            }
        }
    }

    /** Planta a muda que segura em grama ou terra perto, de vez em quando. */
    static final class PlantSapling extends SaplingGoal {
        private @Nullable BlockPos place;
        private int nextTry;

        PlantSapling(Creature mob) {
            super(mob);
        }

        private @Nullable BlockState sapling() {
            ItemStack held = this.mob.getMainHandItem();
            return held.is(ItemTags.SAPLINGS) && held.getItem() instanceof BlockItem block ? block.getBlock().defaultBlockState() : null;
        }

        private boolean fits(BlockPos place, BlockState sapling) {
            var level = this.mob.level();
            return level.getBlockState(place).isAir() && soil(level.getBlockState(place.below())) && sapling.canSurvive(level, place);
        }

        @Override
        public boolean canUse() {
            if (!this.awake() || this.mob.tickCount < this.nextTry) return false;
            BlockState sapling = this.sapling();
            if (sapling == null || this.mob.getRandom().nextInt(40) != 0) return false;
            var random = this.mob.getRandom();
            BlockPos here = this.mob.blockPosition();
            for (int i = 0; i < 32; i++) {
                int dx = random.nextIntBetweenInclusive(-8, 8), dz = random.nextIntBetweenInclusive(-8, 8);
                for (int down = 0; down <= 5; down++) {
                    BlockPos place = here.offset(dx, -down, dz).above();
                    if (this.fits(place, sapling)) {
                        this.place = place;
                        return true;
                    }
                }
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            BlockState sapling = this.sapling();
            return this.place != null && sapling != null && this.fits(this.place, sapling);
        }

        @Override
        public void tick() {
            BlockState sapling = this.sapling();
            if (this.place == null || sapling == null) return;
            Vec3 point = Vec3.atCenterOf(this.place).add(0.0, 0.15, 0.0);
            this.lookAt(point);
            if (this.mob.distanceToSqr(point) <= 2.1025) {
                this.mob.level().setBlock(this.place, sapling, 3);
                ItemStack held = this.mob.getMainHandItem();
                held.shrink(1);
                if (held.isEmpty()) this.mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                this.place = null;
            } else {
                steer(this.mob, point);
            }
        }

        @Override
        public void stop() {
            super.stop();
            this.place = null;
            this.nextTry = Math.max(this.nextTry, this.mob.tickCount + 60);
        }
    }
}
