package com.example.elementalblades.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Набор "арканных" эффектов в духе неоновых магических печатей: вращающиеся печати с рунами,
 * световые столбы, звёздные следы, вспышки, вихри и кристаллы.
 *
 * Всё строится на плоских светящихся текстурах (предмет-носитель ModItems.FX, номер узора = CustomModelData)
 * и поэтому очень дёшево: одна печать — одна сущность. Цвет задаётся RGB и красит светящийся слой.
 * Все эффекты сами раскрываются, вращаются и исчезают.
 */
public final class Arcane {
    // номера узоров (CustomModelData) — см. models/item/fx.json
    public static final int SEAL = 1;
    public static final int STAR = 2;
    public static final int WEB = 3;
    public static final int RING = 4;
    public static final int STREAKS = 5;
    public static final int BURST = 6;
    public static final int PILLAR = 7;
    public static final int ORB = 8;
    public static final int SLASH = 9;
    public static final int RUNES = 10;
    public static final int CRYSTAL = 11;
    /** Звезда-вспышка с лучами (вертикальный узор, для billboard). */
    public static final int RAYS = 12;
    /** Круглое светящееся ядро (вертикальный узор, для billboard). */
    public static final int FLARE = 13;
    public static final int GLYPH_FIRE = 21;
    public static final int GLYPH_WATER = 22;
    public static final int GLYPH_STORM = 23;
    public static final int GLYPH_DARK = 24;
    public static final int GLYPH_SAND = 25;
    public static final int GLYPH_NATURE = 26;
    public static final int GLYPH_MAGMA = 27;
    public static final int GLYPH_NECRO = 28;
    public static final int GLYPH_ASTRAL = 29;
    public static final int GLYPH_HORN = 30;

    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

    private Arcane() {
    }

    // ------------------------------------------------------------------ вспомогательное

    /** Осветлить цвет (для второго слоя печати). */
    public static int light(int color) {
        int r = (color >> 16) & 255;
        int g = (color >> 8) & 255;
        int b = color & 255;
        r += (int) ((255 - r) * 0.45);
        g += (int) ((255 - g) * 0.45);
        b += (int) ((255 - b) * 0.45);
        return (r << 16) | (g << 8) | b;
    }

    /** Ориентация плоского узора: нормаль и поворот вокруг неё (градусы). */
    public static Quaternionf orient(Vec3 normal, float degrees) {
        return Visual.facing(normal).rotateY((float) Math.toRadians(degrees));
    }

    /** Поворот, при котором ось +X плоского узора смотрит по горизонтальному направлению dir. */
    public static Quaternionf yaw(Vec3 dir) {
        return new Quaternionf().rotationY((float) Math.atan2(-dir.z, dir.x));
    }

