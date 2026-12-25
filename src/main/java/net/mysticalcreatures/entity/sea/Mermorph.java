package net.mysticalcreatures.entity.sea;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.SeaItems;

/**
 * O povo do mar. Cada um tem um ofício e troca o que faz pelo que quer, uma coisa de cada vez, até o estoque acabar; bater num
 * deles, ou quebrar o que é deles na vila, põe todos os de perto contra quem fez isso. O Coração do Mar leva um aldeão para a
 * água e o traz de volta.
 */
public final class Mermorph extends SeaCreature {
    public enum Job {
        FISHER, FARMER, SMITH, MASON, COLLECTOR, HUNTER;

        public final String id = this.name().toLowerCase(Locale.ROOT);
        final TagKey<Item> wants = TagKey.create(Registries.ITEM, MysticalCreatures.id("mermorph_wants_" + this.id));
    }

    /** De que água ele é; muda a pele. */
    public enum Water { WARM, TEMPERATE, COLD }

    private static final TagKey<Item> TREASURES = TagKey.create(Registries.ITEM, MysticalCreatures.id("mermorph_treasures"));
    private static final TagKey<Block> BELONGINGS = TagKey.create(Registries.BLOCK, MysticalCreatures.id("mermorph_belongings"));
    /** Cada troca pesa um minuto, e ele só aguenta dezesseis minutos de peso. */
    private static final int TRADE = 1200, STOCK = 16 * TRADE;
    private static final int GRUDGE = 6000, BREATH = 100;
    private static final double KIN = 24.0, VILLAGE = 24.0;
    /** O que cada profissão de aldeão vira na água, e de volta. */
    private static final Map<Job, List<ResourceKey<VillagerProfession>>> TRADES = new EnumMap<>(Map.of(Job.FISHER, List.of(VillagerProfession.FISHERMAN), Job.FARMER, List.of(VillagerProfession.FARMER, VillagerProfession.SHEPHERD, VillagerProfession.BUTCHER),
            Job.SMITH, List.of(VillagerProfession.TOOLSMITH, VillagerProfession.ARMORER, VillagerProfession.WEAPONSMITH), Job.MASON, List.of(VillagerProfession.MASON), Job.COLLECTOR, List.of(VillagerProfession.CARTOGRAPHER, VillagerProfession.LIBRARIAN, VillagerProfession.CLERIC),
            Job.HUNTER, List.of(VillagerProfession.FLETCHER, VillagerProfession.LEATHERWORKER)));
    private int spent;
    private ItemStack paid = ItemStack.EMPTY;
    private @Nullable Player client;

