package net.mysticalcreatures.test;

import java.util.UUID;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.LizardBolt;
import net.mysticalcreatures.entity.Lizards;
import net.mysticalcreatures.item.LizardItems;

/**
 * Os homens-lagarto do tral: a cabeça de lagarto engana todos menos o bruto, até o jogador bater num deles; a
 * mulher-lagarto vende a espada envenenada a quem está disfarçado, cura os parentes e choca filhotes; o engenheiro
 * atira o projétil da escopeta; o bruto perde o elmo na metade da vida e bate com a maça depois de levantá-la; a
 * espada envenena com Veneno II.
 */
public class LizardsGameTest {
    /** Os lagartos caçam jogador, aldeão e golem a até 32 blocos (o bruto, 48): num lote só deles. */
    private static final String LIZARDS = "mysticalcreatures:lizards";
    /** A prova do disfarce tem um jogador de verdade no mundo por 3 s: sozinha, para nenhum outro lagarto vê-lo. */
    private static final String DISGUISE = "mysticalcreatures:lizards_disguise";

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 6; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
    }

    private static Creature spawn(GameTestHelper helper, String id, double x, double z) {
        return helper.spawn(Kind.byId(id).type(), new Vec3(x, 2, z));
    }

    /** O alvo: um porco parado com 100 de vida. */
    private static Pig pig(GameTestHelper helper, double x, double z) {
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(x, 2, z));
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
        pig.setHealth(100.0F);
        return pig;
    }

    private static void clear(GameTestHelper helper) {
        for (Entity entity : helper.getLevel().getEntitiesOfClass(Entity.class, helper.getBounds().inflate(2.0), entity -> !(entity instanceof Player))) {
            entity.discard();
        }
    }

    private static void succeedWhen(GameTestHelper helper, Runnable check) {
        helper.succeedWhen(() -> {
            check.run();
            clear(helper);
        });
    }

    /**
     * Um jogador de verdade no mundo, no sobrevivência: o do helper diz que está sempre no criativo, e os monstros não o
     * veem como alvo. Mesma montagem do {@code makeMockServerPlayerInLevel}, sem essa troca do modo.
     */
    private static ServerPlayer survivalPlayer(GameTestHelper helper) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-mock-player"), false);
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public GameType gameMode() {
                return GameType.SURVIVAL;
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        // entra no modo padrão do servidor de provas (criativo, invulnerável): troca de verdade
        player.setGameMode(GameType.SURVIVAL);
        Guests.welcome(helper, player);
        return player;
    }

    /** Com a cabeça de lagarto o jogador passa por amigo; bater num lagarto acaba com o disfarce por 60 s. */
    @GameTest(environment = LIZARDS)
    public void headFoolsUntilYouHitOne(GameTestHelper helper) {
        floor(helper);
        Lizards.forgetGrudges();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertFalse(Lizards.fooledBy(player), "sem a cabeça o jogador engana");
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(LizardItems.LIZARD_HEAD));
        helper.assertTrue(Lizards.fooledBy(player), "a cabeça de lagarto não engana");
        Creature lizard = spawn(helper, "lizard", 3.5, 3.5);
        lizard.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1.0F);
        helper.assertFalse(Lizards.fooledBy(player), "o disfarce resistiu a um golpe num lagarto");
        Lizards.forgetGrudges();
        clear(helper);
        helper.succeed();
    }

    /** O jogador disfarçado fica em paz com o lagarto comum, mas o bruto ataca mesmo assim. */
    @GameTest(environment = DISGUISE, maxTicks = 100)
    public void bruteSeesThroughTheDisguise(GameTestHelper helper) {
        floor(helper);
        Lizards.forgetGrudges();
        ServerPlayer player = survivalPlayer(helper);
        // Resistência V: o bruto bate sem ferir (o jogador invulnerável nem é visto como inimigo)
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, 4));
        player.setPos(helper.absoluteVec(new Vec3(3.5, 2, 2.5)));
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(LizardItems.LIZARD_HEAD));
        // no meio do chão: o bruto, largo, só vê alvo onde consegue chegar
        Creature lizard = spawn(helper, "lizard", 6.0, 1.0);
        Creature brute = spawn(helper, "lizard_brute", 3.5, 5.5);
        helper.runAfterDelay(60, () -> {
            try {
                helper.assertTrue(lizard.getTarget() != player, "o lagarto comum atacou o jogador disfarçado");
                helper.assertTrue(brute.getTarget() == player, "o bruto não atacou o jogador disfarçado (alvo " + brute.getTarget() + ")");
            } finally {
                helper.getLevel().getServer().getPlayerList().remove(player);
                clear(helper);
            }
            helper.succeed();
        });
    }

    /** A mulher-lagarto troca 40 pepitas de ouro pela espada, só com o disfarce e só com as 40. */
    @GameTest(environment = LIZARDS)
    public void womanSellsTheSword(GameTestHelper helper) {
        floor(helper);
        Lizards.forgetGrudges();
        Creature woman = spawn(helper, "lizard_woman", 3.5, 3.5);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            player.setPos(helper.absoluteVec(new Vec3(1.5, 2, 1.5)));
            player.getInventory().add(new ItemStack(Items.GOLD_NUGGET, 39));
            woman.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
            helper.assertTrue(player.getInventory().countItem(LizardItems.POISONOUS_SWORD) == 0, "vendeu a espada sem o disfarce");
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(LizardItems.LIZARD_HEAD));
            woman.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
            helper.assertTrue(player.getInventory().countItem(LizardItems.POISONOUS_SWORD) == 0 && player.getInventory().countItem(Items.GOLD_NUGGET) == 39,
                    "vendeu a espada por 39 pepitas");
            player.getInventory().add(new ItemStack(Items.GOLD_NUGGET, 1));
            woman.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
            helper.assertTrue(player.getInventory().countItem(LizardItems.POISONOUS_SWORD) == 1, "não vendeu a espada por 40 pepitas");
            helper.assertTrue(player.getInventory().countItem(Items.GOLD_NUGGET) == 0, "as pepitas não saíram: " + player.getInventory().countItem(Items.GOLD_NUGGET));
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        clear(helper);
        helper.succeed();
    }

    /** A cada 2 s a mulher-lagarto dá Regeneração aos lagartos por perto. */
    @GameTest(environment = LIZARDS, maxTicks = 80)
    public void womanHealsHerKin(GameTestHelper helper) {
        floor(helper);
        spawn(helper, "lizard_woman", 1.5, 1.5);
        Creature warrior = spawn(helper, "lizard_warrior", 5.5, 5.5);
        warrior.setHealth(50.0F);
        succeedWhen(helper, () -> helper.assertTrue(warrior.hasEffect(MobEffects.REGENERATION), "o guerreiro não ganhou Regeneração"));
    }

    /** O filhote que ela choca é um lagarto comum, guerreiro ou engenheiro, a até 2 blocos dela. */
    @GameTest(environment = LIZARDS)
    public void womanHatchesALizard(GameTestHelper helper) {
        floor(helper);
        Creature woman = spawn(helper, "lizard_woman", 3.5, 3.5);
        for (int i = 0; i < 4; i++) {
            Creature hatchling = Lizards.hatch(woman, helper.getLevel());
            helper.assertTrue(hatchling != null, "não chocou");
            Kind.Lizard kind = hatchling.kind().lizard;
            helper.assertTrue(kind == Kind.Lizard.LIZARD || kind == Kind.Lizard.WARRIOR || kind == Kind.Lizard.ENGINEER, "chocou " + hatchling.kind().id);
            helper.assertTrue(Math.abs(hatchling.getX() - woman.getX()) <= 3.0 && Math.abs(hatchling.getZ() - woman.getZ()) <= 3.0, "o filhote nasceu longe");
        }
        clear(helper);
        helper.succeed();
    }

    /** O engenheiro atira o projétil da escopeta em quem está longe. */
    @GameTest(environment = LIZARDS, maxTicks = 120)
    public void engineerShoots(GameTestHelper helper) {
        floor(helper);
        Pig pig = pig(helper, 5.5, 5.5);
        Creature engineer = spawn(helper, "lizard_engineer", 1.5, 1.5);
        engineer.setTarget(pig);
        ServerLevel level = helper.getLevel();
        succeedWhen(helper, () -> helper.assertTrue(pig.getHealth() < 100.0F
                || !level.getEntitiesOfClass(LizardBolt.class, helper.getBounds().inflate(8.0), bolt -> bolt.getOwner() == engineer).isEmpty(), "o engenheiro não atirou"));
    }

    /** O elmo do bruto cai quando a vida chega à metade. */
    @GameTest(environment = LIZARDS)
    public void bruteLosesTheHelmet(GameTestHelper helper) {
        floor(helper);
        Creature brute = spawn(helper, "lizard_brute", 3.5, 3.5);
        helper.assertFalse(brute.lizardState().helmetBroken, "o bruto nasceu sem elmo");
        brute.setHealth(brute.getMaxHealth() / 2.0F);
        succeedWhen(helper, () -> helper.assertTrue(brute.lizardState().helmetBroken, "o elmo não caiu na metade da vida"));
    }

    /** O golpe do bruto não é na hora: ele levanta a maça e acerta depois. */
    @GameTest(environment = LIZARDS, maxTicks = 60)
    public void bruteSwingsTheMace(GameTestHelper helper) {
        floor(helper);
        Creature brute = spawn(helper, "lizard_brute", 3.5, 2.5);
        Pig pig = pig(helper, 3.5, 5.0);
        helper.assertTrue(brute.doHurtTarget(helper.getLevel(), pig), "o golpe não começou");
        helper.assertTrue(brute.action() == Creature.Action.ATTACK && pig.getHealth() == 100.0F, "o golpe acertou na hora");
        succeedWhen(helper, () -> helper.assertTrue(pig.getHealth() < 100.0F, "a maça não acertou"));
    }

    /** A espada envenenada dá Veneno II; a cabeça vai na cabeça. */
    @GameTest(environment = LIZARDS)
    public void swordPoisonsAndHeadIsAHelmet(GameTestHelper helper) {
        floor(helper);
        Pig pig = pig(helper, 3.5, 3.5);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack sword = new ItemStack(LizardItems.POISONOUS_SWORD);
        sword.hurtEnemy(pig, player);
        MobEffectInstance poison = pig.getEffect(MobEffects.POISON);
        helper.assertTrue(poison != null && poison.getAmplifier() == 1, "a espada não deu Veneno II: " + poison);
        Equippable equippable = new ItemStack(LizardItems.LIZARD_HEAD).get(DataComponents.EQUIPPABLE);
        helper.assertTrue(equippable != null && equippable.slot() == EquipmentSlot.HEAD, "a cabeça de lagarto não vai na cabeça");
        clear(helper);
        helper.succeed();
    }
}
