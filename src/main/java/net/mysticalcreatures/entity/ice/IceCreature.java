package net.mysticalcreatures.entity.ice;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import org.jspecify.annotations.Nullable;

/**
 * As criaturas do Ice and Fire (fatias 21 a 23). O corpo animado é o mesmo das do Mowzie's Mobs: uma animação por vez, contada em
 * ticks dos dois lados; por cima dele vão os {@link Leans progressos} das poses, que este mod usa para sentar, pairar e voar.
 */
public abstract class IceCreature extends MowzieCreature {
    protected final Leans leans = new Leans();

    protected IceCreature(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    /** A classe de cada espécie. */
    public static EntityType.EntityFactory<Creature> factory(Kind.Ice species) {
        return switch (species) {
            case HIPPOGRYPH -> Hippogryph::new;
            case AMPHITHERE -> Amphithere::new;
            case HIPPOCAMPUS -> Hippocampus::new;
            case FIRE_DRAGON, ICE_DRAGON, LIGHTNING_DRAGON -> Dragon::new;
            case TROLL -> Troll::new;
            case GHOST -> Ghost::new;
            case PIXIE -> Pixie::new;
            case COCKATRICE -> Cockatrice::new;
            case GORGON -> Gorgon::new;
            case SIREN -> Siren::new;
            case STYMPHALIAN_BIRD -> StymphalianBird::new;
            case CYCLOPS -> Cyclops::new;
            case DEATH_WORM -> DeathWorm::new;
            case SEA_SERPENT -> SeaSerpent::new;
            case HYDRA -> Hydra::new;
            case DREAD_THRALL -> DreadThrall::new;
            case DREAD_GHOUL -> DreadGhoul::new;
            case DREAD_BEAST -> DreadBeast::new;
            case DREAD_SCUTTLER -> DreadScuttler::new;
            case DREAD_KNIGHT -> DreadKnight::new;
            case DREAD_LICH -> DreadLich::new;
            case DREAD_QUEEN -> DreadQueen::new;
            case MYRMEX_WORKER -> MyrmexWorker::new;
            case MYRMEX_SOLDIER -> MyrmexSoldier::new;
            case MYRMEX_SENTINEL -> MyrmexSentinel::new;
            case MYRMEX_ROYAL -> MyrmexRoyal::new;
            case MYRMEX_QUEEN -> MyrmexQueen::new;
            case MYRMEX_SWARMER -> MyrmexSwarmer::new;
            case ATROXIIA -> net.mysticalcreatures.entity.saint.Atroxiia::new;
            case CINDERVANE -> net.mysticalcreatures.entity.saint.Cindervane::new;
            case IGNIVORUS -> net.mysticalcreatures.entity.saint.Ignivorus::new;
            case NULLJAW -> net.mysticalcreatures.entity.saint.Nulljaw::new;
            case RAEVYX -> net.mysticalcreatures.entity.saint.Raevyx::new;
            case STEGONAUT -> net.mysticalcreatures.entity.saint.Stegonaut::new;
            case VARASUCHUS -> net.mysticalcreatures.entity.saint.Varasuchus::new;
            case VOLITANS -> net.mysticalcreatures.entity.saint.Volitans::new;
            case IVY -> net.mysticalcreatures.entity.saint.Ivy::new;
            case MOOP -> net.mysticalcreatures.entity.saint.Moop::new;
            case MOSSBACK -> net.mysticalcreatures.entity.saint.Mossback::new;
            case COLOSSOTEUS -> net.mysticalcreatures.entity.sea.Colossoteus::new;
            case GRAN_MAJA -> net.mysticalcreatures.entity.sea.GranMaja::new;
            case ALPHA_REAVERFISH -> net.mysticalcreatures.entity.sea.AlphaReaverfish::new;
            case REAVERFISH -> net.mysticalcreatures.entity.sea.Reaverfish::new;
            case BATHOTRAP -> net.mysticalcreatures.entity.sea.Bathotrap::new;
            case CNIDARIA -> net.mysticalcreatures.entity.sea.Cnidaria::new;
            case MAKA_MAKA -> net.mysticalcreatures.entity.sea.MakaMaka::new;
            case MEGASTAR -> net.mysticalcreatures.entity.sea.Megastar::new;
            case OCTUS -> net.mysticalcreatures.entity.sea.Octus::new;
            case RIFFHEAD -> net.mysticalcreatures.entity.sea.Riffhead::new;
            case SEA_PHANTOM -> net.mysticalcreatures.entity.sea.SeaPhantom::new;
            case SEA_SLUDGE -> net.mysticalcreatures.entity.sea.SeaSludge::new;
            case VERTEBRAT -> net.mysticalcreatures.entity.sea.Vertebrat::new;
            case ZAPFIN -> net.mysticalcreatures.entity.sea.Zapfin::new;
            case OCEAN_DRAGON -> net.mysticalcreatures.entity.sea.OceanDragon::new;
            case MERMORPH -> net.mysticalcreatures.entity.sea.Mermorph::new;
            case BONE_SERPENT -> net.mysticalcreatures.entity.alex.BoneSerpent::new;
            case FARSEER -> net.mysticalcreatures.entity.alex.Farseer::new;
            case LAVIATHAN -> net.mysticalcreatures.entity.alex.Laviathan::new;
            case VOID_WORM -> net.mysticalcreatures.entity.alex.VoidWorm::new;
            case WARPED_MOSCO -> net.mysticalcreatures.entity.alex.WarpedMosco::new;
            case CRIMSON_MOSQUITO -> net.mysticalcreatures.entity.alex.CrimsonMosquito::new;
            case SOUL_VULTURE -> net.mysticalcreatures.entity.alex.SoulVulture::new;
            case STRADDLER -> net.mysticalcreatures.entity.alex.Straddler::new;
            case STRADPOLE -> net.mysticalcreatures.entity.alex.Stradpole::new;
            case ENDERIOPHAGE -> net.mysticalcreatures.entity.alex.Enderiophage::new;
            case ENDERGRADE -> net.mysticalcreatures.entity.alex.Endergrade::new;
            case COSMAW -> net.mysticalcreatures.entity.alex.Cosmaw::new;
            case MIMICUBE -> net.mysticalcreatures.entity.alex.Mimicube::new;
            case WARPED_TOAD -> net.mysticalcreatures.entity.alex.WarpedToad::new;
            case SPECTRE -> net.mysticalcreatures.entity.alex.Spectre::new;
            case MURMUR -> net.mysticalcreatures.entity.alex.Murmur::new;
            case UNDERMINER -> net.mysticalcreatures.entity.alex.Underminer::new;
            case SKREECHER -> net.mysticalcreatures.entity.alex.Skreecher::new;
            case MUNGUS -> net.mysticalcreatures.entity.alex.Mungus::new;
            case COSMIC_COD -> net.mysticalcreatures.entity.alex.CosmicCod::new;
            case BUNFUNGUS -> net.mysticalcreatures.entity.alex.Bunfungus::new;
            case CENTIPEDE -> net.mysticalcreatures.entity.alex.Centipede::new;
            case DROPBEAR -> net.mysticalcreatures.entity.alex.DropBear::new;
            case FLUTTER -> net.mysticalcreatures.entity.alex.Flutter::new;
            case FROSTSTALKER -> net.mysticalcreatures.entity.alex.Froststalker::new;
            case GUSTER -> net.mysticalcreatures.entity.alex.Guster::new;
            case ROCKY_ROLLER -> net.mysticalcreatures.entity.alex.RockyRoller::new;
            case SEA_BEAR -> net.mysticalcreatures.entity.alex.SeaBear::new;
            case SKELEWAG -> net.mysticalcreatures.entity.alex.Skelewag::new;
            case SUNBIRD -> net.mysticalcreatures.entity.alex.Sunbird::new;
            case TUSKLIN -> net.mysticalcreatures.entity.alex.Tusklin::new;
            case END_WHALE -> net.mysticalcreatures.entity.small.EndWhale::new;
            case CACTEM -> net.mysticalcreatures.entity.small.Cactem::new;
            case CINDERSHELL -> net.mysticalcreatures.entity.small.Cindershell::new;
            case LILYTAD -> net.mysticalcreatures.entity.small.Lilytad::new;
            case MINIPAD -> net.mysticalcreatures.entity.small.Minipad::new;
            case SPORELING -> net.mysticalcreatures.entity.small.Sporeling::new;
            case GLACIER_YETI -> net.mysticalcreatures.entity.small.GlacierYeti::new;
            case RIBBIT -> net.mysticalcreatures.entity.small.Ribbit::new;
            case SNUFFLE -> net.mysticalcreatures.entity.small.Snuffle::new;
            case MEADOW_PIXIE -> net.mysticalcreatures.entity.small.MeadowPixie::new;
            case BEE_GUARD -> net.mysticalcreatures.entity.small.BeeGuard::new;
            case TAMED_BEE -> net.mysticalcreatures.entity.small.TamedBee::new;
            case FIRE_PHOENIX, CLOUD_PHOENIX, DESERT_PHOENIX, ENDER_PHOENIX, NETHER_PHOENIX, SKELETON_PHOENIX, SNOWY_PHOENIX, TWILIGHT_PHOENIX, WATER_PHOENIX -> net.mysticalcreatures.entity.brood.Phoenix::new;
            case CAVERN_SPIDER -> net.mysticalcreatures.entity.brood.CavernSpider::new;
            case DESERT_SPIDER -> net.mysticalcreatures.entity.brood.DesertSpider::new;
            case ICE_SPIDER -> net.mysticalcreatures.entity.brood.IceSpider::new;
            case JUNGLE_SPIDER -> net.mysticalcreatures.entity.brood.JungleSpider::new;
            case MUSHROOM_SPIDER -> net.mysticalcreatures.entity.brood.MushroomSpider::new;
            case SPIDER_CRAB -> net.mysticalcreatures.entity.brood.SpiderCrab::new;
            case SCULK_SPIDER -> net.mysticalcreatures.entity.brood.SculkSpider::new;
            case TAIGA_SPIDER -> net.mysticalcreatures.entity.brood.TaigaSpider::new;
            case BIRCH_SPIDER -> net.mysticalcreatures.entity.brood.BirchSpider::new;
            case SAVANNA_SPIDER -> net.mysticalcreatures.entity.brood.SavannaSpider::new;
            case SWAMP_SPIDER -> net.mysticalcreatures.entity.brood.SwampSpider::new;
            case REALISTIC_SPIDER -> net.mysticalcreatures.entity.brood.RealisticSpider::new;
            case BADLANDS_ENDERMAN, CRIMSON_FOREST_ENDERMAN, DARK_OAK_ENDERMAN, ICE_SPIKES_ENDERMAN, NETHER_WASTES_ENDERMAN, SAVANNA_ENDERMAN, SNOWY_ENDERMAN, SWAMP_ENDERMAN, WARPED_FOREST_ENDERMAN,
                    WINDSWEPT_HILLS_ENDERMAN -> net.mysticalcreatures.entity.rift.RiftEnderman::new;
            case CAVE_ENDERMAN -> net.mysticalcreatures.entity.rift.CaveEnderman::new;
            case CORAL_ENDERMAN -> net.mysticalcreatures.entity.rift.CoralEnderman::new;
            case DESERT_ENDERMAN, END_ENDERMAN, SOULSAND_VALLEY_ENDERMAN -> net.mysticalcreatures.entity.rift.HauntedEnderman::new;
            case END_ISLANDS_ENDERMAN -> net.mysticalcreatures.entity.rift.EndIslandsEnderman::new;
            case FLOWER_FIELDS_ENDERMAN, MUSHROOM_FIELDS_ENDERMAN -> net.mysticalcreatures.entity.rift.MeekEnderman::new;
            case PET_ENDERMAN, HAMMERHEAD_PET_ENDERMAN, AXOLOTL_PET_ENDERMAN -> net.mysticalcreatures.entity.rift.PetEnderman::new;
            case SCARAB -> net.mysticalcreatures.entity.rift.Scarab::new;
            case SPIRIT -> net.mysticalcreatures.entity.rift.Spirit::new;
            default -> throw new IllegalArgumentException("sem espécie");
        };
    }

    /** O que cada espécie exige do lugar além da regra de luz, só para nascer sozinha no mundo. */
    public static boolean mayBeBorn(Kind kind, EntityType<Creature> type, ServerLevelAccessor level, BlockPos pos) {
        return switch (kind.ice) {
            case AMPHITHERE -> Amphithere.mayBeBorn(level, pos);
            case TROLL -> Troll.mayBeBorn(level, pos);
            default -> {
                if (kind.ice.isSea()) yield net.mysticalcreatures.entity.sea.SeaCreature.mayBeBorn(kind, level, pos);
                if (kind.ice.isSmall()) yield net.mysticalcreatures.entity.small.SmallCreature.mayBeBorn(kind, level, pos);
                if (kind.ice.isBrood()) yield net.mysticalcreatures.entity.brood.WebSpider.mayBeBorn(kind, level, pos);
                if (kind.ice.isRift()) yield net.mysticalcreatures.entity.rift.RiftEnderman.mayBeBorn(kind, level, pos);
                yield !kind.ice.isAlex() || net.mysticalcreatures.entity.alex.AlexCreature.mayBeBorn(kind, level, pos);
            }
        };
    }

    public final float lean(Lean lean) {
        return this.leans.get(lean);
    }

    /** O olhar que petrifica faz dela uma estátua. */
    public boolean turnsToStone() {
        return true;
    }

    /** A pose da estátua, para as que têm uma. */
    protected void petrify() {
        this.leans.set(Lean.STONE, 20.0F);
    }

    /** O tick dos progressos e do que mais existe dos dois lados, com a IA ligada ou não. */
    protected abstract void tickBody();

    @Override
    public void tick() {
        super.tick();
        if (this.isRemoved()) return;
        this.leans.begin();
        this.tickBody();
    }

    /** O que o desenho precisa saber além da animação; cada criatura completa. */
    public void look(IceLook look, float partialTick) {
        look.reset();
        this.leans.copyTo(look.leans, partialTick);
        look.variant = this.getVariant();
        look.baby = this.isBaby();
        look.onGround = this.onGround();
        look.inWater = this.isInWater();
    }

    protected static @Nullable SoundEvent iceSound(String event) {
        return MysticalCreatures.sound("ice." + event);
    }

    protected final void cry(String event, float volume, float pitch) {
        SoundEvent sound = iceSound(event);
        if (sound != null) this.playSound(sound, volume, pitch);
    }

    /** Não há bloco logo abaixo dos pés. */
    protected final boolean isOverAir() {
        return this.level().isEmptyBlock(BlockPos.containing(this.getX(), this.getBoundingBox().minY - 1.0, this.getZ()));
    }

    /** O domado não morde aldeão, golem, jogador nem o bicho de estimação dos outros. */
    protected static boolean fairGame(Entity entity) {
        if (entity instanceof AbstractVillager || entity instanceof AbstractGolem || entity instanceof Player) return false;
        if (entity instanceof TamableAnimal pet) return !pet.isTame();
        return !(entity instanceof Creature pet) || !pet.isTame();
    }

    /** Se este animal, ou aldeão, foge dela ao vê-la. */
    boolean scares(net.minecraft.world.entity.PathfinderMob other) {
        return false;
    }

    /** O golpe seco das mordidas: a força inteira, arredondada para baixo como no original. */
    protected final boolean bite(ServerLevel level, LivingEntity target, float share) {
        boolean hit = target.hurtServer(level, this.damageSources().mobAttack(this), (int) (this.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * share));
        if (hit) this.setLastHurtMob(target);
        return hit;
    }

    /** Derruba o que não aguenta a passagem dela, se as criaturas puderem mexer no mundo. */
    protected final void clear(ServerLevel level, AABB box, Predicate<BlockState> weak) {
        if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) return;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && weak.test(state) && !state.getShape(level, pos).isEmpty()) level.destroyBlock(pos, true, this);
        }
    }

    /** Embica conforme sobe ou desce no salto, e se endireita quando ele acaba. */
    protected final void tilt() {
        Vec3 way = this.getDeltaMovement();
        if (way.y * way.y < 0.1 && this.getXRot() != 0.0F) this.setXRot(this.getXRot() * 0.2F);
        else if (way.lengthSqr() > 1.0E-6) this.setXRot((float) (Math.signum(-way.y) * Math.acos(Math.min(1.0, way.horizontalDistance() / way.length())) * Mth.RAD_TO_DEG));
    }

    /** Quem o cavaleiro tem na mira a até {@code reach} blocos: a caixa de cada um conta com mais dois de folga. */
    protected final @Nullable LivingEntity sought(Player rider, double reach) {
        return Gaze.aimed(rider, reach, 2.0, other -> other != this && !this.isAlliedTo(other) && other.getRootVehicle() != this);
    }
}
