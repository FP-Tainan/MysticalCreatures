package net.mysticalcreatures.test;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.BeastBall;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.Goblins;
import net.mysticalcreatures.entity.PackMenu;

/**
 * A fatia 8: goblin não fere goblin (nem com flecha) e larga o jogador criativo; o grupo acorda quando um apanha; o
 * caçador atira, o cavaleiro golpeia e segura de frente com o escudo, que o machado quebra; o xamã cura e enfeitiça; o
 * engenheiro joga bombas; a engenheira monta até dois grobôs, que explodem do lado do alvo e vivem 10 segundos; de
 * noite dormem em casa; o das cavernas foge de qualquer um; o andarilho troca a moeda por um prêmio e o ferreiro recusa
 * estranhos; o glitteron se doma com carne, senta, junta o que acha e grava o bolso; o gordo leva qualquer um, abre os
 * 54 espaços e solta tudo na morte.
 */
public class GoblinsGameTest {
    /** Um lote só para os goblins: as bombas e flechas que erram o alvo não caem nas provas das outras fatias. */
    private static final String GOBLINS = "mysticalcreatures:goblins";
    /** As provas que acordam o grupo (até 15 blocos) num lote à parte, para não trocar o alvo dos goblins vizinhos. */
    private static final String WAKE = "mysticalcreatures:goblins_wake";
    /** A noite vale para o mundo todo: a prova do sono roda sozinha. */
    private static final String NIGHT = "mysticalcreatures:goblins_night";
    /** O glitteron domado vai atrás de item a até 12 blocos: a prova dele roda sozinha, para não pegar o das outras. */
    private static final String ITEMS = "mysticalcreatures:goblins_items";

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 6; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
    }

    private static Creature spawn(GameTestHelper helper, String id, double x, double z) {
        return helper.spawn(Kind.byId(id).type(), new Vec3(x, 2, z));
    }

    private static Creature still(GameTestHelper helper, String id, double x, double z) {
        return helper.spawnWithNoFreeWill(Kind.byId(id).type(), new Vec3(x, 2, z));
    }

    /** O alvo: um porco parado com 100 de vida, para as bombas e flechas das provas vizinhas não o matarem. */
    private static Pig pig(GameTestHelper helper, double x, double z) {
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(x, 2, z));
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
        pig.setHealth(100.0F);
        return pig;
    }

    private static Player player(GameTestHelper helper, GameType mode, double x, double z) {
        Player player = helper.makeMockPlayer(mode);
        player.setPos(helper.absoluteVec(new Vec3(x, 2, z)));
        return player;
    }

    private static AABB area(GameTestHelper helper) {
        return new AABB(Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)), Vec3.atCenterOf(helper.absolutePos(new BlockPos(6, 5, 6)))).inflate(1.5);
    }

    /**
     * Some com tudo o que a prova criou e passa. O servidor de provas não limpa a área entre lotes: sem isto, o
     * engenheiro seguiria jogando bombas, o caçador atirando, a engenheira montando grobôs e o glitteron recolhendo itens
     * ao lado das provas seguintes.
     */
    private static void finish(GameTestHelper helper) {
        for (Entity entity : helper.getLevel().getEntitiesOfClass(Entity.class, helper.getBounds().inflate(2.0), entity -> !(entity instanceof Player))) {
            entity.discard();
        }
        helper.succeed();
    }

    /** Como o {@code succeedWhen} do helper, mas limpando a área ao passar. */
    private static void succeedWhen(GameTestHelper helper, Runnable check) {
        helper.succeedWhen(() -> {
            check.run();
            for (Entity entity : helper.getLevel().getEntitiesOfClass(Entity.class, helper.getBounds().inflate(2.0), entity -> !(entity instanceof Player))) {
                entity.discard();
            }
        });
    }

    private static boolean hurt(net.minecraft.world.entity.LivingEntity target) {
        return target.getHealth() < target.getMaxHealth();
    }

    // ---------------------------------------------------------------- facção

    /** Nem golpe nem flecha de goblin ferem goblin (o das cavernas também conta); o porco apanha; o criativo é largado. */
    @GameTest(environment = GOBLINS)
    public void goblinsSpareGoblins(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Creature hunter = still(helper, "goblin", 1.5, 1.5);
        Creature knight = still(helper, "goblin_knight", 4.5, 4.5);
        Creature cave = still(helper, "cave_goblin", 1.5, 4.5);
        Pig pig = pig(helper, 4.5, 1.5);
        helper.assertFalse(knight.hurtServer(level, level.damageSources().mobAttack(hunter), 4.0F), "golpe de goblin feriu goblin");
        Arrow arrow = new Arrow(level, hunter.getX(), hunter.getEyeY(), hunter.getZ(), new ItemStack(Items.ARROW), null);
        arrow.setOwner(hunter);
        helper.assertFalse(knight.hurtServer(level, level.damageSources().arrow(arrow, hunter), 4.0F), "flecha de goblin feriu goblin");
        helper.assertFalse(cave.hurtServer(level, level.damageSources().mobAttack(knight), 4.0F), "o goblin das cavernas apanhou de goblin");
        helper.assertTrue(!hurt(knight) && !hurt(cave), "goblin perdeu vida para goblin");
        helper.assertTrue(pig.hurtServer(level, level.damageSources().mobAttack(hunter), 2.0F), "goblin não fere porco");
        knight.setTarget(player(helper, GameType.CREATIVE, 3.5, 3.5));
        helper.assertTrue(knight.getTarget() == null, "goblin mirou o criativo");
        finish(helper);
    }

    /** O jogador que fere um goblin acorda e atrai os vizinhos a até 5 blocos; outro bicho, todos a até 15. */
    @GameTest(environment = WAKE)
    public void hurtWakesTheGroup(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Creature runt = still(helper, "goblin_runt", 3.5, 3.5);
        Creature knight = still(helper, "goblin_knight", 5.5, 3.5);
        Creature engineer = still(helper, "goblin_engineer", 1.5, 5.5);
        for (Creature goblin : List.of(runt, knight, engineer)) goblin.setShiftKeyDown(true);
        Player player = player(helper, GameType.SURVIVAL, 3.5, 0.5);
        runt.hurtServer(level, level.damageSources().playerAttack(player), 1.0F);
        helper.assertTrue(knight.getTarget() == player && !knight.isShiftKeyDown(), "o vizinho não acordou contra o jogador");
        Pig pig = pig(helper, 0.5, 0.5);
        knight.hurtServer(level, level.damageSources().mobAttack(pig), 1.0F);
        helper.assertTrue(engineer.getTarget() == pig && !engineer.isShiftKeyDown(), "o grupo não foi atrás do bicho");
        finish(helper);
    }

    // ---------------------------------------------------------------- combate

    /** O caçador atira flechas. */
    @GameTest(environment = GOBLINS, maxTicks = 200)
    public void hunterShootsArrows(GameTestHelper helper) {
        floor(helper);
        Creature hunter = spawn(helper, "goblin", 1.5, 1.5);
        Pig pig = pig(helper, 5.5, 5.5);
        hunter.setTarget(pig);
        succeedWhen(helper, () -> helper.assertTrue(pig.getLastHurtByMob() == hunter || !helper.getLevel().getEntitiesOfClass(Arrow.class, area(helper), arrow -> arrow.getOwner() == hunter).isEmpty(),
                "o caçador não atirou (alvo " + hunter.getTarget() + ")"));
    }

    /** O cavaleiro golpeia de perto com 6 de dano. */
    @GameTest(environment = GOBLINS, maxTicks = 120)
    public void knightStrikesInMelee(GameTestHelper helper) {
        floor(helper);
        Creature knight = spawn(helper, "goblin_knight", 2.5, 3.5);
        Pig pig = pig(helper, 4.0, 3.5);
        knight.setTarget(pig);
        succeedWhen(helper, () -> helper.assertTrue(pig.getLastHurtByMob() == knight && pig.getHealth() <= pig.getMaxHealth() - 6.0F, "o cavaleiro não golpeou (vida do porco " + pig.getHealth() + ")"));
    }

    /** Com o escudo erguido, o golpe de frente não passa; o machado quebra o escudo e o golpe seguinte passa; de costas passa. */
    @GameTest(environment = WAKE)
    public void shieldBlocksFromTheFront(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Creature knight = still(helper, "goblin_knight", 2.5, 2.5);
        Creature other = still(helper, "goblin_champion", 5.5, 2.5);
        for (Creature guard : List.of(knight, other)) {
            guard.setYRot(0.0F);
            guard.setYHeadRot(0.0F);
            guard.setYBodyRot(0.0F);
            guard.setAction(Creature.Action.BLOCK);
            guard.goblinState().elapsed = 10;
        }
        Player front = player(helper, GameType.SURVIVAL, 2.5, 5.5);
        helper.assertFalse(knight.hurtServer(level, level.damageSources().playerAttack(front), 4.0F), "o escudo não segurou de frente");
        front.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        helper.assertFalse(knight.hurtServer(level, level.damageSources().playerAttack(front), 4.0F), "o machado passou pelo escudo");
        helper.assertTrue(knight.goblinState().shieldDisabledUntil > level.getGameTime(), "o machado não quebrou o escudo");
        helper.assertFalse(hurt(knight), "o escudo deixou passar dano");
        front.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.assertTrue(knight.hurtServer(level, level.damageSources().playerAttack(front), 4.0F) && hurt(knight), "o escudo quebrado ainda segurou");
        Player behind = player(helper, GameType.SURVIVAL, 5.5, 0.5);
        helper.assertTrue(other.hurtServer(level, level.damageSources().playerAttack(behind), 4.0F) && hurt(other), "o escudo segurou de costas");
        finish(helper);
    }

    /** O xamã cura 8 no goblin ferido. */
    @GameTest(environment = GOBLINS, maxTicks = 120)
    public void shamanHealsGoblins(GameTestHelper helper) {
        floor(helper);
        spawn(helper, "goblin_shaman", 1.5, 3.5);
        Creature knight = still(helper, "goblin_knight", 4.5, 3.5);
        knight.setHealth(knight.getMaxHealth() - 10.0F);
        float wounded = knight.getHealth();
        succeedWhen(helper, () -> helper.assertTrue(knight.getHealth() >= wounded + 7.99F, "o xamã não curou (vida " + knight.getHealth() + ")"));
    }

    /** O feitiço do xamã põe fogo ou veneno no alvo. */
    @GameTest(environment = GOBLINS, maxTicks = 200)
    public void shamanCastsSpells(GameTestHelper helper) {
        floor(helper);
        Creature shaman = spawn(helper, "goblin_shaman", 1.5, 1.5);
        Pig pig = pig(helper, 5.5, 5.5);
        shaman.setTarget(pig);
        succeedWhen(helper, () -> helper.assertTrue(hurt(pig) || pig.isOnFire() || pig.hasEffect(MobEffects.POISON), "o feitiço não pegou"));
    }

    /** O engenheiro joga bomba (comum, de fogo ou de gás). */
    @GameTest(environment = GOBLINS, maxTicks = 200)
    public void engineerThrowsBombs(GameTestHelper helper) {
        floor(helper);
        Creature engineer = spawn(helper, "goblin_engineer", 1.5, 1.5);
        Pig pig = pig(helper, 5.5, 5.5);
        engineer.setTarget(pig);
        succeedWhen(helper, () -> helper.assertTrue(hurt(pig) || pig.isOnFire() || pig.hasEffect(MobEffects.BLINDNESS)
                || !helper.getLevel().getEntitiesOfClass(BeastBall.class, area(helper), bomb -> bomb.getOwner() == engineer).isEmpty(), "o engenheiro não jogou bomba"));
    }

    private static List<Creature> robotsOf(GameTestHelper helper, Creature engineeress) {
        return helper.getLevel().getEntitiesOfClass(Creature.class, area(helper).inflate(4.0),
                robot -> robot.kind().goblin == Kind.Goblin.GROBOT && engineeress.getUUID().equals(robot.goblinState().engineer));
    }

    /**
     * A engenheira monta um grobô na frente dela, contra o alvo. Parada e com o alvo a mais de 7 blocos, para não recuar
     * para fora do piso, onde não há chão firme para o grobô.
     */
    @GameTest(environment = GOBLINS, maxTicks = 160)
    public void engineeressBuildsGrobot(GameTestHelper helper) {
        floor(helper);
        Creature engineeress = spawn(helper, "goblin_engineeress", 0.5, 0.5);
        engineeress.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        Pig pig = pig(helper, 6.5, 6.5);
        engineeress.setTarget(pig);
        succeedWhen(helper, () -> {
            List<Creature> robots = robotsOf(helper, engineeress);
            helper.assertTrue(!robots.isEmpty(), "a engenheira não montou grobô (alvo " + engineeress.getTarget() + ", ação " + engineeress.action() + ", agindo " + engineeress.goblinState().acting + ", grobôs " + helper.getLevel().getEntitiesOfClass(Creature.class, area(helper).inflate(8.0), robot -> robot.kind().goblin == Kind.Goblin.GROBOT).size() + ", porco vivo " + pig.isAlive() + " com " + pig.getHealth() + ")");
            helper.assertTrue(robots.size() <= 2, "mais de dois grobôs");
        });
    }

    /** Com dois grobôs dela de pé, a engenheira não monta o terceiro. */
    @GameTest(environment = GOBLINS, maxTicks = 160)
    public void engineeressStopsAtTwo(GameTestHelper helper) {
        floor(helper);
        Creature engineeress = spawn(helper, "goblin_engineeress", 1.5, 1.5);
        for (double z : new double[]{4.5, 5.5}) still(helper, "grobot", 0.5, z).goblinState().engineer = engineeress.getUUID();
        Pig pig = pig(helper, 5.5, 5.5);
        engineeress.setTarget(pig);
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(robotsOf(helper, engineeress).size() == 2, "a engenheira passou de dois grobôs: " + robotsOf(helper, engineeress).size());
            finish(helper);
        });
    }

    /** O grobô colado no alvo acende o pavio e explode: 3 de dano (sem dono) e some. */
    @GameTest(environment = GOBLINS, maxTicks = 120)
    public void grobotExplodesNextToTarget(GameTestHelper helper) {
        floor(helper);
        Creature robot = spawn(helper, "grobot", 2.5, 3.5);
        Pig pig = pig(helper, 3.6, 3.5);
        robot.setTarget(pig);
        succeedWhen(helper, () -> helper.assertTrue(robot.isRemoved() && pig.getHealth() <= pig.getMaxHealth() - 3.0F,
                "o grobô não explodiu (removido " + robot.isRemoved() + ", vida do porco " + pig.getHealth() + ")"));
    }

    /** Sem alvo, o grobô anda reto e perde 0,005 de vida por tick (10 segundos de vida). */
    @GameTest(environment = GOBLINS, maxTicks = 60)
    public void grobotRunsDown(GameTestHelper helper) {
        floor(helper);
        Creature robot = spawn(helper, "grobot", 3.5, 3.5);
        Vec3 start = robot.position();
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(robot.getHealth() <= robot.getMaxHealth() - 0.15F, "o grobô não perdeu vida: " + robot.getHealth());
            helper.assertTrue(robot.position().distanceTo(start) > 1.0, "o grobô não andou");
            finish(helper);
        });
    }

    /** De noite, sem alvo, o goblin dorme (agachado) onde nasceu; de dia levanta. */
    @GameTest(environment = NIGHT, maxTicks = 40)
    public void goblinsSleepAtNight(GameTestHelper helper) {
        floor(helper);
        helper.setTime(18000);
        Creature knight = spawn(helper, "goblin_knight", 3.5, 3.5);
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(knight.isShiftKeyDown(), "o goblin não dormiu de noite");
            helper.setTime(1000);
        });
        helper.runAfterDelay(14, () -> {
            helper.assertFalse(knight.isShiftKeyDown(), "o goblin não acordou de dia");
            finish(helper);
        });
    }

    /** O goblin das cavernas foge de qualquer bicho. */
    @GameTest(environment = GOBLINS, maxTicks = 120)
    public void caveGoblinFlees(GameTestHelper helper) {
        floor(helper);
        Creature cave = spawn(helper, "cave_goblin", 4.0, 4.0);
        Pig pig = pig(helper, 5.5, 5.5);
        double start = cave.distanceTo(pig);
        succeedWhen(helper, () -> helper.assertTrue(cave.distanceTo(pig) > start + 1.5, "o goblin das cavernas não fugiu"));
    }

    // ---------------------------------------------------------------- interação

    /** A moeda é gasta (com recarga), o andarilho conta o ouro e, 75 ticks depois, cai um prêmio. */
    @GameTest(environment = GOBLINS, maxTicks = 140)
    public void wandererTradesCoins(GameTestHelper helper) {
        floor(helper);
        Creature wanderer = still(helper, "goblin_wanderer", 3.5, 3.5);
        Player player = player(helper, GameType.SURVIVAL, 1.5, 1.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.mysticalcreatures.item.GoblinItems.GOBLIN_COIN, 2));
        InteractionResult result = wanderer.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(result.consumesAction(), "a troca não aceitou a moeda");
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "a moeda não foi gasta");
        helper.assertTrue(wanderer.action() == Creature.Action.GOLD && wanderer.hasEffect(MobEffects.SLOWNESS), "o andarilho não parou para contar");
        wanderer.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "gastou moeda na recarga");
        helper.runAfterDelay(60, () -> helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, area(helper), item -> item.getItem().is(Goblins.PRIZES)).isEmpty(),
                "o prêmio caiu cedo"));
        succeedWhen(helper, () -> helper.assertFalse(helper.getLevel().getEntitiesOfClass(ItemEntity.class, area(helper), item -> item.getItem().is(Goblins.PRIZES)).isEmpty(),
                "não caiu prêmio"));
    }

    /** O ferreiro recusa quem não está disfarçado. */
    @GameTest(environment = GOBLINS)
    public void blacksmithRefusesStrangers(GameTestHelper helper) {
        floor(helper);
        Creature smith = still(helper, "goblin_blacksmith", 3.5, 3.5);
        Player player = player(helper, GameType.SURVIVAL, 1.5, 1.5);
        helper.assertTrue(smith.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO).consumesAction(), "o ferreiro não respondeu");
        finish(helper);
    }

    /** A carne doma 1 vez em 3 (gasta sempre); o dono agachado manda sentar e levantar; a carne cura o domado ferido. */
    @GameTest(environment = GOBLINS)
    public void glitteronTamedWithMeat(GameTestHelper helper) {
        floor(helper);
        Creature glitteron = still(helper, "glitteron", 3.5, 3.5);
        Player player = player(helper, GameType.SURVIVAL, 1.5, 1.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.mysticalcreatures.item.GoblinItems.GOBLIN_MEAT, 64));
        int tries = 0;
        while (!glitteron.isTame() && tries < 60) {
            glitteron.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
            tries++;
        }
        helper.assertTrue(glitteron.isTame() && glitteron.isOwnedBy(player), "a carne não domou em 60 tentativas");
        helper.assertTrue(player.getMainHandItem().getCount() == 64 - tries, "a carne não foi gasta a cada tentativa");
        helper.assertTrue(glitteron.isPersistenceRequired(), "o domado pode sumir");
        glitteron.setHealth(2.0F);
        glitteron.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(glitteron.getHealth() == 8.0F, "a carne não curou 6: " + glitteron.getHealth());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        glitteron.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(glitteron.goblinState().sitting && glitteron.isShiftKeyDown(), "agachado não mandou sentar");
        glitteron.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(!glitteron.goblinState().sitting && !glitteron.isShiftKeyDown(), "agachado de novo não mandou seguir");
        finish(helper);
    }

    /** O glitteron domado vai buscar o item no chão e guarda no bolso. */
    @GameTest(environment = ITEMS, maxTicks = 160)
    public void glitteronCollectsItems(GameTestHelper helper) {
        floor(helper);
        Creature glitteron = spawn(helper, "glitteron", 1.5, 1.5);
        glitteron.tame(player(helper, GameType.SURVIVAL, 0.5, 0.5));
        ItemEntity drop = new ItemEntity(helper.getLevel(), helper.absoluteVec(new Vec3(5.5, 2, 5.5)).x, helper.absoluteVec(new Vec3(5.5, 2, 5.5)).y,
                helper.absoluteVec(new Vec3(5.5, 2, 5.5)).z, new ItemStack(Items.DIAMOND, 3));
        helper.getLevel().addFreshEntity(drop);
        succeedWhen(helper, () -> {
            ItemStack stored = Goblins.inventory(glitteron).getItem(1);
            helper.assertTrue(stored.is(Items.DIAMOND) && stored.getCount() == 3 && drop.isRemoved(), "o glitteron não guardou o diamante (" + stored + ")");
        });
    }

    /** O bolso, o sentar e a casa voltam do disco. */
    @GameTest(environment = GOBLINS)
    public void packSittingAndHomeAreSaved(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Creature glitteron = spawn(helper, "glitteron", 3.5, 3.5);
        glitteron.tame(player(helper, GameType.SURVIVAL, 1.5, 1.5));
        Goblins.inventory(glitteron).setItem(1, new ItemStack(Items.DIAMOND, 5));
        glitteron.goblinState().sitting = true;
        glitteron.setShiftKeyDown(true);
        Creature copy = reload(level, glitteron);
        helper.assertTrue(Goblins.inventory(copy).getItem(1).is(Items.DIAMOND) && Goblins.inventory(copy).getItem(1).getCount() == 5, "o bolso não voltou");
        helper.assertTrue(copy.goblinState().sitting && copy.isShiftKeyDown(), "o sentar não voltou");
        // nascido com finalizeSpawn, já sabe onde é a casa
        Creature knight = helper.spawn(Kind.byId("goblin_knight").type(), new Vec3(1.5, 2, 5.5), EntitySpawnReason.COMMAND);
        helper.assertTrue(knight.goblinState().hasHome, "nasceu sem casa");
        Creature knightCopy = reload(level, knight);
        helper.assertTrue(knightCopy.goblinState().hasHome && knightCopy.goblinState().homeX == knight.goblinState().homeX
                && knightCopy.goblinState().homeZ == knight.goblinState().homeZ, "a casa não voltou");
        finish(helper);
    }

    private static Creature reload(ServerLevel level, Creature creature) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        creature.saveWithoutId(output);
        CompoundTag tag = output.buildResult();
        Creature copy = creature.kind().type().create(level, EntitySpawnReason.LOAD);
        copy.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        return copy;
    }

    /** O dono de pé abre o bolso do glitteron: o que ele juntou só sai, e só a armadura entra. */
    @GameTest(environment = GOBLINS)
    public void glitteronPackMenu(GameTestHelper helper) {
        floor(helper);
        Creature glitteron = spawn(helper, "glitteron", 3.5, 3.5);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setPos(helper.absoluteVec(new Vec3(1.5, 2, 1.5)));
            glitteron.tame(player);
            Goblins.inventory(glitteron).setItem(1, new ItemStack(Items.DIAMOND, 4));
            glitteron.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
            helper.assertTrue(player.containerMenu instanceof PackMenu menu && menu.isGlitteron(), "o bolso do glitteron não abriu");
            PackMenu menu = (PackMenu) player.containerMenu;
            helper.assertTrue(menu.slots.size() == 2 + 36, "o bolso não tem 2 espaços: " + menu.slots.size());
            helper.assertFalse(menu.getSlot(0).mayPlace(new ItemStack(Items.DIAMOND)), "dá para pôr no espaço do que ele juntou");
            helper.assertFalse(menu.getSlot(1).mayPlace(new ItemStack(Items.DIAMOND)), "a armadura aceita qualquer coisa");
            menu.quickMoveStack(player, 0);
            helper.assertTrue(Goblins.inventory(glitteron).getItem(1).isEmpty() && player.getInventory().countItem(Items.DIAMOND) == 4, "o atalho não tirou o que ele juntou");
            player.closeContainer();
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        finish(helper);
    }

    /** Qualquer um monta o gordo de pé e abre os 54 espaços agachado; o que ele leva cai na morte. */
    @GameTest(environment = GOBLINS, maxTicks = 60)
    public void chubbyCarriesAnyone(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Creature chubby = spawn(helper, "chubby_glitteron", 3.5, 3.5);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setPos(helper.absoluteVec(new Vec3(1.5, 2, 1.5)));
            chubby.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
            helper.assertTrue(player.getVehicle() == chubby && chubby.getControllingPassenger() == player, "não montou (veículo " + player.getVehicle() + ")");
            player.stopRiding();
            player.setShiftKeyDown(true);
            chubby.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
            helper.assertTrue(player.containerMenu instanceof PackMenu menu && !menu.isGlitteron() && menu.slots.size() == 54 + 36, "os 54 espaços não abriram");
            player.closeContainer();
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        Goblins.inventory(chubby).setItem(10, new ItemStack(Items.EMERALD, 7));
        chubby.kill(level);
        succeedWhen(helper, () -> helper.assertFalse(level.getEntitiesOfClass(ItemEntity.class, area(helper), item -> item.getItem().is(Items.EMERALD) && item.getItem().getCount() == 7).isEmpty(),
                "o bolso não caiu na morte"));
    }
}
