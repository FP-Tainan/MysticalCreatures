package net.mysticalcreatures.entity.ice;

import java.util.EnumSet;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * As do Ice and Fire que têm dono: obedecem às ordens dele, guardam um lar, cruzam, crescem, usam sela, baú e armadura e o
 * carregam. Quem está montado manda pelo pulo do jogo (subir) e por três teclas do mod (descer, golpear e soprar).
 */
public abstract class IceMount extends IceCreature {
    protected static final int SADDLED = OWN, CHESTED = OWN << 1, BABY = OWN << 2, FLYING = OWN << 3, HOVERING = OWN << 4, FALLEN = OWN << 5, GROUNDED = OWN << 6, FEMALE = OWN << 7, ARMOR = OWN << 8;
    /** As teclas de quem monta, como vêm do cliente. */
    public static final int KEY_DOWN = 1, KEY_STRIKE = 2, KEY_BREATH = 4, KEY_POWER = 8;
    /** O mais depressa que ela sobe ou desce com alguém em cima, em blocos por tick: o mesmo que anda para a frente. */
    protected static final double FASTEST = 0.9;
    /** Quanto o filhote leva para crescer e o casal para cruzar de novo, em ticks. */
    public static final int CHILDHOOD = 24000, REST = 6000;
    /** As ordens do dono. */
    public static final int WANDER = 0, SIT = 1, ESCORT = 2;
    protected final SimpleContainer pack = new SimpleContainer(this.packSize()) {
        @Override
        public void setChanged() {
            super.setChanged();
            if (IceMount.this.level() instanceof ServerLevel level) IceMount.this.wear(level);
        }

        @Override
        public boolean stillValid(Player player) {
            return IceMount.this.isAlive() && player.isWithinEntityInteractionRange(IceMount.this, 4.0);
        }
    };
    private int age, love, keys;
    private boolean small;

