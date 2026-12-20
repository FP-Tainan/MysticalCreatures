package net.mysticalcreatures.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.item.ElfItems;
import org.jspecify.annotations.Nullable;

/**
 * O elfo da floresta do Rich's Races: arqueiro que não luta de perto, neutro com o jogador e caçador de monstros, com o
 * Arco Élfico na mão. Vende frutas, flechas e mudas por bagas-doces (às vezes o próprio arco). Os que nascem sozinhos
 * vêm em bando de 2 a 4, cada um com uma cara, e marcham em diagonal pela floresta, parando para olhar o jogador.
 */
public class WoodElf extends Creature implements Merchant {
    /** Direção da marcha do bando: 0 nordeste, 1 sudeste, 2 sudoeste, 3 noroeste; -1 = não marcha (ovo, comando). */
    private int marchDirection = -1;
    private @Nullable Player tradingPlayer;
    private @Nullable MerchantOffers offers;

    public WoodElf(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    public int marchDirection() {
        return this.marchDirection;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        // a flecha a cada 1,5 s a até 15 blocos; mirando, os braços vão para a pose do arco
        this.goalSelector.addGoal(2, new RangedAttackGoal(this, 1.0, 30, 15.0F) {
            @Override
            public void start() {
                super.start();
                WoodElf.this.setAggressive(true);
            }

            @Override
            public void stop() {
                super.stop();
                WoodElf.this.setAggressive(false);
            }
        });
        this.goalSelector.addGoal(3, new StopAndLook(this));
        this.goalSelector.addGoal(4, new March(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        // quem bate num elfo vira alvo do bando inteiro (o tiro de outro elfo não conta)
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, WoodElf.class).setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false, (target, level) -> hunts(target)));
    }

    /**
     * Os monstros que o elfo caça: os do jogo menos creeper e chefes, e menos enderman, piglin zumbi e Warden, que o
     * original provocava à toa; das criaturas do mod, só as hostis que não são de ninguém (nem montarias).
     */
    public static boolean hunts(LivingEntity target) {
        if (!(target instanceof Enemy) || target instanceof Creeper || target.getType().builtInRegistryHolder().is(ConventionalEntityTypeTags.BOSSES)) return false;
        if (target instanceof Enderman || target instanceof ZombifiedPiglin || target instanceof Warden) return false;
        if (target instanceof Creature creature) {
            return creature.kind().temper == Kind.Temper.HOSTILE && !creature.isTame() && !(creature instanceof MountCreature) && !(creature instanceof WoodElf);
        }
        return true;
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        Arrow arrow = new Arrow(this.level(), this, new ItemStack(Items.ARROW), null);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        double dx = target.getX() - this.getX();
        double dy = target.getY(1.0 / 3.0) - arrow.getY();
        double dz = target.getZ() - this.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        arrow.shoot(dx, dy + horizontal * 0.2, dz, 1.6F, 14 - this.level().getDifficulty().getId() * 4);
        this.playSound(SoundEvents.SKELETON_SHOOT, 1.0F, 1.0F / (this.getRandom().nextFloat() * 0.4F + 0.8F));
        this.level().addFreshEntity(arrow);
    }

    @Override
    protected boolean considersEntityAsAlly(net.minecraft.world.entity.Entity other) {
        return other instanceof WoodElf || super.considersEntityAsAlly(other);
    }

