package com.example.elementalblades.item;

import com.example.elementalblades.util.Arcane;
import com.example.elementalblades.util.Fx;
import com.example.elementalblades.util.TaskScheduler;
import com.example.elementalblades.util.Visual;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Посох Природы: Терновый ряд, Древо жизни, Хватка леса.
 * Это посох, а не меч: ближний урон небольшой, главная сила — в скиллах.
 */
public class NatureStaffItem extends ElementalSwordItem {
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

    public NatureStaffItem(Properties properties) {
        super(properties, 1, -2.8F, 0x4CC84C, new int[] {70, 260, 220});
    }

    private static final int COLOR = 0x4CC84C;

    private static ParticleOptions leaves() {
        return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_LEAVES.defaultBlockState());
    }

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

    /** Столб, который быстро вырастает из земли вверх. */
    private static Visual grow(ServerLevel level, Block block, Vec3 base, float width, float height, int ticks) {
        Visual v = Visual.block(level, block, base.add(0.0, 0.05, 0.0),
                new Vector3f(width, 0.1F, width), new Quaternionf());
        v.animateTo(base.add(0.0, height / 2.0, 0.0), new Vector3f(width, height, width), new Quaternionf(), ticks);
        return v;
    }

    // ------------------------------------------------------------------ 1. Терновый ряд

    /** Терновый ряд: вперёд по земле вырастает ряд шипов, колет и обездвиживает врагов. */
    @Override
    protected boolean primary(ServerLevel level, Player player) {
        final Vec3 look = player.getLookAngle();
        Vec3 flatRaw = new Vec3(look.x, 0.0, look.z).normalize();
        final Vec3 flat = flatRaw.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flatRaw;
        final Vec3 side = flat.cross(UP);
        final Vec3 feet = player.position();
        final Set<LivingEntity> hit = new HashSet<>();

        Fx.sound(level, feet, SoundEvents.GRASS_BREAK, 1.5F, 0.6F);
        Fx.sound(level, feet, SoundEvents.WOOD_BREAK, 1.2F, 0.7F);
        Fx.sound(level, feet, SoundEvents.ENDER_DRAGON_FLAP, 0.8F, 1.4F);
        Fx.screenFx(level, feet, 14.0, 0.6F, 8, Fx.argb(40, 90, 220, 90), 6);
        // 3D: зелёная печать под ногами, волна-кольцо и вспышка
        Arcane.groundSeal(level, feet, 3.2F, COLOR, Arcane.GLYPH_NATURE, Arcane.SEAL, 24);
        Arcane.ring(level, feet, 1.5F, 10.0F, COLOR, 8);
        Arcane.impact(level, feet, 4.0F, COLOR);

        TaskScheduler.repeat(11, 1, i -> {
            if (!player.isAlive() || player.level() != level) {
                return;
            }
            double dist = 1.8 + i * 1.0;
            Vec3 line = feet.add(flat.scale(dist));
            for (int k = -1; k <= 1; k++) {
                Vec3 base = ground(level, line.add(side.scale(k * 1.0)));
                float height = k == 0 ? 2.4F : 1.5F + level.random.nextFloat() * 0.6F;
                thorn(level, base, height);
                if (k == 0) {
                    Arcane.pillar(level, base, height + 1.4F, 1.3F, COLOR, 9);
                    if (i % 3 == 0) {
                        Arcane.impact(level, base, 3.0F, COLOR);
                    }
                }
            }
            Vec3 center = line.add(0.0, 1.0, 0.0);
            level.sendParticles(leaves(), center.x, center.y, center.z, Fx.n(10), 0.8, 0.6, 0.8, 0.1);
            if (i % 2 == 0) {
                Fx.sound(level, line, SoundEvents.GRASS_BREAK, 1.0F, 0.8F + i * 0.04F);
            }
            for (LivingEntity e : Fx.enemiesAround(level, player, center, 1.9)) {
                if (hit.add(e)) {
                    Fx.hit(player, e, 8.0F);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 4));
                    Fx.launch(e, new Vec3(0.0, 0.5, 0.0));
                    Fx.particles(level, leaves(), e.position().add(0.0, e.getBbHeight() * 0.5, 0.0), 20, 0.4, 0.1);
                    Fx.sound(level, e.position(), SoundEvents.WOOD_BREAK, 1.0F, 1.1F);
                }
            }
        });
        return true;
    }

    private static void thorn(ServerLevel level, Vec3 base, float height) {
        final Visual stem = grow(level, Blocks.MOSS_BLOCK, base, 0.4F, height, 3);
        final Visual tip = Visual.block(level, Blocks.BONE_BLOCK, base.add(0.0, 0.1, 0.0),
                new Vector3f(0.2F, 0.2F, 0.2F), new Quaternionf());
        tip.animateTo(base.add(0.0, height + 0.15, 0.0), new Vector3f(0.28F, 0.5F, 0.28F), new Quaternionf(), 3);
        TaskScheduler.schedule(12, () -> {
            stem.shrinkAndRemove(5);
            tip.shrinkAndRemove(5);
        });
    }

    // ------------------------------------------------------------------ 2. Древо жизни

    /** Древо жизни: впереди вырастает огромное дерево, 5 секунд лечит игроков рядом и травит врагов. */
    @Override
    protected boolean secondary(ServerLevel level, Player player) {
        final int duration = 100;
        final double radius = 6.0;
        final Vec3 look = player.getLookAngle();
        Vec3 flatRaw = new Vec3(look.x, 0.0, look.z).normalize();
        final Vec3 flat = flatRaw.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flatRaw;
        final Vec3 base = ground(level, player.position().add(flat.scale(3.5)));

        Fx.sound(level, base, SoundEvents.GRASS_BREAK, 1.5F, 0.5F);
        Fx.sound(level, base, SoundEvents.WOOD_PLACE, 1.5F, 0.5F);
        Fx.sound(level, base, SoundEvents.ENDER_DRAGON_GROWL, 0.6F, 1.6F);
        Fx.screenFx(level, base, 18.0, 1.0F, 10, Fx.argb(55, 110, 230, 110), 8);

        // 3D: огромная печать с иероглифом, небесная печать и сияющий шар над кроной
        Arcane.groundSeal(level, base, (float) (radius * 1.05), COLOR, Arcane.GLYPH_NATURE, Arcane.WEB, duration + 6);
        Arcane.skySeal(level, base, 9.0F, 5.5F, COLOR, duration + 6);
        Arcane.pillar(level, base, 11.0F, 3.0F, COLOR, duration);
        Arcane.orb(level, base.add(0.0, 8.0, 0.0), 2.6F, Arcane.light(COLOR), duration);
        Arcane.impact(level, base, 8.0F, COLOR);
        Arcane.ring(level, base, 2.0F, (float) (radius * 2.0), COLOR, 9);

        // 3D: ствол вырастает, затем разворачивается крона из трёх ярусов
        final List<Visual> parts = new ArrayList<>();
        parts.add(grow(level, Blocks.OAK_LOG, base, 0.9F, 4.4F, 14));
        final float[][] crowns = {{4.5F, 5.4F, 1.8F}, {5.7F, 4.0F, 1.5F}, {6.7F, 2.2F, 1.2F}};
        for (float[] c : crowns) {
            final Visual crown = Visual.block(level, Blocks.OAK_LEAVES, base.add(0.0, c[0], 0.0),
                    new Vector3f(0.2F, 0.2F, 0.2F), new Quaternionf());
            parts.add(crown);
            final float w = c[1];
            final float h = c[2];
            TaskScheduler.schedule(8, () -> crown.animate(Vec3.ZERO, new Vector3f(w, h, w), new Quaternionf(), 14));
        }
        final int blossomCount = 6;
        final Visual[] blossoms = new Visual[blossomCount];

        TaskScheduler.repeat(duration, 1, i -> {
            if (i == 24) {
                for (int g = 0; g < blossomCount; g++) {
                    blossoms[g] = Visual.cube(level, Blocks.FLOWERING_AZALEA_LEAVES, base.add(0.0, 4.5, 0.0), 0.2F);
                }
            }
            if (i == duration - 1) {
                for (Visual v : parts) {
                    v.shrinkAndRemove(6);
                }
                for (Visual v : blossoms) {
                    if (v != null) {
                        v.shrinkAndRemove(6);
                    }
                }
            }
            if (blossoms[0] != null && i % 4 == 0 && i > 26 && i < duration - 8) {
                for (int g = 0; g < blossomCount; g++) {
                    double theta = i * 0.08 + g * (Math.PI * 2.0 / blossomCount);
                    double rad = 2.3 + (g % 2) * 0.5;
                    blossoms[g].animateTo(base.add(Math.cos(theta) * rad, 4.6 + (g % 3) * 0.5, Math.sin(theta) * rad),
                            new Vector3f(0.7F, 0.7F, 0.7F), Visual.spin(i * 9.0F + g * 40.0F, 0.3F, 1.0F, 0.2F), 4);
                }
            }
            if (i % 3 == 0 && i < duration - 6) {
                level.sendParticles(leaves(), base.x, base.y + 5.0, base.z, Fx.n(4), 2.4, 0.4, 2.4, 0.02);
            }
            if (i % 20 == 5) {
                pulse(level, player, base, radius);
            }
        });
        return true;
    }

    private static void pulse(ServerLevel level, Player owner, Vec3 base, double radius) {
        Fx.sound(level, base, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 0.7F);
        Fx.sound(level, base, SoundEvents.GRASS_BREAK, 0.8F, 1.3F);
        Arcane.ring(level, base.add(0.0, 0.1, 0.0), 2.0F, (float) (radius * 2.0), Arcane.light(COLOR), 8);
        Arcane.impact(level, base, 5.0F, COLOR);
        Fx.ring(level, ParticleTypes.HAPPY_VILLAGER, base.add(0.0, 0.3, 0.0), radius, 28, 0.0);

        // лечим игроков в радиусе (себя и других)
        Vec3 c = base.add(0.0, 1.0, 0.0);
        AABB box = new AABB(c.x - radius, c.y - radius, c.z - radius, c.x + radius, c.y + radius, c.z + radius);
        List<Player> allies = level.getEntitiesOfClass(Player.class, box,
                p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(c) <= radius * radius);
        for (Player ally : allies) {
            ally.heal(3.0F);
            ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 1));
            Fx.particles(level, ParticleTypes.HAPPY_VILLAGER, ally.position().add(0.0, 1.0, 0.0), 12, 0.4, 0.0);
        }
        // враги (не игроки) — яд и замедление
        for (LivingEntity e : Fx.enemiesAround(level, owner, c, radius)) {
            if (e instanceof Player) {
                continue;
            }
            Fx.magic(owner, e, 2.0F);
            e.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0));
        }
    }

    // ------------------------------------------------------------------ 3. Хватка леса

    /** Хватка леса: в точке прицела лозы обвивают врагов на 4 секунды, затем цветок взрывается. */
    @Override
    protected boolean tertiary(ServerLevel level, Player player) {
        final Vec3 target = Fx.rayTarget(player, 24.0);
        final double radius = 5.0;
        final int duration = 80;
        final int vinesPerEnemy = 6;

        Fx.sound(level, target, SoundEvents.GRASS_BREAK, 1.5F, 0.5F);
        Fx.sound(level, target, SoundEvents.WOOD_PLACE, 1.5F, 0.6F);
        Fx.screenFx(level, target, 26.0, 0.8F, 10, 0, 0);

        // 3D: печать-клетка на земле и звёздное небо над ней
        Arcane.groundSeal(level, target, (float) (radius * 1.1), COLOR, Arcane.GLYPH_NATURE, Arcane.STAR, duration + 4);
        Arcane.skySeal(level, target, 7.0F, 4.5F, COLOR, duration + 4);
        Arcane.ring(level, target, 2.0F, (float) (radius * 2.2), COLOR, 7);

        // 3D: клетка из 10 стволов-лоз по краю круга и мховый ковёр внутри
        final List<Visual> scenery = new ArrayList<>();
        for (int k = 0; k < 10; k++) {
            double a = k * Math.PI * 2.0 / 10.0;
            Vec3 base = ground(level, target.add(Math.cos(a) * (radius - 0.4), 0.0, Math.sin(a) * (radius - 0.4)));
            scenery.add(grow(level, k % 2 == 0 ? Blocks.MOSS_BLOCK : Blocks.SPRUCE_LOG, base,
                    0.35F, 2.6F + (k % 3) * 0.5F, 6));
        }
        Visual carpet = Visual.disc(level, Blocks.MOSS_BLOCK, target.add(0.0, 0.06, 0.0), 1.0F, 0.05F, UP, 0.0F);
        carpet.resize((float) (radius * 2.0), 0.05F, (float) (radius * 2.0), 8);
        scenery.add(carpet);

        // враги, попавшие в круг, обвиты лозами (по 6 стеблей на каждого)
        final List<LivingEntity> caught = new ArrayList<>();
        final List<Visual> wraps = new ArrayList<>();
        for (LivingEntity e : Fx.enemiesAround(level, player, target, radius)) {
            if (caught.size() >= 8) {
                break;
            }
            caught.add(e);
            float h = Math.max(e.getBbHeight(), 1.0F) + 0.4F;
            double r = Math.max(e.getBbWidth(), 0.6F) * 0.5 + 0.25;
            for (int k = 0; k < vinesPerEnemy; k++) {
                double a = k * Math.PI * 2.0 / vinesPerEnemy + 0.4;
                Visual vine = Visual.block(level, Blocks.MOSS_BLOCK, e.position(),
                        new Vector3f(0.15F, 0.15F, 0.15F), new Quaternionf());
                vine.animate(new Vec3(Math.cos(a) * r, h / 2.0, Math.sin(a) * r),
                        new Vector3f(0.22F, h, 0.22F), Visual.spin(k * 20.0F, 0.0F, 1.0F, 0.0F), 5);
                wraps.add(vine);
            }
            Fx.sound(level, e.position(), SoundEvents.GRASS_BREAK, 1.0F, 0.7F);
        }

        TaskScheduler.repeat(duration, 1, i -> {
            for (int n = 0; n < caught.size(); n++) {
                LivingEntity e = caught.get(n);
                if (!e.isAlive()) {
                    continue;
                }
                if (i % 10 == 0) {
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 6));
                }
                Vec3 m = e.getDeltaMovement();
                Fx.launch(e, new Vec3(m.x * 0.2, Math.min(m.y, 0.0), m.z * 0.2));
                if (i % 2 == 0) {
                    for (int k = 0; k < vinesPerEnemy; k++) {
                        wraps.get(n * vinesPerEnemy + k).setAnchor(e.position());
                    }
                }
                if (i % 20 == 10) {
                    Fx.magic(player, e, 2.0F);
                    e.addEffect(new MobEffectInstance(MobEffects.POISON, 40, 0));
                    Fx.particles(level, leaves(), e.position().add(0.0, e.getBbHeight() * 0.5, 0.0), 12, 0.4, 0.05);
                }
            }
            if (i % 5 == 0) {
                double ox = (level.random.nextDouble() - 0.5) * radius * 1.6;
                double oz = (level.random.nextDouble() - 0.5) * radius * 1.6;
                level.sendParticles(leaves(), target.x + ox, target.y + 0.5, target.z + oz, Fx.n(6), 0.3, 0.5, 0.3, 0.05);
            }
            if (i % 20 == 0) {
                Fx.sound(level, target, SoundEvents.GRASS_BREAK, 1.0F, 0.6F);
            }
            if (i == duration - 1) {
                for (Visual v : scenery) {
                    v.shrinkAndRemove(5);
                }
                for (Visual v : wraps) {
                    v.shrinkAndRemove(5);
                }
                bloom(level, player, target, caught);
            }
        });
        return true;
    }

    /** Финал хватки: на земле распускается цветок и взрывается лепестками. */
    private static void bloom(ServerLevel level, Player player, Vec3 target, List<LivingEntity> caught) {
        Fx.sound(level, target, SoundEvents.GENERIC_EXPLODE, 1.0F, 1.5F);
        Fx.sound(level, target, SoundEvents.GRASS_BREAK, 2.0F, 0.5F);
        Fx.sound(level, target, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 1.2F);
        Fx.screenFx(level, target, 30.0, 1.6F, 12, Fx.argb(80, 120, 235, 110), 8);
        Fx.particles(level, leaves(), target.add(0.0, 1.0, 0.0), 70, 2.0, 0.25);
        Fx.particles(level, ParticleTypes.HAPPY_VILLAGER, target.add(0.0, 1.0, 0.0), 30, 2.0, 0.1);

        // 3D: вспышка, столб света, вихрь лепестков и кристаллы-ростки
        Arcane.impact(level, target, 11.0F, COLOR);
        Arcane.pillar(level, target, 13.0F, 4.0F, COLOR, 14);
        Arcane.vortex(level, target, 6.0F, 4.6F, COLOR, 20);
        Arcane.crystalBurst(level, target, 10, 0.5F, 4.5F, 2.0F, 4.0F, COLOR, 30);
        Arcane.ring(level, target, 2.0F, 13.0F, Arcane.light(COLOR), 8);

        // 3D: лепестки-кубики разлетаются фонтаном
        for (int k = 0; k < 10; k++) {
            double a = level.random.nextDouble() * Math.PI * 2.0;
            double d = 1.0 + level.random.nextDouble() * 2.5;
            Visual petal = Visual.cube(level, Blocks.FLOWERING_AZALEA_LEAVES, target.add(0.0, 0.5, 0.0), 0.3F);
            petal.animateTo(target.add(Math.cos(a) * d, 1.8 + level.random.nextDouble() * 2.0, Math.sin(a) * d),
                    new Vector3f(0.7F, 0.7F, 0.7F), Visual.spin(level.random.nextFloat() * 360.0F, 1.0F, 0.5F, 0.2F), 8);
            petal.removeAfter(11);
        }

        for (LivingEntity e : caught) {
            if (e.isAlive()) {
                Fx.magic(player, e, 6.0F);
                Fx.launch(e, new Vec3(0.0, 0.7, 0.0));
                Fx.particles(level, ParticleTypes.HAPPY_VILLAGER, e.position().add(0.0, e.getBbHeight() * 0.5, 0.0),
                        10, 0.4, 0.0);
            }
        }
    }

    // ------------------------------------------------------------------ пассивки

    @Override
    protected int glyphModel() {
        return Arcane.GLYPH_NATURE;
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareMain() {
        return leaves();
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareAccent() {
        return ParticleTypes.HAPPY_VILLAGER;
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        target.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
        Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        Fx.particles(level, leaves(), c, 18, 0.4, 0.1);
        Fx.particles(level, ParticleTypes.HAPPY_VILLAGER, c, 6, 0.4, 0.0);
        Fx.sound(level, c, SoundEvents.GRASS_BREAK, 0.9F, 1.2F);
        Fx.sound(level, c, SoundEvents.WOOD_BREAK, 0.6F, 1.5F);
    }

    @Override
    protected void aura(ServerLevel level, Player player) {
        Vec3 h = Fx.handPos(player);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, h.x, h.y, h.z, Fx.n(1), 0.2, 0.25, 0.2, 0.0);
        if (level.random.nextInt(3) == 0) {
            level.sendParticles(leaves(), h.x, h.y, h.z, Fx.n(2), 0.2, 0.2, 0.2, 0.02);
        }
    }

    /** В руке: Регенерация I. */
    @Override
    protected void heldPassive(ServerLevel level, Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, false, true));
    }
}