    public Mermorph(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    static void register() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (!(entity instanceof Villager villager) || villager.isBaby() || !stack.is(Items.HEART_OF_THE_SEA) || player.isSpectator()) return InteractionResult.PASS;
            if (level instanceof ServerLevel server && toTheSea(server, villager)) stack.consume(1, player);
            return InteractionResult.SUCCESS;
        });
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (!(level instanceof ServerLevel server) || player.isCreative() || !state.is(BELONGINGS)) return;
            // só vale para quem mora ali: o mermorfo errante não liga para o prismarinho dos outros
            boolean seen = false;
            for (Mermorph villager : server.getEntitiesOfClass(Mermorph.class, new AABB(pos).inflate(KIN), other -> other.isAlive() && other.livesNear(pos))) seen = true;
            if (seen) player.addEffect(new MobEffectInstance(SeaEffects.TIDE_WRATH, GRUDGE));
        });
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new Hunt(1.4, 20));
        this.goalSelector.addGoal(2, new TemptGoal(this, 1.0, stack -> stack.is(SeaItems.SEA_PEARL), false));
        this.goalSelector.addGoal(3, new GoHome());
        this.goalSelector.addGoal(4, new RandomSwimmingGoal(this, 0.6, 60));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, (other, level) -> huntable(other) && other.hasEffect(SeaEffects.TIDE_WRATH)));
    }

    @Override
    protected boolean driesOut() {
        return false;
    }

    @Override
    protected boolean flops() {
        return false;
    }

    // ---------------------------------------------------------------- quem ele é

    public Job job() {
        return Job.values()[Math.floorMod(this.getVariant(), Job.values().length)];
    }

    public Water water() {
        return Water.values()[Math.floorMod(this.getVariant() / Job.values().length, Water.values().length)];
    }

    public void settle(Water water, Job job) {
        this.setVariant(water.ordinal() * Job.values().length + job.ordinal());
    }

    public static Water waterAt(Holder<Biome> biome) {
        float warmth = biome.value().getBaseTemperature();
        String name = biome.unwrapKey().map(key -> key.identifier().getPath()).orElse("");
        return name.contains("warm") || warmth > 1.0F ? Water.WARM : name.contains("cold") || name.contains("frozen") || warmth < 0.3F ? Water.COLD : Water.TEMPERATE;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.settle(waterAt(level.getBiome(this.blockPosition())), Job.values()[this.random.nextInt(Job.values().length)]);
        return data;
    }

    private boolean livesNear(BlockPos pos) {
        Vec3 home = this.markedHome();
        return home != null && home.distanceToSqr(Vec3.atCenterOf(pos)) < VILLAGE * VILLAGE;
    }

    /** O da vila fica; o errante some como os peixes. */
    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return this.markedHome() == null && !this.hasCustomName() && super.removeWhenFarAway(distSqr);
    }

    // ---------------------------------------------------------------- trocas

    private void tell(Player player, String line) {
        player.sendOverlayMessage(Component.translatable("message.mysticalcreatures.mermorph." + line));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || !this.isAlive()) return InteractionResult.PASS;
        if (!(this.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (!this.idle()) return InteractionResult.CONSUME;
        if (this.getTarget() == player || player.hasEffect(SeaEffects.TIDE_WRATH)) {
            this.tell(player, "angry");
            return InteractionResult.CONSUME;
        }
        if (stack.is(Items.HEART_OF_THE_SEA)) {
            if (this.toTheLand(level)) stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }
        this.face(player, 360.0F);
        if (!stack.is(this.job().wants)) {
            this.tell(player, "wants." + this.job().id);
            this.animate(MowzAnim.MERMORPH_NO);
        } else if (this.spent + TRADE > STOCK) {
            this.tell(player, "empty");
            this.animate(MowzAnim.MERMORPH_NO);
        } else {
            this.paid = stack.copyWithCount(1);
            this.client = player;
            this.spent += TRADE;
            stack.consume(1, player);
            this.animate(MowzAnim.MERMORPH_TRADE);
            this.playSound(SoundEvents.DOLPHIN_PLAY, 0.7F, 1.3F);
        }
        return InteractionResult.SUCCESS;
    }

    /** Examina o que recebeu e entrega o que faz; por um troféu, abre o cofre. */
    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        super.onAnim(level, anim, tick);
        if (anim != MowzAnim.MERMORPH_TRADE || tick != 22 || this.paid.isEmpty()) return;
        String table = this.paid.is(TREASURES) ? "treasure" : this.job().id;
        this.paid = ItemStack.EMPTY;
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, this).create(LootContextParamSets.PIGLIN_BARTER);
        ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("gameplay/mermorph_" + table));
        for (ItemStack goods : level.getServer().reloadableRegistries().getLootTable(key).getRandomItems(params)) {
            if (this.client != null && this.client.isAlive() && this.client.distanceToSqr(this) < 64.0) this.client.getInventory().placeItemBackInInventory(goods, net.minecraft.util.Prediction.SERVER_ONLY);
            else this.spawnAtLocation(level, goods);
        }
        this.client = null;
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY(0.7), this.getZ(), 6, 0.4, 0.4, 0.4, 0.0);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.spent > 0) this.spent--;
    }

    // ---------------------------------------------------------------- briga

    @Override
    protected MowzAnim biteAnim() {
        return MowzAnim.MERMORPH_ATTACK;
    }

    @Override
    protected int biteTick() {
        return 6;
    }

    @Override
    protected double biteReach() {
        return 0.9;
    }

    /** O golpe tira o fôlego de quem respira ar. */
    @Override
    protected boolean landBite(ServerLevel level, LivingEntity target) {
        if (!super.landBite(level, target)) return false;
        if (target.isUnderWater()) target.setAirSupply(Math.max(0, target.getAirSupply() - BREATH));
        return true;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && source.getEntity() instanceof Player player && !player.isCreative()) player.addEffect(new MobEffectInstance(SeaEffects.TIDE_WRATH, GRUDGE), this);
        return hurt;
    }

    // ---------------------------------------------------------------- entre a terra e o mar

    private static void sparkle(ServerLevel level, LivingEntity at) {
        level.sendParticles(ParticleTypes.NAUTILUS, at.getX(), at.getY(0.5), at.getZ(), 60, 0.5, 0.8, 0.5, 0.4);
        level.playSound(null, at.getX(), at.getY(), at.getZ(), SoundEvents.CONDUIT_ACTIVATE, at.getSoundSource(), 1.0F, 1.2F);
    }

    /** O aldeão vira mermorfo, com o ofício mais parecido com o dele. */
    static boolean toTheSea(ServerLevel level, Villager villager) {
        if (!(Kind.byId("mermorph").type().create(level, EntitySpawnReason.CONVERSION) instanceof Mermorph mermorph)) return false;
        mermorph.snapTo(villager.getX(), villager.getY(), villager.getZ(), villager.getYRot(), 0.0F);
        Job job = Job.values()[level.getRandom().nextInt(Job.values().length)];
        for (Map.Entry<Job, List<ResourceKey<VillagerProfession>>> entry : TRADES.entrySet()) for (ResourceKey<VillagerProfession> work : entry.getValue()) if (villager.getVillagerData().profession().is(work)) job = entry.getKey();
        mermorph.settle(waterAt(level.getBiome(villager.blockPosition())), job);
        mermorph.setHome(villager.position());
        if (villager.hasCustomName()) mermorph.setCustomName(villager.getCustomName());
        mermorph.setPersistenceRequired();
        for (MemoryModuleType<GlobalPos> place : List.of(MemoryModuleType.HOME, MemoryModuleType.JOB_SITE, MemoryModuleType.POTENTIAL_JOB_SITE, MemoryModuleType.MEETING_POINT)) villager.releasePoi(place);
        villager.discard();
        level.addFreshEntity(mermorph);
        sparkle(level, mermorph);
        return true;
    }

    /** E o mermorfo vira aldeão. */
    private boolean toTheLand(ServerLevel level) {
        Villager villager = EntityTypes.VILLAGER.create(level, EntitySpawnReason.CONVERSION);
        if (villager == null) return false;
        villager.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
        villager.finalizeSpawn(level, level.getCurrentDifficultyAt(this.blockPosition()), EntitySpawnReason.CONVERSION, null);
        if (this.hasCustomName()) villager.setCustomName(this.getCustomName());
        villager.setPersistenceRequired();
        this.discard();
        level.addFreshEntity(villager);
        sparkle(level, villager);
        return true;
    }

    // ---------------------------------------------------------------- memória, desenho e voz

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Spent", this.spent);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.spent = input.getIntOr("Spent", 0);
    }

    @Override
    protected String pose() {
        return this.isInWater() ? super.pose() : "on_land";
    }

    /** O nado dele já é deitado; o corpo só acompanha a subida e a descida quando nada. */
    @Override
    protected boolean tilts() {
        return this.roles.now().equals("swim");
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.DOLPHIN_AMBIENT_WATER;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.DOLPHIN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.DOLPHIN_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 0.75F;
    }

    /** O da vila volta quando se afasta demais. */
    private final class GoHome extends net.minecraft.world.entity.ai.goal.Goal {
        GoHome() {
            this.setFlags(java.util.EnumSet.of(net.minecraft.world.entity.ai.goal.Goal.Flag.MOVE));
        }

        private boolean strayed(double far) {
            Vec3 home = Mermorph.this.markedHome();
            return home != null && Mermorph.this.isInWater() && home.distanceToSqr(Mermorph.this.position()) > far * far;
        }

        @Override
        public boolean canUse() {
            return this.strayed(18.0) && Mermorph.this.random.nextInt(reducedTickDelay(20)) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return this.strayed(6.0) && !Mermorph.this.navigation.isDone();
        }

        @Override
        public void start() {
            Vec3 home = Mermorph.this.home();
            Mermorph.this.navigation.moveTo(home.x, home.y, home.z, 1.0);
        }
    }
}
