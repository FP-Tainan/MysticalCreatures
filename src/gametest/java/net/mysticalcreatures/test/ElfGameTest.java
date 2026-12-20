package net.mysticalcreatures.test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.WoodElf;
import net.mysticalcreatures.item.ElfItems;

/**
 * O elfo da floresta do Rich's Races: caça monstros (menos creeper, enderman, chefes e os bichos do mod que não são
 * hostis), atira flecha com o Arco Élfico que traz na mão, vende frutas e flechas por bagas-doces e guarda as ofertas;
 * os que nascem sozinhos vêm em bando, com caras diferentes e a mesma direção de marcha. O arco dispara na hora e
 * superaquece no décimo tiro seguido.
 */
public class ElfGameTest {
    /** As flechas que erram caem longe: os elfos num lote só deles. */
    private static final String ELVES = "mysticalcreatures:elves";

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 6; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
        }
    }

    private static void clear(GameTestHelper helper) {
        for (Entity entity : helper.getLevel().getEntitiesOfClass(Entity.class, helper.getBounds().inflate(2.0), entity -> !(entity instanceof Player))) {
            entity.discard();
        }
    }

    private static WoodElf elf(GameTestHelper helper, double x, double z, EntitySpawnReason reason) {
        return (WoodElf) helper.spawn(Kind.byId("wood_elf").type(), new Vec3(x, 2, z), reason);
    }

    /** Quem o elfo caça: monstros do jogo e do mod; nunca creeper, enderman, animal, outro elfo ou bicho neutro do mod. */
    @GameTest(environment = ELVES)
    public void huntsOnlyMonsters(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(WoodElf.hunts(EntityTypes.ZOMBIE.create(level, EntitySpawnReason.LOAD)), "não caça zumbi");
        helper.assertTrue(WoodElf.hunts(EntityTypes.SPIDER.create(level, EntitySpawnReason.LOAD)), "não caça aranha");
        helper.assertTrue(WoodElf.hunts(Kind.byId("lizard").type().create(level, EntitySpawnReason.LOAD)), "não caça homem-lagarto");
        helper.assertFalse(WoodElf.hunts(EntityTypes.CREEPER.create(level, EntitySpawnReason.LOAD)), "caça creeper");
        helper.assertFalse(WoodElf.hunts(EntityTypes.ENDERMAN.create(level, EntitySpawnReason.LOAD)), "caça enderman");
        helper.assertFalse(WoodElf.hunts(EntityTypes.COW.create(level, EntitySpawnReason.LOAD)), "caça vaca");
        helper.assertFalse(WoodElf.hunts(Kind.byId("wood_elf").type().create(level, EntitySpawnReason.LOAD)), "caça elfo");
        for (Kind kind : Kind.all()) {
            if (kind.temper == Kind.Temper.HOSTILE) continue;
            helper.assertFalse(WoodElf.hunts(kind.type().create(level, EntitySpawnReason.LOAD)), "caça o " + kind.id + ", que não é hostil");
        }
        helper.succeed();
    }

    /** Do ovo sai um elfo só, com o arco na mão e sem marcha; o que nasce sozinho no mundo traz o bando. */
    @GameTest(environment = ELVES)
    public void naturalElvesComeInBands(GameTestHelper helper) {
        floor(helper);
        WoodElf alone = elf(helper, 1.5, 1.5, EntitySpawnReason.SPAWN_ITEM_USE);
        helper.assertTrue(alone.getMainHandItem().is(ElfItems.ELVEN_BOW), "o elfo nasceu sem o arco");
        helper.assertTrue(alone.marchDirection() == -1, "o elfo do ovo marcha");
        alone.discard();
        WoodElf leader = elf(helper, 3.5, 3.5, EntitySpawnReason.NATURAL);
        List<WoodElf> band = helper.getLevel().getEntitiesOfClass(WoodElf.class, helper.getBounds().inflate(2.0));
        helper.assertTrue(band.size() >= 2 && band.size() <= 4, "o bando tem " + band.size() + " elfos");
        Set<Integer> faces = new HashSet<>();
        for (WoodElf elf : band) {
            faces.add(elf.getVariant());
            helper.assertTrue(elf.marchDirection() == leader.marchDirection() && leader.marchDirection() >= 0, "o bando não marcha junto");
            helper.assertTrue(elf.getMainHandItem().is(ElfItems.ELVEN_BOW), "um elfo do bando nasceu sem o arco");
        }
        helper.assertTrue(faces.size() == band.size(), "dois elfos do bando com a mesma cara");
        clear(helper);
        helper.succeed();
    }

    /** O elfo mira o monstro e atira flecha. */
    @GameTest(environment = ELVES, maxTicks = 120)
    public void shootsAMonster(GameTestHelper helper) {
        floor(helper);
        WoodElf elf = elf(helper, 1.5, 1.5, EntitySpawnReason.SPAWN_ITEM_USE);
        Spider spider = helper.spawnWithNoFreeWill(EntityTypes.SPIDER, new Vec3(5.5, 2, 5.5));
        spider.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
        spider.setHealth(100.0F);
        ServerLevel level = helper.getLevel();
        helper.succeedWhen(() -> {
            helper.assertTrue(elf.getTarget() == spider, "o elfo não mirou a aranha");
            helper.assertTrue(spider.getHealth() < 100.0F || !level.getEntitiesOfClass(Arrow.class, helper.getBounds().inflate(16.0), arrow -> arrow.getOwner() == elf).isEmpty(),
                    "o elfo não atirou");
            clear(helper);
        });
    }

    /** Conversar abre as trocas: 2 a 4 ofertas por bagas-doces, que a gravação guarda; trocar deixa o elfo ficar. */
    @GameTest(environment = ELVES)
    public void tradesForSweetBerries(GameTestHelper helper) {
        floor(helper);
        WoodElf elf = elf(helper, 3.5, 3.5, EntitySpawnReason.SPAWN_ITEM_USE);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setPos(helper.absoluteVec(new Vec3(1.5, 2, 1.5)));
            elf.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
            helper.assertTrue(player.containerMenu instanceof MerchantMenu, "as trocas não abriram");
            helper.assertTrue(elf.getTradingPlayer() == player, "o elfo não sabe com quem negocia");
            player.closeContainer();
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        int offers = elf.getOffers().size();
        helper.assertTrue(offers >= 2 && offers <= 4, "o elfo tem " + offers + " ofertas");
        for (MerchantOffer offer : elf.getOffers()) {
            helper.assertTrue(offer.getBaseCostA().is(Items.SWEET_BERRIES), "uma oferta não custa bagas-doces: " + offer.getBaseCostA());
        }
        ServerLevel level = helper.getLevel();
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        elf.saveWithoutId(output);
        Creature copy = elf.kind().type().create(level, EntitySpawnReason.LOAD);
        copy.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), output.buildResult()));
        helper.assertTrue(copy instanceof WoodElf loaded && loaded.getOffers().size() == offers
                && loaded.getOffers().getFirst().getResult().is(elf.getOffers().getFirst().getResult().getItem()), "as ofertas não ficaram gravadas");
        // o elfo da prova nasce fixo (o helper fixa tudo): a troca vai num elfo novo, fora do mundo
        WoodElf fresh = (WoodElf) elf.kind().type().create(level, EntitySpawnReason.NATURAL);
        fresh.snapTo(elf.getX(), elf.getY(), elf.getZ(), 0.0F, 0.0F);
        helper.assertFalse(fresh.isPersistenceRequired(), "o elfo nasceu fixo");
        fresh.notifyTrade(fresh.getOffers().getFirst());
        helper.assertTrue(fresh.isPersistenceRequired() && fresh.getOffers().getFirst().getUses() == 1, "a troca não contou ou o elfo não ficou");
        clear(helper);
        helper.succeed();
    }

    /** O Arco Élfico dispara sem puxar, gasta uma flecha e um de durabilidade; o décimo tiro seguido superaquece. */
    @GameTest(environment = ELVES)
    public void elvenBowFiresAndOverheats(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            player.snapTo(helper.absoluteVec(new Vec3(3.5, 2, 3.5)), 0.0F, 90.0F);
            ItemStack bow = new ItemStack(ElfItems.ELVEN_BOW);
            player.setItemInHand(InteractionHand.MAIN_HAND, bow);
            helper.assertTrue(bow.getItem().use(level, player, InteractionHand.MAIN_HAND) == InteractionResult.FAIL, "atirou sem flecha");
            player.getInventory().add(new ItemStack(Items.ARROW, 12));
            helper.assertTrue(bow.getItem().use(level, player, InteractionHand.MAIN_HAND) instanceof InteractionResult.Success, "não atirou");
            helper.assertTrue(player.getInventory().countItem(Items.ARROW) == 11 && bow.getDamageValue() == 1, "o tiro não gastou flecha e durabilidade");
            helper.assertFalse(level.getEntitiesOfClass(Arrow.class, helper.getBounds().inflate(4.0), arrow -> arrow.getOwner() == player).isEmpty(), "a flecha não saiu");
            for (int i = 0; i < 8; i++) bow.getItem().use(level, player, InteractionHand.MAIN_HAND);
            helper.assertFalse(player.getCooldowns().isOnCooldown(bow), "superaqueceu antes do décimo tiro");
            bow.getItem().use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.getCooldowns().isOnCooldown(bow), "não superaqueceu no décimo tiro");
            // só os encantos de durabilidade: os de arco não fariam nada nele
            helper.assertTrue(bow.is(net.minecraft.tags.ItemTags.DURABILITY_ENCHANTABLE) && !bow.is(net.minecraft.tags.ItemTags.BOW_ENCHANTABLE), "o arco não aceita só os encantos de durabilidade");
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        clear(helper);
        helper.succeed();
    }
}
