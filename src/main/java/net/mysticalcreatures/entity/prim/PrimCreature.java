package net.mysticalcreatures.entity.prim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** A base das criaturas do Primitive Mobs 1.2.3: a fábrica das espécies, onde cada uma nasce e as ajudas que elas dividem. */
public abstract class PrimCreature extends Creature {
    protected PrimCreature(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    /** A classe de cada espécie. */
    public static EntityType.EntityFactory<Creature> factory(Kind.Prim species) {
        return switch (species) {
            case TROLLAGER -> Trollager::new;
            case GOBLIN -> PrimGoblin::new;
            case HARPY -> Harpy::new;
            case BRAIN_SLIME -> BrainSlime::new;
            case TREASURE_SLIME -> TreasureSlime::new;
            case FLAME_SPEWER -> FlameSpewer::new;
            case HAUNTED_TOOL -> HauntedTool::new;
            case TOME -> BewitchedTome::new;
            case LILY_LURKER -> LilyLurker::new;
            case MIMIC -> ChestMimic::new;
            case JUGGERNAUT -> BlazingJuggernaut::new;
            case VOID_EYE -> VoidEye::new;
            case MOTHER_SPIDER -> MotherSpider::new;
            case BABY_SPIDER -> BabySpider::new;
            case ROCKET_CREEPER -> RocketCreeper::new;
            case FESTIVE_CREEPER -> FestiveCreeper::new;
            case SUPPORT_CREEPER -> SupportCreeper::new;
            case SKELETON_WARRIOR -> SkeletonWarrior::new;
            case LOST_MINER -> LostMiner::new;
            case MERCHANT -> TravelingMerchant::new;
            case SHEEPMAN -> Sheepman::new;
            case FILCH_LIZARD -> FilchLizard::new;
            case GROVE_SPRITE -> GroveSprite::new;
            case NONE -> throw new IllegalArgumentException("sem espécie");
        };
    }

    /** O que cada espécie exige do lugar além da regra de luz, só para nascer sozinha no mundo. */
    public static boolean mayBeBorn(Kind kind, EntityType<Creature> type, ServerLevelAccessor level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return switch (kind.prim) {
            case BRAIN_SLIME, FILCH_LIZARD -> below.is(BlockTags.SAND);
            // a céu aberto e acima de y 40, só um em cada cinco; e ele precisa caber
            case TROLLAGER -> (pos.getY() <= 40 || !level.canSeeSky(pos) || level.getRandom().nextInt(5) == 0) && level.noCollision(type.getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5));
            // nas minas abandonadas nasce em qualquer altura; fora delas, só bem fundo
            case GOBLIN -> pos.getY() < 30 || inside(level, pos, StructureTags.MINESHAFT);
            case TOME -> pos.getY() < 45 && inside(level, pos, STRONGHOLD) || pos.getY() < 40 && level.getRandom().nextInt(2) == 0;
            case LILY_LURKER -> pos.getY() > 45;
            case GROVE_SPRITE -> below.is(Blocks.GRASS_BLOCK);
            case HARPY -> below.is(Blocks.GRASS_BLOCK) || below.is(BlockTags.BASE_STONE_OVERWORLD) || below.is(BlockTags.DIRT) || below.is(BlockTags.SNOW);
            case MERCHANT -> below.is(Blocks.GRASS_BLOCK) || below.is(BlockTags.DIRT) || below.is(BlockTags.BASE_STONE_OVERWORLD) || below.is(BlockTags.SAND) || below.is(BlockTags.SNOW);
            // com o dragão vivo, o End é só dele
            case VOID_EYE -> level.getLevel().dimension() != Level.END || level.getEntitiesOfClass(EnderDragon.class, new AABB(pos).inflate(160.0)).isEmpty();
            default -> true;
        };
    }

    private static final TagKey<Structure> STRONGHOLD = StructureTags.EYE_OF_ENDER_LOCATED;

    private static boolean inside(ServerLevelAccessor level, BlockPos pos, TagKey<Structure> structure) {
        return level instanceof ServerLevel server && server.structureManager().getStructureWithPieceAt(pos, structure) != null;
    }

    // ---------------------------------------------------------------- ajudas

    /** Um som do Primitive Mobs. */
    protected static @Nullable SoundEvent primSound(String event) {
        return MysticalCreatures.sound("prim." + event);
    }

    protected final void cry(@Nullable SoundEvent sound, float volume, float pitch) {
        if (sound != null) this.playSound(sound, volume, pitch);
    }

    /** Partículas em volta do corpo, mandadas pelo servidor. */
    protected final void puff(ParticleOptions particle, int count) {
        if (this.level() instanceof ServerLevel level) {
            level.sendParticles(particle, this.getX(), this.getY(0.6), this.getZ(), count, this.getBbWidth() * 0.6, this.getBbHeight() * 0.4, this.getBbWidth() * 0.6, 0.02);
        }
    }

    protected static boolean huntable(@Nullable LivingEntity target) {
        return target != null && target.isAlive() && !(target instanceof Player player && (player.isCreative() || player.isSpectator()));
    }

    /** Uma coisa sorteada numa tabela do próprio mod ({@code spawn/haunted_tool}). */
    protected final ItemStack lucky(ServerLevel level, String table) {
        LootTable loot = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id(table)));
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, this.position()).withParameter(LootContextParams.THIS_ENTITY, this).create(LootContextParamSets.GIFT);
        for (ItemStack stack : loot.getRandomItems(params)) if (!stack.isEmpty()) return stack;
        return ItemStack.EMPTY;
    }

    /** Joga daqui até o alvo pela conta do original: a distância dividida por 18 e meio bloco por tick para cima. */
    protected static Vec3 lob(Vec3 from, Entity target) {
        return new Vec3((target.getX() - from.x) / 18.0, (target.getY() - from.y) / 18.0 + 0.5, (target.getZ() - from.z) / 18.0);
    }

    protected final void base(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double value) {
        net.minecraft.world.entity.ai.attributes.AttributeInstance instance = this.getAttribute(attribute);
        if (instance != null && instance.getBaseValue() != value) instance.setBaseValue(value);
    }

    /** O que o desenho precisa saber além do comum; cada criatura completa. */
    public void look(PrimLook look, float partialTick) {
        look.reset();
    }
}
