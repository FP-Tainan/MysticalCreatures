package net.mysticalcreatures.entity.brood;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.small.SmallCreature;
import net.mysticalcreatures.item.BroodItems;
import org.jspecify.annotations.Nullable;

/**
 * As nove fênix do Exotic Birds. Mansas, aceitam sela sem precisar de dono e voam para onde o cavaleiro olha. O que muda de uma para a
 * outra é a plumagem: a água que fere, o fogo que não queima, o rastro que deixam e onde o ovo delas choca.
 */
public final class Phoenix extends SmallCreature {
    /** A plumagem. A ordem é a dos ovos e a das conquistas. */
    public enum Plume {
        FIRE, CLOUD, DESERT, ENDER, NETHER, SKELETON, SNOWY, TWILIGHT, WATER;

        public final String id = this.name().toLowerCase(Locale.ROOT) + "_phoenix";

        public Kind kind() {
            return Kind.byId(this.id);
        }

        static Plume of(Kind kind) {
            for (Plume plume : values()) if (plume.id.equals(kind.id)) return plume;
            throw new IllegalArgumentException(kind.id);
        }

        boolean hatesWater() {
            return this == FIRE || this == NETHER || this == ENDER;
        }

        /** Respira debaixo d'água, e leva o cavaleiro por lá. */
        boolean dives() {
            return this == CLOUD || this == SKELETON || this == WATER;
        }