    // ---------------------------------------------------------------- nascimento e bando

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        // o Arco Élfico sempre na mão, com 10% de chance de cair
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ElfItems.ELVEN_BOW));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.1F);
        if (spawnData instanceof Band band) {
            this.marchDirection = band.direction;
            this.setVariant(band.nextSkin(this.random));
            return band;
        }
        if (reason != EntitySpawnReason.NATURAL && reason != EntitySpawnReason.CHUNK_GENERATION) return data;
        // quem nasce sozinho lidera um bando de 2 a 4, todos com caras diferentes e a mesma direção de marcha
        Band band = new Band(this.random.nextInt(4), this.random);
        this.marchDirection = band.direction;
        this.setVariant(band.nextSkin(this.random));
        int friends = 1 + this.random.nextInt(3);
        for (int i = 0; i < friends; i++) {
            WoodElf friend = (WoodElf) this.getType().create(level.getLevel(), reason);
            if (friend == null) continue;
            BlockPos at = this.blockPosition();
            for (int tries = 0; tries < 6; tries++) {
                BlockPos pos = this.blockPosition().offset(this.random.nextInt(5) - 2, 0, this.random.nextInt(5) - 2);
                if (level.getBlockState(pos.below()).isSolid() && level.noCollision(friend.getType().getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5))) {
                    at = pos;
                    break;
                }
            }
            friend.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, this.getYRot(), 0.0F);
            friend.finalizeSpawn(level, difficulty, reason, band);
            level.addFreshEntity(friend);
        }
        return band;
    }

    /** O bando: a direção da marcha e as seis caras, embaralhadas, para ninguém repetir (passando de seis, sorteia). */
    static final class Band implements SpawnGroupData {
        final int direction;
        private final List<Integer> skins = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5));

        Band(int direction, net.minecraft.util.RandomSource random) {
            this.direction = direction;
            for (int i = this.skins.size() - 1; i > 0; i--) Collections.swap(this.skins, i, random.nextInt(i + 1));
        }

        int nextSkin(net.minecraft.util.RandomSource random) {
            return this.skins.isEmpty() ? random.nextInt(6) : this.skins.removeFirst();
        }
    }

    /** Só para os elfos de bando, sem alvo: o jogador a até 8 blocos faz o elfo parar e olhar para ele. */
    static final class StopAndLook extends Goal {
        private final WoodElf elf;
        private @Nullable Player player;
        private int checks;

        StopAndLook(WoodElf elf) {
            this.elf = elf;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (this.elf.marchDirection < 0 || this.elf.getTarget() != null || ++this.checks % 10 != 0) return false;
            this.player = this.elf.level().getNearestPlayer(this.elf, 8.0);
            return this.player != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.player != null && this.player.isAlive() && this.elf.getTarget() == null && this.elf.distanceToSqr(this.player) <= 64.0;
        }

        @Override
        public void start() {
            this.elf.getNavigation().stop();
        }

        @Override
        public void stop() {
            this.player = null;
        }

        @Override
        public void tick() {
            if (this.player != null) this.elf.getLookControl().setLookAt(this.player, 30.0F, 30.0F);
        }
    }

    /**
     * A marcha do bando: trechos de 12 blocos na diagonal; quem não consegue seguir (ou anda menos de 3 blocos) descansa
     * de 3 a 6 s e gira no sentido horário. Cada elfo gira sozinho, então o bando se espalha com o tempo, como no original.
     */
    static final class March extends Goal {
        private final WoodElf elf;
        private int rest;
        private double startX, startZ;

        March(WoodElf elf) {
            this.elf = elf;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (this.elf.marchDirection < 0 || this.elf.getTarget() != null || this.elf.isPassenger() || !this.elf.onGround()) return false;
            if (this.rest > 0) {
                this.rest--;
                return false;
            }
            int direction = this.elf.marchDirection;
            int x = this.elf.getBlockX() + (direction == 0 || direction == 1 ? 12 : -12);
            int z = this.elf.getBlockZ() + (direction == 1 || direction == 2 ? 12 : -12);
            if (!this.elf.level().hasChunkAt(new BlockPos(x, 0, z))) {
                this.rest = 100;
                return false;
            }
            int y = this.elf.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            this.startX = this.elf.getX();
            this.startZ = this.elf.getZ();
            if (!this.elf.getNavigation().moveTo(x + 0.5, y, z + 0.5, 0.62)) {
                this.turn();
                return false;
            }
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return !this.elf.getNavigation().isDone() && this.elf.getTarget() == null;
        }

        @Override
        public void stop() {
            if (!this.elf.getNavigation().isDone()) {
                this.elf.getNavigation().stop();
                return;
            }
            double dx = this.elf.getX() - this.startX, dz = this.elf.getZ() - this.startZ;
            if (dx * dx + dz * dz < 9.0) this.turn();
        }

        private void turn() {
            this.rest = 30 + this.elf.getRandom().nextInt(30);
            this.elf.marchDirection = (this.elf.marchDirection + 1) % 4;
        }
    }

    // ---------------------------------------------------------------- trocas

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !this.isAlive() || this.tradingPlayer != null || this.getTarget() == player) {
            return super.mobInteract(player, hand);
        }
        if (this.level() instanceof ServerLevel) {
            this.setTradingPlayer(player);
            this.openTradingScreen(player, this.getDisplayName(), 1);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        Player player = this.tradingPlayer;
        if (player == null || this.level().isClientSide()) return;
        if (!this.stillValid(player)) {
            this.setTradingPlayer(null);
            return;
        }
        // negociando, para e olha o freguês
        this.getNavigation().stop();
        this.getLookControl().setLookAt(player, 30.0F, 30.0F);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt) this.setTradingPlayer(null);
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        this.setTradingPlayer(null);
        super.die(source);
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        Player before = this.tradingPlayer;
        this.tradingPlayer = player;
        if (player == null && before != null && before.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu && before instanceof net.minecraft.server.level.ServerPlayer server) server.closeContainer();
    }

    @Override
    public @Nullable Player getTradingPlayer() {
        return this.tradingPlayer;
    }

    /**
     * Criadas na primeira conversa: 2 ou 3 de (6 flechas, 1 maçã, 2 bagas brilhantes, 1 muda de carvalho) por 1
     * baga-doce cada, 12 usos; e, em 10% dos elfos, o Arco Élfico por 24 bagas-doces, uma vez. Não reabastecem.
     */
    @Override
    public MerchantOffers getOffers() {
        if (this.offers == null) {
            this.offers = new MerchantOffers();
            if (!this.level().isClientSide()) {
                List<ItemStack> goods = new ArrayList<>(List.of(new ItemStack(Items.ARROW, 6), new ItemStack(Items.APPLE),
                        new ItemStack(Items.GLOW_BERRIES, 2), new ItemStack(Items.OAK_SAPLING)));
                for (int i = goods.size() - 1; i > 0; i--) Collections.swap(goods, i, this.random.nextInt(i + 1));
                int count = 2 + this.random.nextInt(2);
                for (int i = 0; i < count; i++) this.offers.add(new MerchantOffer(new ItemCost(Items.SWEET_BERRIES, 1), goods.get(i), 12, 1, 0.05F));
                if (this.random.nextFloat() < 0.1F) this.offers.add(new MerchantOffer(new ItemCost(Items.SWEET_BERRIES, 24), new ItemStack(ElfItems.ELVEN_BOW), 1, 5, 0.0F));
            }
        }
        return this.offers;
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
        this.offers = offers;
    }

    /** Cada troca conta um uso, dá 3 a 6 de experiência e deixa o elfo ficar (no original ele sumia longe, com as trocas). */
    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        this.setPersistenceRequired();
        if (offer.shouldRewardExp() && this.level() instanceof ServerLevel level) {
            level.addFreshEntity(new ExperienceOrb(level, this.getX(), this.getY() + 0.5, this.getZ(), 3 + this.random.nextInt(4)));
        }
        this.playSound(SoundEvents.ITEM_PICKUP, 0.6F, 1.2F);
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {
    }

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.ITEM_PICKUP;
    }

    @Override
    public boolean isClientSide() {
        return this.level().isClientSide();
    }

    @Override
    public boolean stillValid(Player player) {
        return this.tradingPlayer == player && this.isAlive() && player.isAlive() && this.getTarget() == null && this.distanceToSqr(player) <= 64.0;
    }

    // ---------------------------------------------------------------- gravação

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("MarchDirection", this.marchDirection);
        if (!this.level().isClientSide() && this.offers != null) output.store("Offers", MerchantOffers.CODEC, this.offers);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.marchDirection = input.getIntOr("MarchDirection", -1);
        this.offers = input.read("Offers", MerchantOffers.CODEC).orElse(null);
    }
}
