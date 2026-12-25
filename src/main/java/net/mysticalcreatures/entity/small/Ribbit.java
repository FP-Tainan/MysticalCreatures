package net.mysticalcreatures.entity.small;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.block.SmallBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.alex.Liquid;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.SmallItems;
import org.jspecify.annotations.Nullable;

/**
 * O ribbit, povo-sapo do brejo. Cada um tem o seu ofício: os desocupados formam uma banda de até quatro, o jardineiro rega a horta, o
 * pescador pesca e troca peixe, o mercador vende o que há no brejo e o feiticeiro benze quem chega perto. Na chuva e nas quedas abrem o
 * guarda-chuva de folha.
 */
public final class Ribbit extends SmallCreature {
    /** O ofício, na ordem dos desenhos. */
    public enum Craft { NITWIT, GARDENER, FISHERMAN, MERCHANT, SORCERER }

    public enum Instrument {
        BASS, BONGO, FLUTE, GUITAR;

        private static final Instrument[] ALL = values();
    }

    private static final int FALLING = NEXT, SHELTERED = NEXT << 1, FISHING = NEXT << 2;
    /** Até onde um ouve a banda tocar, e o quadrado da distância do primeiro em que os outros ficam. */
    private static final double HEARING = 64.0, CIRCLE = 9.0;
    private static final int WATERING = 34, GARDEN_REST = 1200, CHANT = 22, BLESSING_REST = 12000;
    /** Os modelos: um por ofício, um por instrumento e um por guarda-chuva de cada ofício. */
    private static final int INSTRUMENTS = 5, UMBRELLAS = 9;
    private final Stall stall = new Stall(this, this::stock);
    private int rest;
    /** A planta que está regando. */
    private @Nullable BlockPos garden;

