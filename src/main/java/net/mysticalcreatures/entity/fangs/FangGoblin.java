package net.mysticalcreatures.entity.fangs;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * O goblin ladrão: bate e recua; em bando, cerca o jogador e só avança quando ele olha para o outro lado. Uma vez em quatro,
 * no lugar do golpe, tira um item da mochila e foge brilhando; qualquer pancada faz ele largar.
 */
public class FangGoblin extends Skirmisher {
    public static final int ATTACK = 18, ATTACK_HIT = 8, STEAL = 24, STEAL_HIT = 12, COOLDOWN = 80, STEAL_COOLDOWN = 160;
    static final double REACH = 1.6, ALLIES = 12.0;
    private int cooldown, flee, stuck;
    private boolean escaping;
    private @Nullable LivingEntity victim;

    public FangGoblin(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_SWORD));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        this.setDropChance(EquipmentSlot.OFFHAND, 0.0F);
    }

    /** De cada 25 que nascem sozinhos, um traz um goblin do dardo. */
    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData data) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data);
        if (reason == EntitySpawnReason.NATURAL && this.random.nextInt(25) == 0) {
            Creature archer = Kind.byId("dart_goblin").type().create(level.getLevel(), EntitySpawnReason.REINFORCEMENT);
            if (archer != null) {
                archer.snapTo(this.getX(), this.getY(), this.getZ(), this.random.nextFloat() * 360.0F, 0.0F);
                archer.finalizeSpawn(level, difficulty, EntitySpawnReason.REINFORCEMENT, null);
                level.addFreshEntity(archer);
            }
        }
        return result;
    }

    /** O que ele roubou. */
    public ItemStack loot() {
        return this.getItemBySlot(EquipmentSlot.OFFHAND);
    }

    @Override
    public boolean isCurrentlyGlowing() {
        return !this.loot().isEmpty() || super.isCurrentlyGlowing();
    }

    /** Com o item de alguém na mão, não some sozinho. */
    @Override
    public boolean requiresCustomPersistence() {
        return !this.loot().isEmpty() || super.requiresCustomPersistence();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        ItemStack stolen = this.loot();
        if (hurt && !stolen.isEmpty()) {
            this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            this.spawnAtLocation(level, stolen);
        }
        return hurt;
    }

    /** Levanta a espada, ou estica a mão para a mochila do jogador. */
    public void swing(LivingEntity target, boolean steal) {
        this.victim = target;
        this.cooldown = COOLDOWN;
        if (steal) this.act(Action.STEAL, STEAL);
        else this.act(Action.ATTACK, ATTACK);
    }

    @Override
    protected void onAct(ServerLevel level, Action action, int tick) {
        boolean stealing = action == Action.STEAL;
        if (tick != (stealing ? STEAL_HIT : ATTACK_HIT) || this.victim == null) return;
        LivingEntity target = this.victim;
        this.victim = null;
        if (!target.isAlive() || this.distanceTo(target) > REACH + (stealing ? 0.8 : 0.5)) return;
        if (!stealing) this.strike(level, target);
        else if (target instanceof Player player) this.steal(player);
    }

    /** Tira um item qualquer da mochila (a barra de mão ele não alcança). */
    private void steal(Player player) {
        Inventory inventory = player.getInventory();
        List<Integer> full = new ArrayList<>();
        for (int slot = 9; slot <= 35; slot++) if (!inventory.getItem(slot).isEmpty()) full.add(slot);
        if (full.isEmpty()) return;
        this.setItemSlot(EquipmentSlot.OFFHAND, inventory.removeItemNoUpdate(full.get(this.random.nextInt(full.size()))));
        this.playOwnSound("celebrate", 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
        this.escaping = true;
        this.flee = 65;
        this.cooldown = STEAL_COOLDOWN;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        if (this.cooldown > 0) this.cooldown--;
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) {
            this.stuck = 0;
            return;
        }
        if (this.acting()) return;
        // empacado num degrau, pula
        this.stuck = this.pace() < 0.05 ? this.stuck + 1 : 0;
        if (this.stuck >= 5 && this.onGround()) {
            this.getJumpControl().jump();
            this.stuck = 0;
        }
        boolean group = !level.getEntitiesOfClass(FangGoblin.class, this.getBoundingBox().inflate(ALLIES), ally -> ally != this && ally.isAlive() && ally.getTarget() != null).isEmpty();
        double slow = this.isInWater() ? 0.4 : 1.0;
        if (this.flee > 0 && (this.escaping || !group)) {
            this.retreat(target.position(), (this.escaping ? 0.78 : 0.58) * slow, this.escaping && group ? 0.25 : 0.22);
            if (--this.flee == 0) this.escaping = false;
            return;
        }
        boolean near = this.distanceTo(target) <= REACH;
        if (group && !(this.cooldown == 0 && this.unseenBy(target))) {
            this.orbit(target.position(), 4.5, 0.025, 0.65 * slow);
            return;
        }
        this.face(target.position());
        if (near && this.cooldown == 0) {
            this.swing(target, target instanceof Player && this.random.nextInt(4) == 0 && this.loot().isEmpty() && level.getGameRules().get(GameRules.MOB_GRIEFING));
            if (!group) this.flee = 30;
        } else if (group || this.hurtTime == 0) {
            this.steer(target.position(), (group ? 0.55 : 0.45) * slow, group ? 0.25 : 0.2);
        }
    }

    /** O alvo não está olhando para cá. */
    private boolean unseenBy(LivingEntity target) {
        Vec3 way = this.position().subtract(target.position()).normalize();
        return target.getLookAngle().dot(way) < 0.3;
    }

    @Override
    public void look(FangLook look, float partialTick) {
        super.look(look, partialTick);
        if (this.isPassenger()) look.pose = "riding";
        look.items.put("rightItem", this.getMainHandItem());
        look.items.put("leftItem", this.loot());
    }
}
