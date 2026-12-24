package net.mysticalcreatures.entity.ice;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.PetGoals;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.IceItems;
import net.mysticalcreatures.item.IceTags;
import org.jspecify.annotations.Nullable;

/**
 * O hipogrifo: meio águia, meio cavalo, das montanhas. Come pé de coelho largado no chão e, depois de alguns, fica de quem o
 * largou; de sela, voa com o dono e bate com o bico e as garras.
 */
public class Hippogryph extends IceMount {
    public static final int BLACK = 0, BROWN = 1, GRAY = 2, CHESTNUT = 3, CREAMY = 4, DARK_BROWN = 5, WHITE = 6, DODO = 7;
    /** Até onde ele sobe sozinho acima do chão. */
    private static final int CEILING = 24;
    private int flyTicks, hoverTicks, airborne, climb, feedings;
    private boolean overAir, winged;
    private final WaterAvoidingRandomFlyingGoal soar = new WaterAvoidingRandomFlyingGoal(this, 1.0);

    public Hippogryph(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.getAttribute(Attributes.FLYING_SPEED).setBaseValue(1.0);
        this.goalSelector.addGoal(6, this.soar);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new PetGoals.Sit(this));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2, true));
        this.goalSelector.addGoal(4, new Mate(this, 1.0));
        this.goalSelector.addGoal(5, new TemptGoal(this, 1.0, stack -> stack.is(IceTags.TEMPT_HIPPOGRYPH), false));
        this.goalSelector.addGoal(5, new Fetch(this, stack -> stack.is(IceTags.TAME_HIPPOGRYPH), 4.0 * 1.7 * 1.7 + 0.25, this::fed));
        this.goalSelector.addGoal(7, new RandomStrollGoal(this, 1.0, 20) {
            @Override
            public boolean canUse() {
                return !Hippogryph.this.aloft() && Hippogryph.this.canMove() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !Hippogryph.this.aloft() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, LivingEntity.class, 6.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new PetGoals.OwnerHurtBy(this));
        this.targetSelector.addGoal(2, new PetGoals.OwnerHurt(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Animal.class, 20, false, false, (prey, level) -> this.canMove() && !(prey instanceof AbstractHorse)
                && prey.getBbWidth() <= this.getBbWidth() && (!this.isTame() || fairGame(prey))));
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Player.class, 350, false, false, (prey, level) -> !this.isTame()));
    }

    /** A cor vem do lugar onde ele nasce; onde nenhuma manda, sorteia. */
    public static int colorOf(Holder<Biome> biome, RandomSource random) {
        List<Integer> colors = new ArrayList<>();
        boolean badlands = biome.is(BiomeTags.IS_BADLANDS), mountain = biome.is(BiomeTags.IS_MOUNTAIN), hill = biome.is(BiomeTags.IS_HILL);
        boolean snowy = biome.value().getBaseTemperature() < 0.15F;
        if (biome.is(Biomes.BADLANDS)) colors.add(BLACK);
        if (mountain || hill) colors.add(BROWN);
        if (biome.is(Biomes.WINDSWEPT_FOREST) || biome.is(Biomes.WINDSWEPT_HILLS)) colors.add(GRAY);
        if (badlands) colors.add(CHESTNUT);
        if (biome.is(Biomes.SAVANNA_PLATEAU)) colors.add(CREAMY);
        if (snowy && biome.is(BiomeTags.IS_FOREST)) colors.add(DARK_BROWN);
        if (snowy && mountain) colors.add(WHITE);
        return colors.isEmpty() ? random.nextInt(WHITE) : colors.get(random.nextInt(colors.size()));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setVariant(colorOf(level.getBiome(this.blockPosition()), this.random));
        return data;
    }

    // ---------------------------------------------------------------- comida e ordens

    private void fed(ItemEntity food) {
        this.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 1.0F);
        this.animate(MowzAnim.HIPPOGRYPH_EAT);
        this.heal(4.0F);
        this.feedings++;
        if (this.isTame() || this.feedings <= 3 || this.feedings <= 7 && this.random.nextInt(3) != 0 || !(food.getOwner() instanceof Player player)) return;
        this.tame(player);
        this.command(SIT);
        if (this.level() instanceof ServerLevel level) this.hearts(level, 7);
    }

    @Override
    public int armorTier(ItemStack stack) {
        return stack.is(IceItems.IRON_HIPPOGRYPH_ARMOR) ? 1 : stack.is(IceItems.GOLDEN_HIPPOGRYPH_ARMOR) ? 2 : stack.is(IceItems.DIAMOND_HIPPOGRYPH_ARMOR) ? 3 : 0;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!this.isOwnedBy(player)) return super.mobInteract(player, hand);
        boolean breeds = stack.is(IceTags.BREED_HIPPOGRYPH) && this.age() == 0 && !this.isInLove(), stick = stack.is(Items.STICK);
        boolean dodo = stack.is(Items.GLISTERING_MELON_SLICE) && this.getVariant() != DODO, heals = stack.is(ItemTags.MEAT) && this.getHealth() < this.getMaxHealth();
        boolean mounts = stack.isEmpty() && (player.isShiftKeyDown() || this.isSaddled() && !this.isBaby() && !player.isPassenger());
        if (!breeds && !stick && !dodo && !heals && !mounts) return super.mobInteract(player, hand);
        if (!(this.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (breeds) {
            this.munch(player, stack, 0.0F);
            this.fallInLove(level);
        } else if (stick && player.isShiftKeyDown()) {
            this.markHome(player);
        } else if (stick) {
            this.command(this.petMode() == SIT ? WANDER : SIT);
            this.tell(player, this.petMode() == SIT ? "hippogryph.sit" : "hippogryph.stand");
        } else if (dodo) {
            this.setVariant(DODO);
            stack.consume(1, player);
            this.playSound(SoundEvents.ZOMBIE_INFECT, 1.0F, 1.0F);
            this.cloud(level, ParticleTypes.ENCHANT, 20);
        } else if (heals) {
            this.munch(player, stack, 5.0F);
        } else if (player.isShiftKeyDown()) {
            this.openPack(player);
        } else {
            player.startRiding(this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void bear(ServerLevel level, IceMount partner) {
        int variant = (this.random.nextBoolean() ? this : partner).getVariant();
        level.addFreshEntity(new ItemEntity(level, this.getX(), this.getY(), this.getZ(), IceItems.hippogryphEgg(variant)));
    }

    @Override
    public void heedFlute(Player player) {
        if (!this.isOwnedBy(player) || !this.aloft()) return;
        this.settle();
    }

    // ---------------------------------------------------------------- voo

    private boolean aloft() {
        return this.isFlying() || this.isHovering();
    }

    private void settle() {
        this.setFlying(false);
        this.setHovering(false);
        this.flyTicks = this.hoverTicks = 0;
    }

    private void takeOff() {
        this.setHovering(true);
        this.flyTicks = this.hoverTicks = 0;
    }

    /** Já voou bastante; só pousa por vontade própria sem ninguém em cima. */
    private boolean wantsToLand() {
        return (this.flyTicks > 200 || this.flyTicks > 40 && this.lean(Lean.FLY) == 0.0F) && !this.isVehicle();
    }

    /** No ar, anda por ar; no chão, por terra. */
    private void fledge(boolean winged) {
        if (this.winged == winged) return;
        this.winged = winged;
        this.navigation.stop();
        this.moveControl = winged ? new FlyingMoveControl<>(this, 10, true) : new MoveControl<>(this);
        this.navigation = winged ? new FlyingPathNavigation(this, this.level()) : new GroundPathNavigation(this, this.level());
        this.navigation.setCanFloat(true);
        this.soar.setInterval(winged ? 10 : 120);
        if (!winged) {
            this.setNoGravity(false);
            this.setYya(0.0F);
        }
    }

    @Override
    protected void tickBody() {
        this.overAir = this.isOverAir();
        this.airborne = this.overAir ? this.airborne + 1 : 0;
        this.leans.toward(Lean.SIT, this.isInSittingPose() && !this.aloft(), 0.5F, 20.0F);
        this.leans.toward(Lean.HOVER, this.isHovering(), 0.5F, 20.0F);
        this.leans.toward(Lean.FLY, this.isFlying() || this.isHovering() && this.airborne > 10, 0.5F, 20.0F);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        Player rider = this.rider();
        LivingEntity target = this.getTarget();
        if (this.random.nextInt(900) == 0) this.heal(1.0F);
        if (target != null && !this.canMove()) this.setTarget(target = null);
        if (!this.canMove()) this.navigation.stop();
        if (target != null && !this.overAir && this.navigation.isDone() && target.getY() - 3.0 > this.getY() && this.random.nextInt(15) == 0 && !this.aloft()) this.takeOff();

        boolean flying = this.isFlying() || this.isHovering() && this.airborne > 10;
        this.fledge(flying);
        if (this.aloft() && this.tickCount % 20 == 0 && this.overAir) this.playSound(SoundEvents.PHANTOM_FLAP, 2.0F, 0.6F + this.random.nextFloat() * 0.6F * this.getVoicePitch());
        if (this.aloft() && !this.wantsToLand() && rider == null) {
            double lift = this.isInWater() ? 0.16 : 0.08;
            if (this.isHovering()) lift += 0.08;
            // sozinho ele não passa de certa altura do chão; o original subia sem parar
            if (this.getY() - level.getHeight(Heightmap.Types.MOTION_BLOCKING, this.getBlockX(), this.getBlockZ()) > CEILING || this.getDeltaMovement().y > 0.3) lift = 0.0;
            this.setDeltaMovement(this.getDeltaMovement().add(0.0, lift, 0.0));
        }
        if (this.onGround() && this.wantsToLand() && this.aloft()) this.settle();
        if (this.isHovering()) {
            this.hoverTicks++;
            if (this.wantsToLand()) {
                this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.05, 0.0));
            } else if (this.hoverTicks > 40 && rider == null) {
                this.settle();
                if (!this.isBaby()) this.setFlying(true);
            }
        }
        if (this.onGround()) this.flyTicks = 0;
        if (this.isFlying()) {
            this.flyTicks++;
            if (this.wantsToLand()) this.settle();
        }
        if (this.aloft() && this.isOrderedToSit()) this.settle();
        if (this.getY() < level.getMinY() - 1.0 || rider == null && !this.isVehicle() && !this.isBaby() && !this.aloft() && !this.overAir && this.canMove() && this.random.nextInt(1200) == 0) this.takeOff();
        if (rider != null) this.carry(level, rider);
        else this.climb = 0;
    }

    /** Com o dono em cima: segurar o pulo decola, andar voa, parar paira; e a tecla de golpe morde ou arranha quem ele mira. */
    private void carry(ServerLevel level, Player rider) {
        if (this.rising() && !this.aloft()) this.climb += 2;
        if (this.climb > 0) this.climb--;
        if (this.climb > 10 && !this.aloft()) {
            this.takeOff();
            this.climb = 0;
        }
        if (this.onGround() && this.aloft() && (this.pressed(KEY_DOWN) || this.hoverTicks > 20 && !this.rising() && !this.overAir)) this.settle();
        if (this.overAir) {
            boolean moving = this.pace() > 0.01;
            if (this.isFlying() && !moving) {
                this.setHovering(true);
                this.setFlying(false);
            } else if (this.isHovering() && moving) {
                this.setFlying(true);
                this.setHovering(false);
            }
        }
        if (this.pressed(KEY_STRIKE) && this.anim() != MowzAnim.HIPPOGRYPH_BITE && this.anim() != MowzAnim.HIPPOGRYPH_SCRATCH) this.lashOut();
    }

    private void lashOut() {
        this.animate(this.random.nextBoolean() ? MowzAnim.HIPPOGRYPH_SCRATCH : MowzAnim.HIPPOGRYPH_BITE);
    }

    // ---------------------------------------------------------------- golpes

    /** O encontrão só começa a bicada ou o arranhão; quem fere é o gesto. */
    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (this.anim() == MowzAnim.HIPPOGRYPH_SCRATCH || this.anim() == MowzAnim.HIPPOGRYPH_BITE) return true;
        this.lashOut();
        return false;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        if (anim != MowzAnim.HIPPOGRYPH_SCRATCH && anim != MowzAnim.HIPPOGRYPH_BITE) return;
        Player rider = this.rider();
        if (rider != null) {
            if (tick >= 10 && tick < 13) {
                LivingEntity sought = this.sought(rider, 3.0);
                if (sought != null) this.bite(level, sought, 1.0F);
            }
            return;
        }
        LivingEntity target = this.getTarget();
        if (tick != 6 || target == null || this.distanceToSqr(target) >= 8.0) return;
        this.bite(level, target, 1.0F);
        if (anim != MowzAnim.HIPPOGRYPH_SCRATCH) return;
        double push = 0.5 / Math.sqrt(0.5);
        Vec3 way = target.getDeltaMovement().add(-push, 1.0, -push).multiply(0.5, 1.0, 0.5);
        target.setDeltaMovement(target.onGround() ? way.add(0.0, 0.3, 0.0) : way);
        target.needsSync = true;
    }

    // ---------------------------------------------------------------- montado

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        move.accept(passenger, this.getX(), this.getY() + 1.05, this.getZ());
        if (passenger == this.getControllingPassenger()) this.yBodyRot = this.yHeadRot = passenger.getYRot();
    }

    @Override
    protected void tickRidden(Player rider, Vec3 input) {
        super.tickRidden(rider, input);
        this.setRot(rider.getYRot(), rider.getXRot() * 0.5F);
        this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
        if (!this.isLocalInstanceAuthoritative()) return;
        double rise = 0.0;
        if (this.aloft()) rise = this.rising() ? 0.2 : this.pressed(KEY_DOWN) ? -0.2 : 0.0;
        else if (this.rising() && !this.overAir) rise = 0.02;
        if (rise == 0.0) return;
        Vec3 way = this.getDeltaMovement();
        this.setDeltaMovement(way.x, Math.clamp(way.y + rise, -FASTEST, FASTEST), way.z);
    }

    @Override
    protected Vec3 getRiddenInput(Player rider, Vec3 input) {
        return new Vec3(rider.xxa * 0.5, 0.0, rider.zza <= 0.0F ? rider.zza * 0.25 : rider.zza);
    }

    @Override
    protected float getRiddenSpeed(Player rider) {
        return this.aloft() ? (float) this.getAttributeValue(Attributes.FLYING_SPEED) : (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.75F;
    }

    @Override
    public void travel(Vec3 input) {
        float power = this.isInWater() || this.isInLava() ? 0.02F : this.aloft() ? 0.1F : 0.0F;
        if (power == 0.0F) {
            super.travel(input);
            return;
        }
        this.moveRelative(power, input);
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(this.isInWater() ? 0.8 : this.isInLava() ? 0.5 : 0.9));
    }

    // ---------------------------------------------------------------- sons e desenho

    private void speak() {
        if (this.idle()) this.animate(MowzAnim.HIPPOGRYPH_SPEAK);
    }

    @Override
    public void playAmbientSound() {
        this.speak();
        super.playAmbientSound();
    }

    @Override
    protected void playHurtSound(DamageSource source) {
        this.speak();
        super.playHurtSound(source);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return iceSound("hippogryph_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return iceSound("hippogryph_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return iceSound("hippogryph_die");
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.air = this.airborne;
        look.blink = this.tickCount % 50 > 43;
    }
}