    public Ribbit(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.navigation.setCanOpenDoors(true);
        this.setPathfindingMalus(PathType.WATER, 0.0F);
        this.getAttribute(Attributes.WATER_MOVEMENT_EFFICIENCY).setBaseValue(1.0);
        this.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(0, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.5));
        this.goalSelector.addGoal(2, new Attend());
        this.goalSelector.addGoal(3, new GoHome());
        this.goalSelector.addGoal(4, new Play());
        this.goalSelector.addGoal(4, new Water());
        this.goalSelector.addGoal(4, new Fish());
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Frog.class, 4.0F, 0.1F));
        this.goalSelector.addGoal(7, new RandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
    }

    public Craft craft() {
        return Craft.values()[Math.floorMod(this.getVariant(), Craft.values().length)];
    }

    public void setCraft(Craft craft) {
        if (craft != this.craft()) this.stall.clear();
        this.setVariant(craft.ordinal());
    }

    /** Qual dos três guarda-chuvas é o dela. */
    private int umbrella() {
        return Math.floorMod(this.getUUID().hashCode(), 3);
    }

    /** O instrumento que está tocando; nada = não toca. */
    public @Nullable Instrument instrument() {
        int index = this.store();
        return index <= 0 || index > Instrument.ALL.length ? null : Instrument.ALL[index - 1];
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    // ---------------------------------------------------------------- na mão

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.AMETHYST_SHARD) && player.isSecondaryUseActive()) {
            if (!this.level().isClientSide()) this.markHome(player);
            return InteractionResult.SUCCESS;
        }
        if (hand != InteractionHand.MAIN_HAND || this.craft() != Craft.MERCHANT && this.craft() != Craft.FISHERMAN) return super.mobInteract(player, hand);
        if (!this.level().isClientSide()) this.stall.open(player);
        return InteractionResult.SUCCESS;
    }

    /** Os preços em ametista: o pescador vende o que pesca e compra peixe, o mercador vende o que há no brejo. */
    private void stock(MerchantOffers offers, RandomSource random) {
        List<MerchantOffer> pool = new ArrayList<>();
        if (this.craft() == Craft.FISHERMAN) {
            pool.add(sells(random, 4, 8, new ItemStack(Items.AXOLOTL_BUCKET), 1, 1, 12));
            pool.add(sells(random, 4, 8, new ItemStack(Items.TROPICAL_FISH_BUCKET), 1, 1, 12));
            pool.add(sells(random, 4, 8, new ItemStack(Items.COOKED_COD), 8, 24, 12));
            pool.add(sells(random, 4, 8, new ItemStack(Items.COOKED_SALMON), 8, 24, 12));
            ItemStack rod = EnchantmentHelper.enchantItem(random, new ItemStack(Items.FISHING_ROD), 5 + random.nextInt(15), this.registryAccess(),
                    this.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(net.minecraft.tags.EnchantmentTags.ON_TRADED_EQUIPMENT));
            pool.add(sells(random, 12, 16, rod, 1, 1, 4));
            pool.add(buys(random, Items.COD));
            pool.add(buys(random, Items.SALMON));
            for (int i = 0; i < 4; i++) offers.add(pool.remove(random.nextInt(pool.size())));
        } else if (this.craft() == Craft.MERCHANT) {
            offers.add(sells(random, 1, 1, new ItemStack(SmallBlocks.BROWN_TOADSTOOL), 8, 16, 32));
            offers.add(sells(random, 1, 1, new ItemStack(SmallBlocks.RED_TOADSTOOL), 8, 16, 32));
            offers.add(sells(random, 1, 1, new ItemStack(SmallBlocks.TOADSTOOL_STEM), 8, 16, 32));
            offers.add(sells(random, 1, 2, new ItemStack(SmallBlocks.MOSSY_OAK_PLANKS), 16, 32, 32));
            offers.add(sells(random, 2, 3, new ItemStack(SmallBlocks.SWAMP_LANTERN), 4, 8, 16));
            offers.add(sells(random, 6, 8, new ItemStack(SmallItems.MARACA), 1, 1, 4));
        }
    }

    private static MerchantOffer sells(RandomSource random, int low, int high, ItemStack item, int least, int most, int uses) {
        return new MerchantOffer(new ItemCost(Items.AMETHYST_SHARD, random.nextIntBetweenInclusive(low, high)), item.copyWithCount(random.nextIntBetweenInclusive(least, most)), uses, 2, 0.05F);
    }

    private static MerchantOffer buys(RandomSource random, ItemLike item) {
        return new MerchantOffer(new ItemCost(item, random.nextIntBetweenInclusive(16, 32)), new ItemStack(Items.AMETHYST_SHARD, random.nextIntBetweenInclusive(4, 8)), 12, 2, 0.05F);
    }

    /** Fica parado, olhando para quem está comprando. */
    private final class Attend extends Goal {
        Attend() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return Ribbit.this.stall.getTradingPlayer() != null;
        }

        @Override
        public void start() {
            Ribbit.this.navigation.stop();
        }

        @Override
        public void tick() {
            Player customer = Ribbit.this.stall.getTradingPlayer();
            if (customer != null) Ribbit.this.getLookControl().setLookAt(customer);
        }
    }

    // ---------------------------------------------------------------- a banda

    /** Os que tocam com este primeiro, ele também. */
    private List<Ribbit> band(Ribbit first) {
        return this.level().getEntitiesOfClass(Ribbit.class, first.getBoundingBox().inflate(HEARING, 16.0, HEARING), other -> other.isAlive() && other.instrument() != null && other.held() == first);
    }

    /** De dia, os desocupados se juntam em volta do primeiro que começou, cada um com um instrumento diferente. */
    private final class Play extends Goal {
        private @Nullable Ribbit first;
        private int left, wait, pause = Ribbit.this.random.nextInt(200);

        Play() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            Ribbit self = Ribbit.this;
            if (self.craft() != Craft.NITWIT || !self.canPlay() || --this.pause > 0) return false;
            this.pause = 20;
            this.first = this.lead();
            return this.first != null;
        }

        /** O primeiro da banda mais perto que ainda tem lugar; sem nenhuma por perto, ele mesmo. */
        private @Nullable Ribbit lead() {
            Ribbit self = Ribbit.this;
            List<Ribbit> firsts = self.level().getEntitiesOfClass(Ribbit.class, self.getBoundingBox().inflate(HEARING, 16.0, HEARING), other -> other != self && other.isAlive() && other.instrument() != null && other.held() == other);
            if (firsts.isEmpty()) return self;
            return firsts.stream().filter(other -> self.band(other).size() < Instrument.ALL.length).min(Comparator.comparingDouble(self::distanceToSqr)).orElse(null);
        }

        @Override
        public boolean canContinueToUse() {
            return this.first != null && this.left > 0 && Ribbit.this.canPlay();
        }

        @Override
        public void start() {
            this.left = 2000 + Ribbit.this.random.nextInt(1001);
            this.wait = 0;
        }

        @Override
        public void stop() {
            Ribbit.this.navigation.stop();
            Ribbit.this.setStore(0);
            Ribbit.this.hold(null);
            this.first = null;
            this.pause = 300 + Ribbit.this.random.nextInt(600);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Ribbit self = Ribbit.this;
            // o primeiro parou: outro da banda toma o lugar dele
            if (this.first != self && (!this.first.isAlive() || this.first.held() != this.first)) {
                this.first = this.lead();
                if (this.first == null) return;
                if (self.instrument() != null) self.hold(this.first);
            }
            boolean near = self.distanceToSqr(this.first) <= CIRCLE;
            if (self.instrument() == null) {
                if (!near || self.isInWater()) {
                    if (--this.wait <= 0 || self.navigation.isDone()) {
                        this.wait = 10;
                        if (!self.navigation.moveTo(this.first, 1.2)) this.left -= 100;
                    }
                    return;
                }
                List<Instrument> free = new ArrayList<>(List.of(Instrument.ALL));
                for (Ribbit other : self.band(this.first)) free.remove(other.instrument());
                if (free.isEmpty()) {
                    this.left = 0;
                    return;
                }
                self.navigation.stop();
                self.hold(this.first);
                self.setStore(1 + free.get(self.random.nextInt(free.size())).ordinal());
            }
            this.left--;
            if (!near || self.isInWater()) {
                self.setStore(0);
                self.hold(null);
                return;
            }
            self.navigation.stop();
            if (this.first != self) self.getLookControl().setLookAt(this.first, 30.0F, 30.0F);
            if (self.tickCount % 12 == 0 && self.level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.NOTE, self.getX(), self.getY() + 1.1, self.getZ(), 0, self.random.nextInt(24) / 24.0, 0.0, 0.0, 1.0);
        }
    }

    private boolean canPlay() {
        return this.level().isBrightOutside() && !this.marked(FALLING) && !this.isOnFire() && !this.isFreezing() && this.getLastHurtByMob() == null && this.stall.getTradingPlayer() == null;
    }

    // ---------------------------------------------------------------- os ofícios

    private static boolean thirsty(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(BlockTags.BEE_GROWABLES) && state.getBlock() instanceof BonemealableBlock plant && plant.isValidBonemealTarget(level, pos, state, BonemealSource.MOB);
    }

    /** O jardineiro vai até a plantação e rega o que está em volta. */
    private final class Water extends Goal {
        private @Nullable BlockPos plant;
        private int left;

        Water() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            Ribbit self = Ribbit.this;
            if (self.craft() != Craft.GARDENER || self.rest > 0 || self.tickCount % 40 > 1 || !self.level().isBrightOutside()) return false;
            this.plant = Liquid.closest(self, 16, 5, pos -> thirsty(self.level(), pos));
            return this.plant != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.plant != null && --this.left > 0 && (Ribbit.this.anim() == MowzAnim.RIBBIT_WATER || Ribbit.this.rest == 0);
        }

        @Override
        public void start() {
            this.left = 300;
        }

        @Override
        public void stop() {
            if (Ribbit.this.rest == 0) Ribbit.this.rest = 100;
            this.plant = null;
        }

        @Override
        public void tick() {
            Ribbit self = Ribbit.this;
            if (this.plant == null || self.anim() == MowzAnim.RIBBIT_WATER) return;
            Vec3 at = Vec3.atBottomCenterOf(this.plant);
            self.getLookControl().setLookAt(at.x, at.y + 0.4, at.z);
            if (self.distanceToSqr(at) < 2.6) {
                self.navigation.stop();
                self.steer(at.x - self.getX(), at.z - self.getZ(), 180.0F);
                self.garden = this.plant;
                self.animate(MowzAnim.RIBBIT_WATER);
            } else if (self.navigation.isDone() || self.tickCount % 20 < 2) {
                self.navigation.moveTo(at.x, at.y, at.z, 1.2);
            }
        }
    }

    private void water(ServerLevel level) {
        if (this.garden == null) return;
        this.rest = GARDEN_REST;
        for (BlockPos pos : BlockPos.betweenClosed(this.garden.offset(-1, -1, -1), this.garden.offset(1, 1, 1))) {
            if (!thirsty(level, pos)) continue;
            BlockState state = level.getBlockState(pos);
            ((BonemealableBlock) state.getBlock()).performBonemeal(level, this.random, pos.immutable(), state, BonemealSource.MOB);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 8, 0.3, 0.2, 0.3, 0.0);
        }
        this.garden = null;
    }

    /** O pescador para na beira d'água e fica lá de meio minuto a um minuto e meio. */
    private final class Fish extends Goal {
        private @Nullable BlockPos water;
        private Vec3 bank = Vec3.ZERO;
        private int left, walk;

        Fish() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            Ribbit self = Ribbit.this;
            if (self.craft() != Craft.FISHERMAN || self.rest > 0 || self.tickCount % 40 > 1 || !self.level().isBrightOutside()) return false;
            this.water = Liquid.closest(self, 16, 5, pos -> this.side(pos) != null);
            if (this.water == null) return false;
            Direction side = this.side(this.water);
            this.bank = Vec3.atBottomCenterOf(this.water.relative(side).above()).add(-side.getStepX() * 0.25, 0.0, -side.getStepZ() * 0.25);
            return true;
        }

        /** De que lado desta água dá para ficar em pé no seco. */
        private @Nullable Direction side(BlockPos pos) {
            Level level = Ribbit.this.level();
            if (!level.getFluidState(pos).is(FluidTags.WATER) || !level.getBlockState(pos.above()).isAir()) return null;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos dry = pos.relative(side);
                if (level.getBlockState(dry).isFaceSturdy(level, dry, Direction.UP) && level.getBlockState(dry.above()).isAir()) return side;
            }
            return null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.water != null && this.left > 0 && this.walk > 0 && Ribbit.this.level().isBrightOutside() && Ribbit.this.level().getFluidState(this.water).is(FluidTags.WATER);
        }

        @Override
        public void start() {
            this.left = 600 + Ribbit.this.random.nextInt(1201);
            this.walk = 400;
        }

        @Override
        public void stop() {
            Ribbit.this.mark(FISHING, false);
            Ribbit.this.rest = 200 + Ribbit.this.random.nextInt(400);
            this.water = null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Ribbit self = Ribbit.this;
            double far = self.position().distanceToSqr(this.bank);
            if (far < 0.12) {
                self.navigation.stop();
                self.mark(FISHING, true);
                this.left--;
                self.steer(this.water.getX() + 0.5 - self.getX(), this.water.getZ() + 0.5 - self.getZ(), 15.0F);
                self.getLookControl().setLookAt(this.water.getX() + 0.5, self.getEyeY(), this.water.getZ() + 0.5);
                if (self.tickCount % 60 == 0 && self.level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.FISHING, this.water.getX() + 0.5, this.water.getY() + 0.95, this.water.getZ() + 0.5, 4, 0.15, 0.0, 0.15, 0.05);
                return;
            }
            self.mark(FISHING, false);
            this.walk--;
            if (far < 1.5) self.getMoveControl().setWantedPosition(this.bank.x, this.bank.y, this.bank.z, 0.8);
            else if (self.navigation.isDone() || self.tickCount % 20 == 0) self.navigation.moveTo(this.bank.x, this.bank.y, this.bank.z, 1.1);
        }
    }

    /** O feiticeiro benze todos os jogadores em volta, com um só efeito, uma vez a cada dez minutos. */
    private void bless(ServerLevel level) {
        List<Holder<MobEffect>> gifts = List.of(MobEffects.REGENERATION, MobEffects.RESISTANCE, MobEffects.STRENGTH, MobEffects.JUMP_BOOST, MobEffects.HASTE, MobEffects.HEALTH_BOOST);
        Holder<MobEffect> gift = gifts.get(this.random.nextInt(gifts.size()));
        for (Player player : this.blessed(level)) {
            player.addEffect(new MobEffectInstance(gift, gift == MobEffects.REGENERATION ? 1200 : 2400), this);
            level.sendParticles(ParticleTypes.WITCH, player.getX(), player.getY(0.5), player.getZ(), 15, 0.4, 0.6, 0.4, 0.0);
        }
    }

    private List<Player> blessed(ServerLevel level) {
        return level.getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(32.0, 5.0, 32.0), player -> !player.isSpectator() && player.isAlive());
    }

    /** Volta para perto de casa de noite, ou quando se afastou demais. */
    private final class GoHome extends Goal {
        GoHome() {
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Vec3 home = Ribbit.this.markedHome();
            return home != null && Ribbit.this.distanceToSqr(home) > (Ribbit.this.level().isBrightOutside() ? 1024.0 : 64.0);
        }

        @Override
        public void tick() {
            Ribbit self = Ribbit.this;
            Vec3 home = self.markedHome();
            if (home == null || !self.navigation.isDone() && self.tickCount % 40 > 1) return;
            Vec3 way = home;
            // de longe, vai por etapas
            if (self.distanceToSqr(home) > 256.0) {
                Vec3 step = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosTowards(self, 16, 7, home, Math.PI / 2.0);
                if (step != null) way = step;
            }
            self.navigation.moveTo(way.x, way.y, way.z, 1.4);
        }

        @Override
        public void stop() {
            Ribbit.this.navigation.stop();
        }
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected boolean holds(MowzAnim anim) {
        return anim == MowzAnim.RIBBIT_WATER;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        this.stall.tick();
        if (this.rest > 0) this.rest--;
        if (this.tickCount % 600 == 0) this.heal(1.0F);
        boolean aloft = !this.onGround() && !this.isInWater() && !this.isPassenger() && (this.marked(FALLING) || this.fallDistance >= 2.0);
        this.mark(FALLING, aloft);
        if (aloft) {
            this.resetFallDistance();
            Vec3 drop = this.getDeltaMovement();
            this.setDeltaMovement(drop.x, Math.max(drop.y, -0.1), drop.z);
        }
        if (this.tickCount % 10 == 0) this.mark(SHELTERED, level.isRainingAt(this.blockPosition().above()));
        if (this.craft() == Craft.SORCERER && this.rest == 0 && this.idle() && this.tickCount % 20 == 0 && !this.blessed(level).isEmpty()) {
            this.rest = BLESSING_REST;
            this.animate(MowzAnim.RIBBIT_SPELL);
            this.say("ribbit_magic", 1.0F, 1.0F);
        }
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        if (anim == MowzAnim.RIBBIT_WATER) {
            if (tick % 3 == 0) {
                Vec3 at = this.ahead(0.7, 0.0, 0.5);
                level.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 3, 0.15, 0.05, 0.15, 0.0);
            }
            if (tick == WATERING - 1) this.water(level);
        } else if (anim == MowzAnim.RIBBIT_SPELL && tick == CHANT - 1) this.bless(level);
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, net.minecraft.world.damagesource.DamageSource source) {
        return false;
    }

    // ---------------------------------------------------------------- pose, voz e gravação

    public boolean isUnderUmbrella() {
        return this.marked(FALLING) || this.marked(SHELTERED) && this.instrument() == null;
    }

    @Override
    protected String pose() {
        if (this.marked(FALLING)) return "fall";
        if (this.instrument() != null) return "play";
        if (this.marked(FISHING)) return "fish";
        return super.pose();
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        Instrument instrument = this.instrument();
        look.form = this.isUnderUmbrella() ? UMBRELLAS + this.craft().ordinal() * 3 + this.umbrella() : instrument != null ? INSTRUMENTS + instrument.ordinal() : this.craft().ordinal();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.say("ribbit_step", 0.4F, 1.0F);
    }

    @Override
    public int getAmbientSoundInterval() {
        return 160;
    }

    @Override
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        super.die(source);
        this.stall.setTradingPlayer(null);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        this.stall.save(output);
        output.putInt("Rest", this.rest);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.stall.load(input);
        this.rest = input.getIntOr("Rest", 0);
        // a banda não atravessa o fechar do mundo
        this.setStore(0);
    }
}