    /** Верхняя поверхность земли под точкой (ищем вниз до 6 блоков). */
    public static Vec3 ground(ServerLevel level, Vec3 p) {
        BlockPos pos = BlockPos.containing(p.x, p.y + 1.5, p.z);
        for (int k = 0; k < 7; k++) {
            BlockPos below = pos.below();
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                return new Vec3(p.x, below.getY() + 1.0, p.z);
            }
            pos = below;
        }
        return p;
    }

    private static Vec3 flatDir(Vec3 dir) {
        Vec3 d = new Vec3(dir.x, 0.0, dir.z);
        return d.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : d.normalize();
    }

    private static Vector3f flat(float size) {
        return new Vector3f(size, 1.0F, size);
    }

    // ------------------------------------------------------------------ базовый слой

    /**
     * Один слой печати: раскрывается из точки за 6 тиков, вращается на spinDeg градусов и схлопывается.
     * anchor — точка привязки (её можно переносить Visual.setAnchor), offset — смещение слоя от неё.
     */
    public static Visual layer(ServerLevel level, int model, int color, Vec3 anchor, Vec3 offset, Vec3 normal,
                               float size, float startDeg, float spinDeg, int life) {
        final Visual v = Visual.sprite(level, model, color, anchor, flat(size * 0.2F),
                orient(normal, startDeg - Math.signum(spinDeg) * 40.0F));
        v.animate(offset, flat(size), orient(normal, startDeg), 6);
        final int open = 6;
        final int n = Math.max(1, Math.max((int) Math.ceil(Math.abs(spinDeg) / 80.0), (life - open) / 10));
        final int step = Math.max(2, (life - open - 6) / n);
        for (int k = 1; k <= n; k++) {
            final float deg = startDeg + spinDeg * k / n;
            TaskScheduler.schedule(open + (k - 1) * step, () -> v.spinTo(orient(normal, deg), step));
        }
        TaskScheduler.schedule(Math.max(open + 2, life - 6), () -> v.shrinkAndRemove(6));
        return v;
    }

    /** Расширяющееся по земле светящееся кольцо. */
    public static void ring(ServerLevel level, Vec3 center, float from, float to, int color, int ticks) {
        final Visual v = Visual.sprite(level, RING, color, center.add(0.0, 0.07, 0.0), flat(from), new Quaternionf());
        v.animate(Vec3.ZERO, flat(to), new Quaternionf(), ticks);
        TaskScheduler.schedule(ticks + 1, () -> v.shrinkAndRemove(3));
    }

    // ------------------------------------------------------------------ печати

    /**
     * Большая печать на земле: внешнее кольцо рун, печать со звездой, малая звезда и иероглиф в центре,
     * все слои крутятся в разные стороны. mid — узор среднего слоя (SEAL / WEB / STAR).
     */
    public static List<Visual> groundSeal(ServerLevel level, Vec3 center, float radius, int color, int glyph,
                                          int mid, int life) {
        final List<Visual> out = new ArrayList<>();
        final float d = radius * 2.0F;
        final Vec3 a = center.add(0.0, 0.05, 0.0);
        out.add(layer(level, RUNES, color, a, Vec3.ZERO, UP, d, 0.0F, 140.0F, life));
        out.add(layer(level, mid, light(color), a, new Vec3(0.0, 0.02, 0.0), UP, d * 0.54F, 0.0F, -200.0F, life));
        out.add(layer(level, STAR, color, a, new Vec3(0.0, 0.04, 0.0), UP, d * 0.30F, 20.0F, 300.0F, life));
        out.add(layer(level, glyph, light(color), a, new Vec3(0.0, 0.06, 0.0), UP, d * 0.2F, 0.0F, 0.0F, life));
        ring(level, center, d * 0.3F, d * 1.12F, color, 8);
        return out;
    }

    /** Вертикальная печать-врата (нормаль normal): для выстрелов, рывков и ударов вперёд. */
    public static List<Visual> gate(ServerLevel level, Vec3 center, Vec3 normal, float size, int color, int glyph, int life) {
        final List<Visual> out = new ArrayList<>();
        out.add(layer(level, SEAL, color, center, Vec3.ZERO, normal, size, 0.0F, 200.0F, life));
        out.add(layer(level, RUNES, light(color), center, Vec3.ZERO.add(normal.scale(0.03)), normal, size * 1.25F, 0.0F, -160.0F, life));
        out.add(layer(level, glyph, light(color), center, normal.scale(0.06), normal, size * 0.3F, 0.0F, 0.0F, life));
        return out;
    }

    /** Малый круг применения скилла: под ногами и перед руками. Вызывается при каждом касте. */
    public static void castCircle(ServerLevel level, Player player, int color, int glyph) {
        final Vec3 feet = player.position().add(0.0, 0.05, 0.0);
        layer(level, RUNES, color, feet, Vec3.ZERO, UP, 4.6F, 0.0F, 160.0F, 16);
        layer(level, SEAL, light(color), feet, new Vec3(0.0, 0.02, 0.0), UP, 2.6F, 0.0F, -180.0F, 16);
        layer(level, glyph, light(color), feet, new Vec3(0.0, 0.04, 0.0), UP, 1.2F, 0.0F, 0.0F, 16);
        final Vec3 look = player.getLookAngle();
        final Vec3 gateCenter = player.getEyePosition().add(look.scale(2.4)).add(0.0, -0.5, 0.0);
        layer(level, SEAL, color, gateCenter, Vec3.ZERO, look, 1.9F, 0.0F, 220.0F, 12);
        layer(level, glyph, light(color), gateCenter, look.scale(0.05), look, 0.7F, 0.0F, 0.0F, 12);
        ring(level, player.position(), 1.5F, 6.0F, color, 8);
    }

    /** Печать-небо: над целью раскрывается круг звёздных следов и рун (для мощных скиллов). */
    public static List<Visual> skySeal(ServerLevel level, Vec3 center, float height, float radius, int color, int life) {
        final List<Visual> out = new ArrayList<>();
        out.add(layer(level, STREAKS, color, center, new Vec3(0.0, height, 0.0), UP, radius * 2.0F, 0.0F, 200.0F, life));
        out.add(layer(level, RUNES, light(color), center, new Vec3(0.0, height - 0.3, 0.0), UP, radius * 1.3F, 0.0F, -240.0F, life));
        out.add(layer(level, WEB, color, center, new Vec3(0.0, height - 0.6, 0.0), UP, radius * 0.8F, 0.0F, 180.0F, life));
        return out;
    }

    // ------------------------------------------------------------------ столбы, вихри, вспышки

    /** Световой столб из трёх пересекающихся вертикальных плоскостей. Возвращает слои, чтобы переносить якорь. */
    public static List<Visual> pillar(ServerLevel level, Vec3 base, float height, float width, int color, int life) {
        final List<Visual> out = new ArrayList<>();
        for (int k = 0; k < 3; k++) {
            final float yaw = k * 60.0F;
            final Quaternionf q = new Quaternionf().rotationY((float) Math.toRadians(yaw)).rotateX((float) Math.toRadians(90.0));
            final Quaternionf q2 = new Quaternionf().rotationY((float) Math.toRadians(yaw + 70.0)).rotateX((float) Math.toRadians(90.0));
            final Visual v = Visual.sprite(level, PILLAR, color, base, new Vector3f(width * 0.4F, 1.0F, 0.2F), q);
            v.animate(new Vec3(0.0, height / 2.0, 0.0), new Vector3f(width, 1.0F, height), q, 4);
            if (life > 10) {
                TaskScheduler.schedule(5, () -> v.spinTo(q2, life - 10));
            }
            TaskScheduler.schedule(Math.max(6, life - 5), () -> v.shrinkAndRemove(5));
            out.add(v);
        }
        return out;
    }

    /** Вихрь: стопка вращающихся колец и звёздных следов, сужающаяся кверху, с лучом внутри. */
    public static List<Visual> vortex(ServerLevel level, Vec3 base, float height, float radius, int color, int life) {
        final List<Visual> out = new ArrayList<>();
        final int[] models = {STREAKS, RING, WEB, RING, STREAKS};
        for (int k = 0; k < models.length; k++) {
            final float t = k / (float) (models.length - 1);
            final float size = radius * 2.0F * (1.0F - 0.55F * t);
            final float spin = (k % 2 == 0 ? 1 : -1) * (240.0F + 60.0F * k);
            out.add(layer(level, models[k], k % 2 == 0 ? color : light(color), base,
                    new Vec3(0.0, 0.2 + height * t, 0.0), UP, size, 0.0F, spin, life));
        }
        out.addAll(pillar(level, base, height + 1.0F, radius * 0.45F, color, life));
        return out;
    }

    /** Вспышка удара: звезда лучей на земле и две вертикальные, кольцо и искры. */
    public static void impact(ServerLevel level, Vec3 pos, float size, int color) {
        final Quaternionf ground = orient(UP, 0.0F);
        final Visual g = Visual.sprite(level, BURST, color, pos.add(0.0, 0.08, 0.0), flat(size * 0.3F), ground);
        g.animate(Vec3.ZERO, flat(size), orient(UP, 35.0F), 4);
        TaskScheduler.schedule(7, () -> g.shrinkAndRemove(5));
        for (int k = 0; k < 2; k++) {
            final Quaternionf q = new Quaternionf().rotationY((float) Math.toRadians(k * 90.0)).rotateX((float) Math.toRadians(90.0));
            final Visual v = Visual.sprite(level, BURST, light(color), pos.add(0.0, size * 0.35, 0.0), flat(size * 0.2F), q);
            v.animate(Vec3.ZERO, flat(size * 0.9F), q, 3);
            TaskScheduler.schedule(6, () -> v.shrinkAndRemove(4));
        }
        ring(level, pos, size * 0.3F, size * 1.6F, color, 7);
        if (size >= 11.0F) {
            grand(level, pos, size, color);
        }
    }

    // ------------------------------------------------------------------ грандиозные эффекты

    /**
     * Грандиозный финал большого взрыва: луч света в небо, звезда с лучами, расширяющаяся энергетическая
     * сфера и двойная спираль из искр. Вызывается из impact() для взрывов размером от 11.
     */
    private static void grand(ServerLevel level, Vec3 pos, float size, int color) {
        final float s = size / 12.0F;
        pillar(level, pos, 46.0F, 5.5F * s, color, 26);
        pillar(level, pos, 46.0F, 1.9F * s, light(color), 22);
        sun(level, pos.add(0.0, 2.6 * s, 0.0), size * 1.15F, color, 22);
        shockSphere(level, pos.add(0.0, 1.0, 0.0), size * 0.15F, size * 1.5F, light(color), 9);
        helix(level, ParticleTypes.END_ROD, pos, 12.0F * s, 2.6F * s, 16);
    }

    /** Звезда-вспышка с лучами: всегда повёрнута к игроку, два слоя лучей медленно вращаются в разные стороны. */
    public static List<Visual> sun(ServerLevel level, Vec3 center, float size, int color, int life) {
        final List<Visual> out = new ArrayList<>();
        final int open = 6;
        for (int k = 0; k < 2; k++) {
            final float dir = k == 0 ? 1.0F : -1.0F;
            final float start = k * 11.0F;
            final Quaternionf q0 = new Quaternionf().rotateZ((float) Math.toRadians(start));
            final Visual v = Visual.billboard(level, RAYS, k == 0 ? color : light(color), center,
                    new Vector3f(size * 0.2F, size * 0.2F, 1.0F), q0);
            final float big = k == 0 ? size : size * 0.72F;
            v.animate(Vec3.ZERO, new Vector3f(big, big, 1.0F), q0, open);
            final int n = Math.max(1, (life - open) / 8);
            final int step = Math.max(2, (life - open - 6) / n);
            final float total = Math.min(n * 70.0F, 160.0F);
            for (int i = 1; i <= n; i++) {
                final Quaternionf q = new Quaternionf().rotateZ((float) Math.toRadians(start + dir * total * i / n));
                TaskScheduler.schedule(open + (i - 1) * step, () -> v.spinTo(q, step));
            }
            TaskScheduler.schedule(Math.max(open + 2, life - 6), () -> v.shrinkAndRemove(6));
            out.add(v);
        }
        out.add(core(level, center, size * 0.9F, color, life));
        return out;
    }

    /** Круглое светящееся ядро (вместо белого кубика): всегда лицом к игроку, плавно раскрывается и гаснет. */
    public static Visual core(ServerLevel level, Vec3 center, float quad, int color, int life) {
        final Quaternionf q = new Quaternionf();
        final Visual v = Visual.billboard(level, FLARE, light(color), center, new Vector3f(quad * 0.2F, quad * 0.2F, 1.0F), q);
        v.animate(Vec3.ZERO, new Vector3f(quad, quad, 1.0F), q, 5);
        TaskScheduler.schedule(Math.max(6, life - 6), () -> v.shrinkAndRemove(6));
        return v;
    }

    /** Расширяющаяся энергетическая сфера: три взаимно перпендикулярных кольца растут из точки. */
    public static void shockSphere(ServerLevel level, Vec3 center, float from, float to, int color, int ticks) {
        final Quaternionf[] rots = {
                new Quaternionf(),
                new Quaternionf().rotateX((float) Math.toRadians(90.0)),
                new Quaternionf().rotateZ((float) Math.toRadians(90.0))};
        for (Quaternionf q : rots) {
            final Visual v = Visual.sprite(level, RING, color, center, flat(from), q);
            v.animate(Vec3.ZERO, flat(to), q, ticks);
            TaskScheduler.schedule(ticks + 1, () -> v.shrinkAndRemove(3));
        }
    }

    /** Двойная спираль из частиц, поднимающаяся от base на height за ticks тиков. */
    public static void helix(ServerLevel level, ParticleOptions particle, Vec3 base, float height, float radius, int ticks) {
        final int steps = Math.max(2, ticks);
        TaskScheduler.repeat(steps, 1, i -> {
            final double t = (i + 1) / (double) steps;
            for (int strand = 0; strand < 2; strand++) {
                final double a = t * 3.0 * Math.PI * 2.0 + strand * Math.PI;
                final double r = radius * (1.0 - 0.35 * t);
                level.sendParticles(particle, base.x + Math.cos(a) * r, base.y + t * height, base.z + Math.sin(a) * r,
                        Fx.n(2), 0.05, 0.05, 0.05, 0.0);
            }
        });
    }

    /** Светящийся шар: три пересекающиеся плоскости свечения и белое ядро. Можно переносить якорь. */
    public static List<Visual> orb(ServerLevel level, Vec3 center, float size, int color, int life) {
        final List<Visual> out = new ArrayList<>();
        final Quaternionf[] rots = {
                new Quaternionf(),
                new Quaternionf().rotateX((float) Math.toRadians(90.0)),
                new Quaternionf().rotateZ((float) Math.toRadians(90.0))};
        for (Quaternionf q : rots) {
            final Visual v = Visual.sprite(level, ORB, color, center, flat(size * 0.2F), q);
            v.animate(Vec3.ZERO, flat(size), q, 5);
            TaskScheduler.schedule(Math.max(6, life - 5), () -> v.shrinkAndRemove(5));
            out.add(v);
        }
        out.add(core(level, center, size * 1.6F, color, life));
        return out;
    }

    /** Полумесяц-росчерк, летящий вперёд (горизонтально при roll = 0, вертикально при 90). */
    public static void slash(ServerLevel level, Vec3 start, Vec3 dir, float travel, float size, float rollDeg, int color) {
        final Vec3 d = flatDir(dir);
        final Quaternionf q = yaw(d).rotateX((float) Math.toRadians(rollDeg));
        final Visual v = Visual.sprite(level, SLASH, color, start, flat(size * 0.5F), q);
        v.animate(d.scale(travel), flat(size), q, 4);
        TaskScheduler.schedule(5, () -> v.shrinkAndRemove(4));
    }

    // ------------------------------------------------------------------ кристаллы

    /** Кристалл, вырастающий из точки base в направлении dir. */
    public static Visual crystal(ServerLevel level, Vec3 base, Vec3 dir, float height, float width, int color, int life) {
        final Vec3 n = dir.lengthSqr() < 1.0E-4 ? UP : dir.normalize();
        final Quaternionf q = Visual.facing(n);
        final Visual v = Visual.sprite(level, CRYSTAL, color, base, new Vector3f(width * 0.5F, 0.1F, width * 0.5F), q);
        v.animate(n.scale(height / 2.0), new Vector3f(width, height, width), q, 4);
        TaskScheduler.schedule(Math.max(6, life - 6), () -> v.shrinkAndRemove(6));
        return v;
    }

    /** Россыпь кристаллов по кольцу (наклонены наружу). */
    public static void crystalBurst(ServerLevel level, Vec3 center, int count, float minR, float maxR,
                                    float minH, float maxH, int color, int life) {
        for (int k = 0; k < count; k++) {
            final double a = level.random.nextDouble() * Math.PI * 2.0;
            final double r = minR + level.random.nextDouble() * (maxR - minR);
            final Vec3 out = new Vec3(Math.cos(a), 0.0, Math.sin(a));
            final double tilt = 0.25 + level.random.nextDouble() * 0.35;
            final Vec3 dir = UP.scale(Math.cos(tilt)).add(out.scale(Math.sin(tilt)));
            final float h = minH + level.random.nextFloat() * (maxH - minH);
            crystal(level, center.add(out.scale(r)), dir, h, 0.45F + h * 0.12F, color, life);
        }
    }
}