        /** A plumagem que o lugar dá: a do Nether, a do End, a da neve, a do deserto, a da água, a das grutas, a das nuvens; no resto, a de fogo. */
        public static Plume at(LevelAccessor level, BlockPos pos) {
            Holder<Biome> biome = level.getBiome(pos);
            if (biome.is(BiomeTags.IS_NETHER)) return NETHER;
            if (biome.is(BiomeTags.IS_END)) return ENDER;
            boolean buried = !level.canSeeSky(pos) && pos.getY() < level.getSeaLevel() - 16;
            if (buried || biome.is(Biomes.DRIPSTONE_CAVES) || biome.is(Biomes.LUSH_CAVES) || biome.is(Biomes.DEEP_DARK)) return SKELETON;
            if (biome.value().coldEnoughToSnow(pos, level.getSeaLevel())) return SNOWY;
            if (biome.is(Biomes.DESERT) || biome.is(BiomeTags.IS_BADLANDS)) return DESERT;
            if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH)) return WATER;
            return pos.getY() > 127 ? CLOUD : FIRE;
        }

        /** A que sai do ovo comum: a do lugar, ou a do crepúsculo na noite de lua cheia, a céu aberto. */
        public static Plume hatching(ServerLevel level, BlockPos pos) {
            boolean moonlit = level.dimension() == Level.OVERWORLD && level.isDarkOutside() && level.canSeeSky(pos.above())
                    && level.environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, Vec3.atCenterOf(pos)).index() == 0;
            return moonlit ? TWILIGHT : at(level, pos);
        }
    }

    private static final float THRUST = 0.09F;
    /** Quem salta dela no ar cai devagar por tanto tempo. */
    private static final int PARACHUTE = 200;
    private int flap;

    public Phoenix(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    public Plume plume() {
        return Plume.of(this.kind());
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new Mate(this, 1.0));
        this.goalSelector.addGoal(3, new TemptGoal(this, 1.1, stack -> stack.is(BroodItems.AMBROSIA), false));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7) {
            @Override
            public boolean canUse() {
                return !Phoenix.this.isVehicle() && super.canUse();
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    public boolean isFlyingVehicle() {
        return true;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return this.plume().dives();
    }

    @Override
    public boolean dismountsUnderwater() {
        return !this.plume().dives();
    }

    @Override
    public boolean isSensitiveToWater() {
        return this.plume().hatesWater();
    }

    @Override
    public float maxUpStep() {
        return 1.0F;
    }

    @Override
    public boolean isPushable() {
        return !this.isVehicle() && super.isPushable();
    }

    // ---------------------------------------------------------------- na mão

    public void saddle(boolean on) {
        this.mark(SADDLED, on);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean client = this.level().isClientSide();
        if (stack.is(BroodItems.AMBROSIA)) {
            boolean hungry = this.getHealth() < this.getMaxHealth(), young = this.isBaby();
            if (!hungry && !young && !this.canCourt()) return InteractionResult.PASS;
            if (this.level() instanceof ServerLevel level) {
                this.munch(player, stack, 10.0F);
                if (young) this.setAge(Math.min(0, this.age() + CHILDHOOD / 10));
                else if (!hungry) this.fallInLove(level);
            }
            return InteractionResult.SUCCESS;
        }
        if (this.isBaby()) return super.mobInteract(player, hand);
        if (!this.isSaddled()) {
            if (!stack.is(Items.SADDLE)) return super.mobInteract(player, hand);
            if (!client) {
                this.saddle(true);
                this.playSound(SoundEvents.HORSE_SADDLE.value(), 0.5F, 1.0F);
                stack.consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }
        if (this.isVehicle()) return super.mobInteract(player, hand);
        if (stack.is(Items.SHEARS)) {
            if (this.level() instanceof ServerLevel level) {
                this.saddle(false);
                this.spawnAtLocation(level, new ItemStack(Items.SADDLE), 1.0F);
                this.playSound(SoundEvents.SNOW_GOLEM_SHEAR, 1.0F, 1.0F);
                stack.hurtAndBreak(1, player, hand);
            }
            return InteractionResult.SUCCESS;
        }
        if (player.isSecondaryUseActive()) return super.mobInteract(player, hand);
        if (!client) {
            player.setYRot(this.getYRot());
            player.setXRot(this.getXRot());
            player.startRiding(this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void dropEquipment(ServerLevel level) {
        super.dropEquipment(level);
        if (this.isSaddled()) this.spawnAtLocation(level, new ItemStack(Items.SADDLE));
        this.saddle(false);
    }

    // ---------------------------------------------------------------- quem monta

    /** Não tem dono: manda quem está na sela. */
    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return this.isSaddled() && this.getFirstPassenger() instanceof Player player ? player : null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.isSaddled() && !this.isBaby() && !this.isVehicle();
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        Vec3 back = Vec3.directionFromRotation(0.0F, this.yBodyRot).scale(-0.15);
        move.accept(passenger, this.getX() + back.x, this.getY() + 1.0 - passenger.getVehicleAttachmentPoint(this).y + 0.15, this.getZ() + back.z);
    }

    /** Quem salta em pleno voo não se espatifa. */
    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (this.level().isClientSide() || this.onGround() || this.isInWater() || !(passenger instanceof LivingEntity rider) || !this.isAlive()) return;
        if (this.getY() - this.ground(this.position()) > 4.0) rider.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, PARACHUTE), this);
    }

    @Override
    protected void tickRidden(Player rider, Vec3 input) {
        super.tickRidden(rider, input);
        this.setRot(rider.getYRot(), rider.getXRot() * 0.5F);
        this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
        this.resetFallDistance();
    }

    /** O pulo sobe, a tecla de descer desce; no resto, para onde o cavaleiro anda. */
    @Override
    protected Vec3 getRiddenInput(Player rider, Vec3 input) {
        double rise = this.rising() ? 0.5 : this.pressed(KEY_DOWN) ? -0.5 : 0.0;
        return new Vec3(rider.xxa * 0.5F, rise, rider.zza <= 0.0F ? rider.zza * 0.5F : rider.zza);
    }

    @Override
    protected float getRiddenSpeed(Player rider) {
        return (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    @Override
    public boolean isNoGravity() {
        return this.getControllingPassenger() != null || super.isNoGravity();
    }

    @Override
    public void travel(Vec3 input) {
        if (this.getControllingPassenger() == null || this.onGround() && input.y <= 0.0 && !this.isInWater()) {
            super.travel(input);
            return;
        }
        this.moveRelative(this.isInWater() ? THRUST * (this.plume().dives() ? 0.6F : 0.3F) : THRUST, input);
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(0.9));
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        // sozinha, plana até o chão
        Vec3 pace = this.getDeltaMovement();
        if (!this.isVehicle() && !this.onGround() && pace.y < 0.0) this.setDeltaMovement(pace.multiply(1.0, 0.6, 1.0));
        if (!this.onGround() && ++this.flap >= 14) {
            this.flap = 0;
            this.say("phoenix_flap", 0.5F, 0.9F + this.random.nextFloat() * 0.2F);
        }
        if (this.plume() == Plume.SNOWY) this.snow(level);
    }

    /** A da neve deixa neve por onde anda, como o boneco. */
    private void snow(ServerLevel level) {
        if (!this.onGround() || !level.getGameRules().get(GameRules.MOB_GRIEFING)) return;
        BlockPos at = this.blockPosition();
        BlockState snow = Blocks.SNOW.defaultBlockState();
        if (level.getBlockState(at).isAir() && snow.canSurvive(level, at) && !level.getBiome(at).is(BiomeTags.IS_NETHER)) level.setBlockAndUpdate(at, snow);
    }

    /** A água a fere; a do End ainda foge para perto. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && this.isAlive() && this.plume() == Plume.ENDER && this.isInWaterOrRain()) {
            for (int i = 0; i < 16; i++) {
                double x = this.getX() + (this.random.nextDouble() - 0.5) * 32.0, y = this.getY() + this.random.nextInt(16) - 8, z = this.getZ() + (this.random.nextDouble() - 0.5) * 32.0;
                if (!this.randomTeleport(x, y, z, true, state -> false)) continue;
                this.playSound(SoundEvents.ENDERMAN_TELEPORT, 1.0F, 1.0F);
                break;
            }
        }
        return hurt;
    }

    // ---------------------------------------------------------------- rastro, desenho e voz

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide()) return;
        for (int i = 0; i < 2; i++) this.trail(this.plume(), this.level(), this.getRandomX(0.6), this.getY() + this.random.nextDouble() * this.getBbHeight(), this.getRandomZ(0.6));
    }

    private void trail(Plume plume, Level level, double x, double y, double z) {
        ParticleOptions first = switch (plume) {
            case FIRE -> this.isInWater() ? ParticleTypes.SMOKE : ParticleTypes.FLAME;
            case CLOUD -> new DustParticleOptions(0xFFFFFF, 1.0F);
            case DESERT -> new DustParticleOptions(0xAC8554, 1.0F);
            case ENDER -> ParticleTypes.PORTAL;
            case NETHER -> this.isInWater() ? ParticleTypes.SMOKE : ParticleTypes.SOUL_FIRE_FLAME;
            case SKELETON -> ParticleTypes.SMOKE;
            case SNOWY -> ParticleTypes.SNOWFLAKE;
            case TWILIGHT -> new DustParticleOptions(0x05061A, 1.0F);
            case WATER -> this.isInWater() ? ParticleTypes.BUBBLE : new DustParticleOptions(0x639BFF, 1.0F);
        };
        ParticleOptions second = switch (plume) {
            case FIRE, NETHER -> ParticleTypes.SMOKE;
            case DESERT -> ParticleTypes.CRIT;
            case ENDER -> ParticleTypes.WITCH;
            case SKELETON -> ParticleTypes.ASH;
            case TWILIGHT -> ParticleTypes.END_ROD;
            default -> null;
        };
        if (this.random.nextInt(this.isVehicle() ? 2 : 4) == 0) level.addParticle(first, x, y, z, 0.0, 0.0, 0.0);
        if (second != null && this.random.nextInt(12) == 0) level.addParticle(second, x, y, z, 0.0, 0.0, 0.0);
    }

    /** As partículas do ovo de cada uma, num ponto do mundo. */
    public static ParticleOptions spark(@Nullable Plume plume) {
        return plume == null ? ParticleTypes.FLAME : switch (plume) {
            case FIRE -> ParticleTypes.FLAME;
            case CLOUD -> ParticleTypes.CLOUD;
            case DESERT -> ParticleTypes.CRIT;
            case ENDER -> ParticleTypes.PORTAL;
            case NETHER -> ParticleTypes.SOUL_FIRE_FLAME;
            case SKELETON -> ParticleTypes.SMOKE;
            case SNOWY -> ParticleTypes.SNOWFLAKE;
            case TWILIGHT -> ParticleTypes.WITCH;
            case WATER -> ParticleTypes.SPLASH;
        };
    }

    @Override
    protected String pose() {
        return "idle";
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.flying = !this.onGround();
        look.pitch = this.isVehicle() ? Math.clamp(this.getViewXRot(partialTick), -30.0F, 30.0F) : 0.0F;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return MysticalCreatures.sound("small.phoenix_call");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return MysticalCreatures.sound("small.phoenix_flame");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return MysticalCreatures.sound("small.phoenix_flame");
    }

    @Override
    public int getAmbientSoundInterval() {
        return 300;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Saddled", this.isSaddled());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.saddle(input.getBooleanOr("Saddled", false));
    }
}
