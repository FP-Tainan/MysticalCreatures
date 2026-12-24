package net.mysticalcreatures.entity.saint;

import java.util.ArrayList;
import java.util.List;

import net.mysticalcreatures.entity.mowz.MowzAnim;

/** Um golpe do repertório: a animação, de que distância o dragão o escolhe, o descanso, a chance e em que ticks ele acerta. */
public final class Move {
    /** Onde o golpe serve. */
    public enum Where { GROUND, AIR, WATER, ANY }

    /** Um acerto: do tick tal ao tal, a força, o alcance a partir da borda do corpo, a largura do arco em graus e o empurrão. */
    record Blow(int from, int to, float damage, double range, float arc, double push) {}

    final MowzAnim anim;
    /** Entre que distâncias da borda do corpo o dragão sem cavaleiro o usa. */
    final double min, max;
    final int rest, weight;
    /** A tecla do cavaleiro que o pede. */
    final int key;
    final Where where;
    /** Só na segunda fase, só fora dela, ou tanto faz. */
    @org.jspecify.annotations.Nullable Boolean second;
    final List<Blow> blows = new ArrayList<>();

    private Move(MowzAnim anim, int key, Where where, double min, double max, int rest, int weight) {
        this.anim = anim;
        this.key = key;
        this.where = where;
        this.min = min;
        this.max = max;
        this.rest = rest;
        this.weight = weight;
    }

    static Move strike(MowzAnim anim, Where where, double max, int rest, int weight) {
        return new Move(anim, SaintDragon.KEY_STRIKE, where, 0.0, max, rest, weight);
    }

    static Move breath(MowzAnim anim, Where where, double min, double max, int rest, int weight) {
        return new Move(anim, SaintDragon.KEY_BREATH, where, min, max, rest, weight);
    }

    static Move power(MowzAnim anim, Where where, double min, double max, int rest, int weight) {
        return new Move(anim, SaintDragon.KEY_POWER, where, min, max, rest, weight);
    }

    /** O que nenhuma tecla pede: só quem luta sozinho usa. */
    static Move aside(MowzAnim anim, Where where, double min, double max, int rest, int weight) {
        return new Move(anim, 0, where, min, max, rest, weight);
    }

    Move blow(int tick, double damage, double range, double arc, double push) {
        return this.blows(tick, tick, damage, range, arc, push);
    }

    /** Fere a cada tick do intervalo; a folga entre um dano e outro é a de sempre. */
    Move blows(int from, int to, double damage, double range, double arc, double push) {
        this.blows.add(new Blow(from, to, (float) damage, range, (float) arc, push));
        return this;
    }

    Move second(boolean second) {
        this.second = second;
        return this;
    }
}