    protected IceMount(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    // ---------------------------------------------------------------- o que muda de uma para outra

    /** Os espaços do inventário: sela, baú, armadura e os quinze do baú; 0 = não carrega nada. */
    protected int packSize() {
        return 18;
    }

    /** 1 = ferro, 2 = ouro, 3 = diamante; 0 = não é armadura dela. */
    public int armorTier(ItemStack stack) {
        return 0;
    }

    /** Do cruzamento nasce o ovo ou o filhote. */
    protected void bear(ServerLevel level, IceMount partner) {}

    /** Este outro, da mesma espécie e também pronto, serve de par. */
    protected boolean pairsWith(IceMount other) {
        return true;
    }

    /** Até onde procura par, em blocos. */
    protected double mateRange() {
        return 8.0;
    }

    /** A que distância do par nasce o filhote. */
    protected double mateReach() {
        return Math.max(3.0, 2.0 * this.getBbWidth());
    }

    protected int mateXp() {
        return this.random.nextInt(7) + 1;
    }

    /** A flauta de osso de dragão manda descer. */
    public void heedFlute(Player player) {}

    // ---------------------------------------------------------------- idade

    @Override
    public boolean isBaby() {
        return this.marked(BABY);
    }

    /** Negativa, faz crescer; positiva, descansa do último cruzamento. */
    public int age() {
        return this.age;
    }

    public void setAge(int age) {
        this.age = age;
        this.mark(BABY, age < 0);
    }

    /** Quem cruza tem filhote. */
    protected boolean raisesYoung() {
        return this.goalSelector.getAvailableGoals().stream().anyMatch(goal -> goal.getGoal() instanceof Mate);
    }

    /** O jogo só sabe fazer filhotes dos animais dele; assim o ovo usado num adulto também dá um daqui. */
    @Override
    public void setBaby(boolean baby) {
        if (baby != this.isBaby() && (!baby || this.raisesYoung())) this.setAge(baby ? -CHILDHOOD : 0);
    }

    @Override
    protected void onOffspringSpawnedFromEgg(Player player, Mob offspring) {
        if (offspring instanceof IceMount young) young.setVariant(this.getVariant());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (this.small != this.isBaby()) {
            this.small = this.isBaby();
            this.refreshDimensions();
        }
    }

    public boolean isInLove() {
        return this.love > 0;
    }

    /** Pronta para cruzar, por meio minuto. */
    protected final void fallInLove(ServerLevel level) {
        this.love = 600;
        this.hearts(level, 7);
    }

    protected final void hearts(ServerLevel level, int count) {
        this.cloud(level, ParticleTypes.HEART, count);
    }

    protected final void cloud(ServerLevel level, ParticleOptions particle, int count) {
        level.sendParticles(particle, this.getX(), this.getY(0.5) + 0.3, this.getZ(), count, this.getBbWidth() * 0.5, this.getBbHeight() * 0.3, this.getBbWidth() * 0.5, 0.02);
    }

    // ---------------------------------------------------------------- marcas

    public final boolean isSaddled() {
        return this.marked(SADDLED);
    }

    public final boolean isChested() {
        return this.marked(CHESTED);
    }

    public final int armor() {
        return (this.marked(ARMOR) ? 1 : 0) + (this.marked(ARMOR << 1) ? 2 : 0);
    }

    @Override
    public boolean isFlying() {
        return this.marked(FLYING);
    }

    /** Sem isto, o servidor que proíbe voar expulsa quem fica parado no ar em cima dela. */
    @Override
    public boolean isFlyingVehicle() {
        return this.isFlying() || this.isHovering();
    }

    protected final void setFlying(boolean flying) {
        this.mark(FLYING, flying);
    }

    public final boolean isHovering() {
        return this.marked(HOVERING);
    }

    protected final void setHovering(boolean hovering) {
        this.mark(HOVERING, hovering);
    }

    // ---------------------------------------------------------------- inventário

    public final SimpleContainer pack() {
        return this.pack;
    }

    /** O que está no inventário passa a valer no corpo; tirar o baú derruba o que ele guardava. */
    protected void wear(ServerLevel level) {
        if (this.packSize() < 18) return;
        this.mark(SADDLED, this.pack.getItem(0).is(Items.SADDLE));
        boolean chested = this.pack.getItem(1).is(Items.CHEST);
        if (this.isChested() && !chested) {
            for (int i = 3; i < 18; i++) {
                ItemStack stack = this.pack.removeItemNoUpdate(i);
                if (!stack.isEmpty()) this.spawnAtLocation(level, stack, 1.0F);
            }
        }
        this.mark(CHESTED, chested);
        int tier = this.armorTier(this.pack.getItem(2));
        this.mark(ARMOR, (tier & 1) != 0);
        this.mark(ARMOR << 1, (tier & 2) != 0);
        this.getAttribute(Attributes.ARMOR).setBaseValue(this.kind().armor + tier * 10.0);
    }

    /** Este item cabe neste espaço do inventário. */
    public boolean fits(int slot, ItemStack stack) {
        return switch (slot) {
            case 0 -> stack.is(Items.SADDLE);
            case 1 -> stack.is(Items.CHEST);
            case 2 -> this.armorTier(stack) > 0;
            default -> this.isChested();
        };
    }

    protected final void openPack(Player player) {
        if (player instanceof ServerPlayer owner && this.packSize() > 0) owner.openMenu(new IceMenu.Provider(this));
    }

    @Override
    protected void dropEquipment(ServerLevel level) {
        super.dropEquipment(level);
        for (int i = 0; i < this.packSize(); i++) {
            ItemStack stack = this.pack.removeItemNoUpdate(i);
            if (!stack.isEmpty()) this.spawnAtLocation(level, stack);
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.age != 0) output.putInt("Age", this.age);
        if (this.love > 0) output.putInt("InLove", this.love);
        if (this.isFlying()) output.putBoolean("Flying", true);
        if (this.isHovering()) output.putBoolean("Hovering", true);
        if (this.packSize() > 0) ContainerHelper.saveAllItems(output, this.pack.getItems());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setAge(input.getIntOr("Age", 0));
        this.love = input.getIntOr("InLove", 0);
        this.setFlying(input.getBooleanOr("Flying", false));
        this.setHovering(input.getBooleanOr("Hovering", false));
        if (this.packSize() > 0) {
            ContainerHelper.loadAllItems(input, this.pack.getItems());
            if (this.level() instanceof ServerLevel level) this.wear(level);
        }
        if (this.isInSittingPose()) this.leans.set(Lean.SIT, 20.0F);
    }

    // ---------------------------------------------------------------- ordens

    protected final void command(int command) {
        this.setPetMode(command);
        this.setOrderedToSit(command == SIT);
    }

    @Override
    public boolean followsOwner() {
        return this.petMode() == ESCORT;
    }

    protected final void tell(Player player, String message, Object... args) {
        player.sendOverlayMessage(Component.translatable("message.mysticalcreatures." + message, args));
    }

    /** Só o que o dono marcou: nenhuma escolhe um lar por conta própria. */
    @Override
    public @Nullable Vec3 home() {
        return this.markedHome();
    }

    /** O dono marca aqui o lar dela, ou desmarca o que havia. */
    protected final void markHome(Player player) {
        if (this.home() != null) {
            this.setHome(null);
            this.tell(player, "ice_mount.remove_home");
            return;
        }
        BlockPos here = this.blockPosition();
        this.setHome(Vec3.atBottomCenterOf(here));
        this.tell(player, "ice_mount.new_home", here.getX(), here.getY(), here.getZ());
    }

    /** Come da mão do dono: o som, as migalhas e um a menos na pilha. */
    protected final void munch(Player player, ItemStack stack, float heal) {
        if (heal > 0.0F) this.heal(heal);
        this.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 1.0F);
        if (this.level() instanceof ServerLevel level) this.cloud(level, new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(stack)), 6);
        stack.consume(1, player);
    }

    // ---------------------------------------------------------------- quem monta

    /** Só o dono manda; os outros são carga. */
    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        for (Entity passenger : this.getPassengers()) {
            if (passenger instanceof Player player && this.getTarget() != player && this.isOwnedBy(player)) return player;
        }
        return null;
    }

    protected final @Nullable Player rider() {
        return this.getControllingPassenger() instanceof Player player ? player : null;
    }

    public final void setKeys(int keys) {
        this.keys = keys;
    }

    public final int keys() {
        return this.keys;
    }

    protected final boolean pressed(int key) {
        return (this.keys & key) != 0;
    }

    /** Quem monta segura o pulo: subir. */
    protected final boolean rising() {
        Player rider = this.rider();
        if (rider == null) return false;
        return rider instanceof ServerPlayer player ? player.getLastClientInput().jump() : rider.isJumping();
    }

    /** Quem monta anda de fato, ou está parado; no servidor vale o que o cliente dele contou. */
    protected final double pace() {
        Player rider = this.rider();
        Vec3 way = rider != null && !this.level().isClientSide() ? rider.getKnownMovement() : this.getDeltaMovement();
        return way.horizontalDistanceSqr();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        // quem está em cima não a fere
        if (source.getEntity() != null && source.getEntity() == this.getControllingPassenger()) return false;
        return super.hurtServer(level, source, damage);
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    /** Livre para andar por conta própria. */
    public boolean canMove() {
        return !this.isInSittingPose() && !this.isOrderedToSit() && this.getControllingPassenger() == null && this.lean(Lean.SIT) == 0.0F;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.age < 0) {
            if (++this.age == 0) this.setAge(0);
        } else if (this.age > 0) {
            this.age--;
        }
        if (this.love > 0 && --this.love % 10 == 0) this.hearts(level, 1);
        if (this.getControllingPassenger() == null) this.keys = 0;
        // com o dono em cima, ela se levanta; quando ele desce, volta a cumprir a ordem
        this.setOrderedToSit(this.isTame() && this.petMode() == SIT && this.getControllingPassenger() == null);
        LivingEntity target = this.getTarget();
        if (target != null && (!target.isAlive() || this.getControllingPassenger() != null)) this.setTarget(null);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.saddled = this.isSaddled();
        look.chested = this.isChested();
        look.armor = this.armor();
        look.ridden = this.getControllingPassenger() != null;
        look.flying = this.isFlying();
        look.hovering = this.isHovering();
        look.male = !this.marked(FEMALE);
    }

    // ---------------------------------------------------------------- objetivos

    /** Procura par para cruzar: andam um ao encontro do outro e, três segundos depois, perto, {@link #bear}. */
    public static final class Mate extends Goal {
        private final IceMount self;
        private final double speed;
        private @Nullable IceMount partner;
        private int together;

        public Mate(IceMount self, double speed) {
            this.self = self;
            this.speed = speed;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!this.self.isInLove() || this.self.isInSittingPose()) return false;
            double near = Double.MAX_VALUE;
            this.partner = null;
            for (IceMount other : this.self.level().getEntitiesOfClass(IceMount.class, this.self.getBoundingBox().inflate(this.self.mateRange()), other -> other != this.self && other.getType() == this.self.getType() && other.isInLove() && this.self.pairsWith(other))) {
                double distance = this.self.distanceToSqr(other);
                if (distance >= near) continue;
                this.partner = other;
                near = distance;
            }
            return this.partner != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.partner != null && this.partner.isAlive() && this.partner.isInLove() && this.self.isInLove() && this.together < 100;
        }

        @Override
        public void stop() {
            this.partner = null;
            this.together = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (this.partner == null || !(this.self.level() instanceof ServerLevel level)) return;
            // o jogo só confere se o objetivo continua a cada dois ticks: sem isto, o par repetia o filhote no seguinte
            if (!this.self.isInLove() || !this.partner.isInLove()) return;
            this.self.getLookControl().setLookAt(this.partner, 10.0F, this.self.getMaxHeadXRot());
            this.self.getNavigation().moveTo(this.partner, this.speed);
            double close = this.self.mateReach() * this.self.mateReach();
            if (++this.together < 60 || this.self.distanceToSqr(this.partner) >= close) return;
            IceMount partner = this.partner;
            this.self.bear(level, partner);
            for (IceMount parent : new IceMount[] {this.self, partner}) {
                parent.setAge(REST);
                parent.love = 0;
            }
            this.self.hearts(level, 7);
            if (level.getGameRules().get(GameRules.MOB_DROPS)) level.addFreshEntity(new ExperienceOrb(level, this.self.getX(), this.self.getY(), this.self.getZ(), this.self.mateXp()));
        }
    }

    /** Vai até a comida largada no chão e a come. */
    protected static final class Fetch extends Goal {
        private final IceMount self;
        private final Predicate<ItemStack> wants;
        private final DoubleSupplier reachSqr;
        private final Consumer<ItemEntity> eats;
        private @Nullable ItemEntity food;

        public Fetch(IceMount self, Predicate<ItemStack> wants, double reachSqr, Consumer<ItemEntity> eats) {
            this(self, wants, () -> reachSqr, eats);
        }

        public Fetch(IceMount self, Predicate<ItemStack> wants, DoubleSupplier reachSqr, Consumer<ItemEntity> eats) {
            this.self = self;
            this.wants = wants;
            this.reachSqr = reachSqr;
            this.eats = eats;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        private boolean seek() {
            double range = this.self.getAttributeValue(Attributes.FOLLOW_RANGE), near = Double.MAX_VALUE;
            this.food = null;
            for (ItemEntity item : this.self.level().getEntitiesOfClass(ItemEntity.class, this.self.getBoundingBox().inflate(range, 4.0, range), item -> item.isAlive() && this.wants.test(item.getItem()))) {
                double distance = this.self.distanceToSqr(item);
                if (distance >= near) continue;
                this.food = item;
                near = distance;
            }
            return this.food != null;
        }

        @Override
        public boolean canUse() {
            return this.self.getRandom().nextInt(reducedTickDelay(20)) == 0 && this.self.canMove() && this.seek();
        }

        @Override
        public boolean canContinueToUse() {
            return this.food != null && this.food.isAlive() && !this.self.getNavigation().isDone() && this.self.canMove();
        }

        @Override
        public void start() {
            if (this.food != null) this.self.getNavigation().moveTo(this.food, 0, 1.0);
        }

        @Override
        public void stop() {
            this.food = null;
        }

        @Override
        public void tick() {
            if (this.food == null || !this.food.isAlive() || this.self.distanceToSqr(this.food) > this.reachSqr.getAsDouble()) return;
            this.eats.accept(this.food);
            ItemStack left = this.food.getItem().copy();
            left.shrink(1);
            if (left.isEmpty()) this.food.discard();
            else this.food.setItem(left);
            this.food = null;
        }
    }
}
