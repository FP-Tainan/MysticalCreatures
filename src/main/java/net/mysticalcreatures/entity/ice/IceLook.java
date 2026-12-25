package net.mysticalcreatures.entity.ice;

import java.util.Arrays;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** O que as criaturas do Ice and Fire contam ao desenho além do que todo bicho animado conta. */
public final class IceLook {
    /** Os progressos do momento, na ordem de {@link Lean}. */
    public final float[] leans = new float[Lean.COUNT];
    public boolean baby, flying, hovering, onGround = true, inWater, saddled, ridden, chested, male = true, blink;
    public int variant, armor;
    /** Há quantos ticks o chão sumiu debaixo dele. */
    public int air;
    /** O balanço atrasado da cauda e o tombo do corpo na curva, em radianos. */
    public float tail, roll;
    /** O giro do corpo com o olhar, no voo (o anfíptero embica). */
    public float pitch;
    /** O tamanho do corpo; 1 = o do modelo. */
    public float size = 1.0F;
    /** A camada colorida do hipocampo com nome de arco-íris: 0 = sem. */
    public int rainbow;
    /** A serpente ancestral, quanto ela subiu no último tick, e para onde apontava nos cinco últimos. */
    public boolean ancient;
    public float rise;
    public final float[] trailYaw = new float[5], trailPitch = new float[5];
    /** Qual das poses a sereia escolheu para cantar. */
    public int pose;
    /** Qual dos corpos ela tem agora, para as que mudam de forma; 0 = o de sempre. */
    public int form;
    /** A arma do troll, na ordem delas. */
    public int weapon;
    /** O fantasma que é só uma lista de compras. */
    public boolean paper;
    /** O raio do olhar da cocatriz, dos olhos dela até a presa; nada = não há. */
    public @Nullable Vec3 beam;
    public float beamFrom, heat;
    /** Os mortos do pavor: a rainha dormindo, o cavaleiro montado e de escudo erguido. */
    public boolean asleep, riding, guard;
    /** Os myrmex: larva, pupa ou adulto, com carga na boca ou nas patas, e a sentinela enterrada. */
    public int stage = Myrmex.Stage.ADULT.ordinal();
    public boolean carrying, hiding;
    public final DragonLook dragon = new DragonLook();
    public final net.mysticalcreatures.entity.saint.SaintLook saint = new net.mysticalcreatures.entity.saint.SaintLook();
    public final net.mysticalcreatures.entity.alex.AlexLook alex = new net.mysticalcreatures.entity.alex.AlexLook();
    public final Heads heads = new Heads();

    /** As nove cabeças da hidra: quanto cada uma já abriu a boca, esticou para morder e ergueu para soprar. */
    public static final class Heads {
        public static final int MOST = 9;
        public final float[] speak = new float[MOST], strike = new float[MOST], breath = new float[MOST];
        /** Quantas há, e qual acabou de cair; -1 = nenhuma. */
        public int count = 3, severed = -1;
        public boolean dead;

        void reset() {
            Arrays.fill(this.speak, 0.0F);
            Arrays.fill(this.strike, 0.0F);
            Arrays.fill(this.breath, 0.0F);
            this.count = 3;
            this.severed = -1;
            this.dead = false;
        }
    }

    public float lean(Lean lean) {
        return this.leans[lean.ordinal()];
    }

    public void reset() {
        Arrays.fill(this.leans, 0.0F);
        this.baby = this.flying = this.hovering = this.inWater = this.saddled = this.ridden = this.chested = this.blink = false;
        this.onGround = this.male = true;
        this.variant = this.armor = this.air = this.rainbow = this.pose = this.form = 0;
        this.tail = this.roll = this.pitch = 0.0F;
        this.size = 1.0F;
        this.beam = null;
        this.paper = this.ancient = this.asleep = this.riding = this.guard = this.carrying = this.hiding = false;
        this.stage = Myrmex.Stage.ADULT.ordinal();
        this.rise = 0.0F;
        Arrays.fill(this.trailYaw, 0.0F);
        Arrays.fill(this.trailPitch, 0.0F);
        this.weapon = 0;
        this.dragon.reset();
        this.saint.reset();
        this.alex.reset();
        this.heads.reset();
    }
}
