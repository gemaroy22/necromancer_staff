package com.example.elementalblades.item;

import com.example.elementalblades.util.Arcane;
import com.example.elementalblades.util.Fx;
import com.example.elementalblades.util.TaskScheduler;
import com.example.elementalblades.util.Visual;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Магматическая булава: Сокрушающий удар, Лавовые гейзеры, Магматический панцирь.
 * Тяжёлое оружие: бьёт сильнее мечей, но медленнее.
 */
public class MagmaMaceItem extends ElementalSwordItem {
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

    public MagmaMaceItem(Properties properties) {
        super(properties, 5, -3.0F, 0xE8501A, new int[] {90, 260, 240});
    }

    private static final int COLOR = 0xE8501A;

    /** Верхняя поверхность земли под точкой (ищем вниз до 6 блоков). */
    private static Vec3 ground(ServerLevel level, Vec3 p) {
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

    private static void burn(LivingEntity e, int seconds) {
        e.setSecondsOnFire(seconds);
    }

    // ------------------------------------------------------------------ 1. Сокрушающий удар

    /** Сокрушающий удар: булава бьёт по земле, от места удара бегут магмовые трещины и летят глыбы. */
    @Override
    protected boolean primary(ServerLevel level, Player player) {
        final Vec3 look = player.getLookAngle();
        Vec3 flatRaw = new Vec3(look.x, 0.0, look.z).normalize();
        final Vec3 flat = flatRaw.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flatRaw;
        final Vec3 impact = ground(level, player.position().add(flat.scale(3.2)));
        final double radius = 5.5;

        Fx.sound(level, impact, SoundEvents.GENERIC_EXPLODE, 1.5F, 0.6F);
        Fx.sound(level, impact, SoundEvents.WARDEN_ATTACK_IMPACT, 1.5F, 0.7F);
        Fx.sound(level, impact, SoundEvents.GRAVEL_BREAK, 1.5F, 0.5F);
        Fx.sound(level, impact, SoundEvents.LAVA_POP, 1.2F, 0.6F);
        Fx.screenFx(level, impact, 26.0, 2.2F, 12, Fx.argb(80, 255, 110, 30), 8);
        Fx.particles(level, ParticleTypes.EXPLOSION, impact.add(0.0, 0.6, 0.0), 3, 1.0, 0.0);
        Fx.particles(level, ParticleTypes.LAVA, impact.add(0.0, 0.6, 0.0), 40, 1.6, 0.2);
        Fx.particles(level, ParticleTypes.LARGE_SMOKE, impact.add(0.0, 0.8, 0.0), 25, 1.5, 0.05);

        // 3D: огромная печать с иероглифом 熔, небесная печать, взрыв столбом и кристаллы-осколки
        Arcane.groundSeal(level, impact, (float) (radius * 1.25), COLOR, Arcane.GLYPH_MAGMA, Arcane.STAR, 30);
        Arcane.skySeal(level, impact, 7.0F, 4.5F, COLOR, 24);
        Arcane.impact(level, impact, 12.0F, COLOR);
        Arcane.pillar(level, impact, 11.0F, 3.4F, COLOR, 14);
        Arcane.vortex(level, impact, 5.0F, 3.6F, COLOR, 16);
        Arcane.crystalBurst(level, impact, 9, 0.8F, (float) (radius * 0.9), 1.6F, 3.4F, COLOR, 26);
        Arcane.ring(level, impact, 2.0F, (float) (radius * 2.4), COLOR, 8);
        Arcane.ring(level, impact, 1.0F, (float) (radius * 3.4), Arcane.light(COLOR), 12);

        // 3D: 8 магмовых трещин расходятся лучами от места удара
        for (int k = 0; k < 8; k++) {
            final double a = k * Math.PI / 4.0 + 0.2;
            final Vec3 dir = new Vec3(Math.cos(a), 0.0, Math.sin(a));
            final Vec3 from = impact.add(dir.scale(0.6)).add(0.0, 0.1, 0.0);
            final Vec3 to = impact.add(dir.scale(radius + 0.5)).add(0.0, 0.1, 0.0);
            TaskScheduler.schedule(1 + k % 2, () -> {
                final Visual crack = Visual.beam(level, Blocks.MAGMA_BLOCK, from, to, 0.35F);
                TaskScheduler.schedule(16, () -> crack.shrinkAndRemove(6));
            });
        }
        // 3D: раскалённые глыбы взлетают и падают обратно
        for (int k = 0; k < 8; k++) {
            double a = level.random.nextDouble() * Math.PI * 2.0;
            double d = 0.6 + level.random.nextDouble() * 3.0;
            final Vec3 landing = impact.add(Math.cos(a) * d, 0.35, Math.sin(a) * d);
            final Visual rock = Visual.block(level, k % 2 == 0 ? Blocks.MAGMA_BLOCK : Blocks.ORANGE_STAINED_GLASS,
                    impact.add(0.0, 0.5, 0.0), new Vector3f(0.4F, 0.4F, 0.4F), new Quaternionf());
            rock.animateTo(landing.add(0.0, 2.5 + level.random.nextDouble() * 2.0, 0.0),
                    new Vector3f(0.8F, 0.8F, 0.8F), Visual.spin(level.random.nextFloat() * 360.0F, 1.0F, 0.4F, 0.2F), 6);
            TaskScheduler.schedule(8, () -> rock.animateTo(landing, new Vector3f(0.6F, 0.6F, 0.6F),
                    Visual.spin(90.0F, 0.2F, 1.0F, 0.3F), 6));
            TaskScheduler.schedule(16, () -> rock.shrinkAndRemove(4));
        }

        for (LivingEntity e : Fx.enemiesAround(level, player, impact.add(0.0, 1.0, 0.0), radius)) {
            Fx.hit(player, e, 11.0F);
            burn(e, 4);
            Vec3 away = e.position().subtract(impact);
            away = new Vec3(away.x, 0.0, away.z);
            away = away.lengthSqr() < 1.0E-4 ? Vec3.ZERO : away.normalize();
            Fx.launch(e, away.scale(0.5).add(0.0, 0.8, 0.0));
            Fx.particles(level, ParticleTypes.LAVA, e.position().add(0.0, e.getBbHeight() * 0.5, 0.0), 12, 0.4, 0.1);
        }
        return true;
    }

    // ------------------------------------------------------------------ 2. Лавовые гейзеры

    /** Лавовые гейзеры: в точке прицела один за другим прорываются 6 лавовых столбов. */
    @Override
    protected boolean secondary(ServerLevel level, Player player) {
        final Vec3 target = Fx.rayTarget(player, 24.0);
        final int geysers = 6;

        Fx.sound(level, target, SoundEvents.LAVA_POP, 1.5F, 0.5F);
        Fx.sound(level, target, SoundEvents.FIRE_AMBIENT, 1.5F, 0.6F);
        Fx.screenFx(level, target, 26.0, 0.8F, 10, 0, 0);

        for (int g = 0; g < geysers; g++) {
            final Vec3 spot;
            if (g == 0) {
                spot = ground(level, target);
            } else {
                double a = g * (Math.PI * 2.0 / (geysers - 1)) + level.random.nextDouble() * 0.6;
                double d = 2.2 + level.random.nextDouble() * 1.8;
                spot = ground(level, target.add(Math.cos(a) * d, 0.0, Math.sin(a) * d));
            }
            // предупреждение: диск на земле, потом извержение
            Arcane.groundSeal(level, spot, 1.7F, COLOR, Arcane.GLYPH_MAGMA, Arcane.SEAL, 14 + g * 4);
            TaskScheduler.schedule(g * 4, () -> {
                level.sendParticles(ParticleTypes.LAVA, spot.x, spot.y + 0.3, spot.z, Fx.n(4), 0.6, 0.1, 0.6, 0.0);
                Fx.sound(level, spot, SoundEvents.LAVA_POP, 1.0F, 0.8F);
            });
            TaskScheduler.schedule(10 + g * 4, () -> {
                erupt(level, player, spot);
            });
        }
        return true;
    }

    private static void erupt(ServerLevel level, Player player, Vec3 spot) {
        Fx.sound(level, spot, SoundEvents.DRAGON_FIREBALL_EXPLODE, 1.2F, 0.7F);
        Fx.sound(level, spot, SoundEvents.LAVA_EXTINGUISH, 1.0F, 0.6F);
        Fx.screenFx(level, spot, 16.0, 1.0F, 6, Fx.argb(45, 255, 110, 30), 5);
        Fx.particles(level, ParticleTypes.LAVA, spot.add(0.0, 1.0, 0.0), 25, 0.5, 0.3);
        Fx.particles(level, ParticleTypes.FLAME, spot.add(0.0, 2.0, 0.0), 25, 0.5, 0.15);

        Arcane.impact(level, spot, 5.0F, COLOR);
        Arcane.pillar(level, spot, 9.0F, 2.6F, COLOR, 12);
        Arcane.crystalBurst(level, spot, 4, 0.6F, 1.8F, 1.2F, 2.4F, COLOR, 20);
        Arcane.ring(level, spot, 1.0F, 6.0F, COLOR, 7);

        // 3D: столб магмы с раскалённой сердцевиной и летящими брызгами
        final Visual column = Visual.block(level, Blocks.MAGMA_BLOCK, spot.add(0.0, 0.05, 0.0),
                new Vector3f(1.1F, 0.1F, 1.1F), new Quaternionf());
        column.animateTo(spot.add(0.0, 2.6, 0.0), new Vector3f(1.1F, 5.2F, 1.1F), Visual.spin(20.0F, 0.0F, 1.0F, 0.0F), 3);
        final Visual core = Visual.block(level, Blocks.ORANGE_STAINED_GLASS, spot.add(0.0, 0.05, 0.0),
                new Vector3f(1.6F, 0.1F, 1.6F), new Quaternionf());
        core.animateTo(spot.add(0.0, 2.9, 0.0), new Vector3f(1.6F, 5.8F, 1.6F), new Quaternionf(), 3);
        final List<Visual> drops = new ArrayList<>();
        for (int k = 0; k < 4; k++) {
            double a = k * Math.PI / 2.0 + level.random.nextDouble();
            Visual drop = Visual.cube(level, Blocks.MAGMA_BLOCK, spot.add(0.0, 4.5, 0.0), 0.3F);
            drop.animateTo(spot.add(Math.cos(a) * 1.8, 1.0 + level.random.nextDouble(), Math.sin(a) * 1.8),
                    new Vector3f(0.5F, 0.5F, 0.5F), Visual.spin(120.0F, 1.0F, 1.0F, 0.0F), 7);
            drops.add(drop);
        }
        TaskScheduler.schedule(12, () -> {
            column.shrinkAndRemove(5);
            core.shrinkAndRemove(5);
            for (Visual d : drops) {
                d.shrinkAndRemove(4);
            }
        });

        for (LivingEntity e : Fx.enemiesAround(level, player, spot.add(0.0, 1.5, 0.0), 2.2)) {
            Fx.magic(player, e, 6.0F);
            burn(e, 5);
            Fx.launch(e, new Vec3(0.0, 1.0, 0.0));
        }
    }

    // ------------------------------------------------------------------ 3. Магматический панцирь

    /** Магматический панцирь: 5 секунд вокруг тебя кружат раскалённые глыбы, ты почти неуязвим, в конце — извержение. */
    @Override
    protected boolean tertiary(ServerLevel level, Player player) {
        final int duration = 100;
        final int rockCount = 6;
        final double radius = 3.6;
        final Vec3 start = player.position();

        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, duration + 10, 1));
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, duration + 40, 0));
        Fx.sound(level, start, SoundEvents.LAVA_POP, 1.5F, 0.6F);
        Fx.sound(level, start, SoundEvents.FIRE_AMBIENT, 1.5F, 0.7F);
        Fx.sound(level, start, SoundEvents.BEACON_ACTIVATE, 1.0F, 0.6F);
        Fx.screenFx(level, start, 16.0, 1.0F, 10, Fx.argb(60, 255, 100, 25), 8);

        // 3D: шесть магмовых глыб по орбите и горячее кольцо на уровне пояса
        final Visual[] rocks = new Visual[rockCount];
        for (int k = 0; k < rockCount; k++) {
            rocks[k] = Visual.cube(level, k % 2 == 0 ? Blocks.MAGMA_BLOCK : Blocks.ORANGE_STAINED_GLASS,
                    start.add(0.0, 1.0, 0.0), 0.8F);
        }
        // 3D: печать под ногами и небесная печать над головой следуют за игроком
        final List<Visual> seal = Arcane.groundSeal(level, start, 5.4F, COLOR, Arcane.GLYPH_MAGMA, Arcane.WEB, duration);
        final List<Visual> follow = new ArrayList<>(Arcane.skySeal(level, start, 6.0F, 4.0F, COLOR, duration));
        follow.addAll(Arcane.orb(level, start.add(0.0, 1.1, 0.0), 2.4F, COLOR, duration));
        Arcane.impact(level, start, 6.0F, COLOR);
        Arcane.ring(level, start, 1.0F, 9.0F, COLOR, 8);

        TaskScheduler.repeat(duration, 1, i -> {
            if (i == duration - 1) {
                for (Visual v : rocks) {
                    v.shrinkAndRemove(4);
                }
            }
            if (!player.isAlive() || player.level() != level) {
                return;
            }
            Vec3 c = player.position();
            for (Visual v : rocks) {
                v.setAnchor(c);
            }
            for (Visual v : seal) {
                v.setAnchor(c.add(0.0, 0.05, 0.0));
            }
            for (Visual v : follow) {
                v.setAnchor(c);
            }
            if (i % 2 == 0 && i < duration - 4) {
                for (int k = 0; k < rockCount; k++) {
                    double theta = i * 0.22 + k * (Math.PI * 2.0 / rockCount);
                    double y = 1.0 + Math.sin(i * 0.15 + k) * 0.5;
                    rocks[k].animate(new Vec3(Math.cos(theta) * radius * 0.7, y, Math.sin(theta) * radius * 0.7),
                            new Vector3f(0.8F, 0.8F, 0.8F), Visual.spin(i * 14.0F + k * 50.0F, 1.0F, 0.6F, 0.3F), 2);
                }
            }
            level.sendParticles(ParticleTypes.FLAME, c.x, c.y + 1.0, c.z, Fx.n(5), radius * 0.4, 0.6, radius * 0.4, 0.02);
            if (i % 4 == 0) {
                level.sendParticles(ParticleTypes.LAVA, c.x, c.y + 1.2, c.z, Fx.n(2), radius * 0.4, 0.5, radius * 0.4, 0.0);
            }
            if (i % 20 == 0) {
                Fx.sound(level, c, SoundEvents.FIRE_AMBIENT, 1.0F, 0.7F);
            }
            if (i % 10 == 5) {
                Arcane.ring(level, c, 1.5F, (float) (radius * 2.0), COLOR, 7);
                for (LivingEntity e : Fx.enemiesAround(level, player, c.add(0.0, 1.0, 0.0), radius)) {
                    Fx.magic(player, e, 2.5F);
                    burn(e, 3);
                    Vec3 away = e.position().subtract(c);
                    away = new Vec3(away.x, 0.0, away.z);
                    away = away.lengthSqr() < 1.0E-4 ? Vec3.ZERO : away.normalize();
                    Fx.launch(e, away.scale(0.5).add(0.0, 0.25, 0.0));
                }
            }
            if (i == duration - 1) {
                eruption(level, player, c);
            }
        });
        return true;
    }

    private static void eruption(ServerLevel level, Player player, Vec3 c) {
        final double radius = 6.0;
        Fx.sound(level, c, SoundEvents.GENERIC_EXPLODE, 1.5F, 0.7F);
        Fx.sound(level, c, SoundEvents.DRAGON_FIREBALL_EXPLODE, 1.5F, 0.6F);
        Fx.screenFx(level, c, 28.0, 1.8F, 12, Fx.argb(90, 255, 110, 30), 8);
        Fx.particles(level, ParticleTypes.LAVA, c.add(0.0, 1.0, 0.0), 60, 2.0, 0.3);
        Fx.particles(level, ParticleTypes.EXPLOSION, c.add(0.0, 1.0, 0.0), 3, 1.5, 0.0);

        // 3D: извержение — вспышка, столб, вихрь, кристаллы и две волны
        Arcane.impact(level, c, 12.0F, COLOR);
        Arcane.pillar(level, c, 14.0F, 4.4F, COLOR, 14);
        Arcane.vortex(level, c, 6.0F, 4.8F, COLOR, 18);
        Arcane.crystalBurst(level, c, 10, 0.8F, (float) (radius * 0.9), 1.8F, 4.0F, COLOR, 28);
        Arcane.ring(level, c, 2.0F, (float) (radius * 2.4), COLOR, 8);
        Arcane.ring(level, c, 1.0F, (float) (radius * 3.4), Arcane.light(COLOR), 12);
        for (LivingEntity e : Fx.enemiesAround(level, player, c.add(0.0, 1.0, 0.0), radius)) {
            Fx.hit(player, e, 8.0F);
            burn(e, 5);
            Vec3 away = e.position().subtract(c);
            away = new Vec3(away.x, 0.0, away.z);
            away = away.lengthSqr() < 1.0E-4 ? Vec3.ZERO : away.normalize();
            Fx.launch(e, away.scale(0.9).add(0.0, 0.7, 0.0));
        }
    }

    // ------------------------------------------------------------------ пассивки

    /** Удар: поджигает и взрывается брызгами лавы, задевая врагов рядом. */
    @Override
    protected int glyphModel() {
        return Arcane.GLYPH_MAGMA;
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareMain() {
        return ParticleTypes.LAVA;
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareAccent() {
        return ParticleTypes.SMALL_FLAME;
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        burn(target, 4);
        Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        Fx.particles(level, ParticleTypes.LAVA, c, 12, 0.4, 0.1);
        Fx.particles(level, ParticleTypes.FLAME, c, 12, 0.4, 0.05);
        Fx.sound(level, c, SoundEvents.LAVA_POP, 0.9F, 0.9F);
        Fx.sound(level, c, SoundEvents.GRAVEL_BREAK, 0.9F, 0.6F);
        if (attacker instanceof Player owner) {
            for (LivingEntity e : Fx.enemiesAround(level, owner, c, 2.2)) {
                if (e != target) {
                    Fx.magic(owner, e, 3.0F);
                    burn(e, 3);
                }
            }
        }
    }

    @Override
    protected void aura(ServerLevel level, Player player) {
        Vec3 h = Fx.handPos(player);
        level.sendParticles(ParticleTypes.DRIPPING_LAVA, h.x, h.y + 0.2, h.z, Fx.n(1), 0.2, 0.2, 0.2, 0.0);
        level.sendParticles(ParticleTypes.SMALL_FLAME, h.x, h.y, h.z, Fx.n(2), 0.15, 0.2, 0.15, 0.01);
        if (level.random.nextInt(4) == 0) {
            level.sendParticles(ParticleTypes.SMOKE, h.x, h.y + 0.3, h.z, Fx.n(1), 0.1, 0.1, 0.1, 0.01);
        }
    }

    /** В руке: огнестойкость. */
    @Override
    protected void heldPassive(ServerLevel level, Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, true, false, true));
    }
}
