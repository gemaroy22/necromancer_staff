package com.example.elementalblades.item;

import com.example.elementalblades.util.Arcane;
import com.example.elementalblades.util.Fx;
import com.example.elementalblades.util.TaskScheduler;
import com.example.elementalblades.util.Visual;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Меч Тьмы: ПКМ — Теневой рывок, Shift+ПКМ — Бездна. */
public class DarkSwordItem extends ElementalSwordItem {
    public DarkSwordItem(Properties properties) {
        super(properties, 0xB04CE8, 70, 280, 240);
    }

    private static final int COLOR = 0xB04CE8;

    /** Теневой рывок: телепорт вперёд до 11 блоков, на пути остаются тени-двойники и X-разрезы. */
    @Override
    protected boolean primary(ServerLevel level, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        Vec3 start = player.position();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double maxDist = 11.0;
        Vec3 end = eye.add(look.scale(maxDist));

        BlockHitResult hit = level.clip(new ClipContext(eye, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double travel = hit.getType() == HitResult.Type.MISS
                ? maxDist
                : Math.max(0.0, eye.distanceTo(hit.getLocation()) - 0.7);

        // ищем свободное место для приземления, отступая назад по лучу
        Vec3 dest = null;
        for (double t = travel; t >= 1.5; t -= 0.5) {
            Vec3 candidate = eye.add(look.scale(t)).subtract(0.0, player.getEyeHeight(), 0.0);
            AABB moved = player.getBoundingBox().move(candidate.subtract(start));
            if (level.noCollision(player, moved)) {
                dest = candidate;
                break;
            }
        }
        if (dest == null) {
            return false;
        }

        Vec3 delta = dest.subtract(start);
        double length = delta.length();
        Vec3 dir = delta.scale(1.0 / length);

        // шлейф из теней вдоль пути
        for (double t = 0.0; t <= length; t += 0.35) {
            Vec3 p = start.add(dir.scale(t)).add(0.0, 0.9, 0.0);
            level.sendParticles(ParticleTypes.SQUID_INK, p.x, p.y, p.z, Fx.n(2), 0.2, 0.4, 0.2, 0.02);
            level.sendParticles(ParticleTypes.PORTAL, p.x, p.y, p.z, Fx.n(4), 0.3, 0.5, 0.3, 0.3);
            if (level.random.nextInt(4) == 0) {
                level.sendParticles(ParticleTypes.SCULK_SOUL, p.x, p.y, p.z, Fx.n(1), 0.2, 0.3, 0.2, 0.01);
            }
        }
        Fx.particles(level, ParticleTypes.SMOKE, start.add(0.0, 1.0, 0.0), 30, 0.4, 0.05);

        // 3D: тени-двойники застывают вдоль пути и растворяются по очереди
        afterimages(level, player, start, dest);
        // 3D: врата-печати в начале и конце, росчерки вдоль пути, столбы тьмы и вспышки
        Arcane.gate(level, start.add(0.0, 1.1, 0.0).add(dir.scale(0.8)), dir, 3.4F, COLOR, Arcane.GLYPH_DARK, 18);
        Arcane.gate(level, dest.add(0.0, 1.1, 0.0).subtract(dir.scale(0.8)), dir, 3.4F, COLOR, Arcane.GLYPH_DARK, 18);
        Arcane.slash(level, start.add(0.0, 1.0, 0.0), look, (float) length, 6.0F, 90.0F, Arcane.light(COLOR));
        Arcane.slash(level, start.add(0.0, 0.6, 0.0), look, (float) length, 5.0F, 0.0F, COLOR);
        Arcane.pillar(level, start, 10.0F, 2.4F, COLOR, 12);
        Arcane.pillar(level, dest, 12.0F, 2.8F, COLOR, 14);
        Arcane.impact(level, start, 5.0F, COLOR);
        Arcane.impact(level, dest, 6.0F, COLOR);

        // урон тем, кто стоял на пути
        AABB path = player.getBoundingBox().expandTowards(delta).inflate(1.3);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, path, t -> Fx.isValidTarget(player, t))) {
            Fx.hit(player, e, 8.0F);
            e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0));
            Fx.particles(level, ParticleTypes.SQUID_INK, e.position().add(0.0, e.getBbHeight() * 0.5, 0.0), 20, 0.3, 0.1);
        }

        Fx.sound(level, start, SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.6F);
        Fx.sound(level, start, SoundEvents.WITHER_SHOOT, 0.6F, 1.8F);
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 20, 0, true, false, false));
        serverPlayer.connection.teleport(dest.x, dest.y, dest.z, player.getYRot(), player.getXRot());
        player.fallDistance = 0.0F;
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 30, 1));
        Fx.sound(level, dest, SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.8F);
        Fx.sound(level, dest, SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.5F, 1.6F);
        Fx.particles(level, ParticleTypes.REVERSE_PORTAL, dest.add(0.0, 1.0, 0.0), 40, 0.4, 0.15);
        Fx.screenFx(level, dest, 14.0, 1.0F, 6, Fx.argb(80, 150, 40, 255), 7);
        return true;
    }

    /** Силуэты игрока из тёмного стекла (голова, торс с руками, ноги). */
    private static void afterimages(ServerLevel level, Player player, Vec3 start, Vec3 dest) {
        final Quaternionf yaw = new Quaternionf().rotationY((float) Math.toRadians(-player.getYRot()));
        for (int j = 0; j < 4; j++) {
            Vec3 pos = start.add(dest.subtract(start).scale((j + 1) / 5.0));
            final Visual head = Visual.block(level, Blocks.PURPLE_STAINED_GLASS, pos.add(0.0, 1.62, 0.0),
                    new Vector3f(0.5F, 0.5F, 0.5F), yaw);
            final Visual torso = Visual.block(level, Blocks.BLACK_STAINED_GLASS, pos.add(0.0, 1.05, 0.0),
                    new Vector3f(1.0F, 0.75F, 0.3F), yaw);
            final Visual legs = Visual.block(level, Blocks.BLACK_STAINED_GLASS, pos.add(0.0, 0.35, 0.0),
                    new Vector3f(0.5F, 0.7F, 0.3F), yaw);
            TaskScheduler.schedule(j * 2, () -> {
                head.shrinkAndRemove(8);
                torso.shrinkAndRemove(8);
                legs.shrinkAndRemove(8);
            });
        }
    }

    /** Два перекрещённых светящихся луча в плоскости, перпендикулярной взгляду. */
    private static void slash(ServerLevel level, Vec3 center, Vec3 look) {
        Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
        right = right.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : right.normalize();
        Vec3 up = right.cross(look).normalize();
        Vec3[] diagonals = {right.add(up).normalize(), right.subtract(up).normalize()};
        for (Vec3 d : diagonals) {
            Vec3 a = center.subtract(d.scale(1.8));
            Vec3 b = center.add(d.scale(1.8));
            Visual.beam(level, Blocks.PURPLE_CONCRETE, a, b, 0.1F).shrinkAndRemove(6);
            Visual.beam(level, Blocks.MAGENTA_STAINED_GLASS, a, b, 0.28F).shrinkAndRemove(8);
        }
    }

    /**
     * Бездна: чёрная дыра в точке прицела 2.5 секунды затягивает врагов и схлопывается взрывом.
     * Ядро, гало, орбитальное кольцо и обломки — настоящие блоки.
     */
    @Override
    protected boolean secondary(ServerLevel level, Player player) {
        final Vec3 c = Fx.rayTarget(player, 18.0).add(0.0, 1.2, 0.0);
        final double radius = 8.0;
        final int duration = 50;
        final int ringCount = 12;
        final int debrisCount = 8;

        Fx.sound(level, c, SoundEvents.ENDER_DRAGON_GROWL, 0.6F, 0.6F);
        Fx.sound(level, c, SoundEvents.END_PORTAL_SPAWN, 0.8F, 0.5F);

        // 3D: печать на земле и в небе, ядро с гало и наклонный аккреционный диск из звёздных следов
        final Vec3 floor = Arcane.ground(level, c.add(0.0, -1.0, 0.0));
        Arcane.groundSeal(level, floor, 8.0F, COLOR, Arcane.GLYPH_DARK, Arcane.WEB, duration + 4);
        Arcane.skySeal(level, floor, 9.0F, 7.0F, COLOR, duration + 4);
        final Vec3 tilted = new Vec3(0.25, 1.0, 0.1).normalize();
        Arcane.layer(level, Arcane.STREAKS, COLOR, c, Vec3.ZERO, tilted, 11.0F, 0.0F, 420.0F, duration);
        Arcane.layer(level, Arcane.RING, Arcane.light(COLOR), c, Vec3.ZERO, tilted, 8.5F, 0.0F, -300.0F, duration);
        Arcane.layer(level, Arcane.WEB, COLOR, c, Vec3.ZERO, tilted, 5.5F, 0.0F, 240.0F, duration);
        final Visual core = Visual.cube(level, Blocks.BLACK_CONCRETE, c, 0.4F);
        core.resize(2.4F, 2.4F, 2.4F, 8);
        final List<Visual> halo = Arcane.orb(level, c, 6.0F, COLOR, duration);
        // 3D: орбитальное кольцо и обломки
        final Visual[] ring = new Visual[ringCount];
        for (int r = 0; r < ringCount; r++) {
            ring[r] = Visual.cube(level, r % 3 == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN, c, 0.45F);
        }
        final Visual[] debris = new Visual[debrisCount];
        for (int d = 0; d < debrisCount; d++) {
            debris[d] = Visual.cube(level, d % 2 == 0 ? Blocks.BLACK_CONCRETE : Blocks.PURPLE_CONCRETE, c, 0.5F);
        }

        TaskScheduler.repeat(duration, 1, i -> {
            // ядро
            level.sendParticles(ParticleTypes.SQUID_INK, c.x, c.y, c.z, Fx.n(6), 0.25, 0.25, 0.25, 0.01);
            level.sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, Fx.n(5), 0.3, 0.3, 0.3, 0.02);

            // три закрученные спиральные руки
            for (int arm = 0; arm < 3; arm++) {
                for (int s = 0; s < 6; s++) {
                    double r = 0.8 + s * 1.0;
                    double angle = i * 0.35 - s * 0.5 + arm * (Math.PI * 2.0 / 3.0);
                    double x = c.x + Math.cos(angle) * r;
                    double z = c.z + Math.sin(angle) * r;
                    double y = c.y + Math.sin(angle * 2.0) * 0.3;
                    level.sendParticles(ParticleTypes.PORTAL, x, y, z, Fx.n(2), 0.1, 0.1, 0.1, 0.1);
                    if (s % 2 == 0) {
                        level.sendParticles(ParticleTypes.REVERSE_PORTAL, x, y, z, Fx.n(1), 0.1, 0.1, 0.1, 0.02);
                    }
                }
            }
            if (i % 12 == 0) {
                Fx.ring(level, ParticleTypes.SCULK_SOUL, c, radius * 0.8, 24, 0.0);
            }

            // 3D: вращение ядра, кольца и обломков (обновляем раз в 2 тика с интерполяцией)
            if (i % 2 == 0 && i < duration - 3) {
                core.spinTo(Visual.spin(i * 14.0F, 1.0F, 0.6F, 0.3F), 2);
                for (int r = 0; r < ringCount; r++) {
                    double a = i * 0.22 + r * (Math.PI * 2.0 / ringCount);
                    double rad = 4.2;
                    double tilt = 0.35;
                    Vec3 off = new Vec3(Math.cos(a) * rad,
                            -Math.sin(a) * rad * Math.sin(tilt),
                            Math.sin(a) * rad * Math.cos(tilt));
                    ring[r].animate(off, new Vector3f(0.45F, 0.45F, 0.45F), Visual.spin(i * 20.0F + r * 30.0F, 0.5F, 1.0F, 0.2F), 2);
                }
                double progress = (double) i / duration;
                for (int d = 0; d < debrisCount; d++) {
                    double a = i * 0.5 + d * (Math.PI * 2.0 / debrisCount);
                    double rad = 7.0 - 5.5 * progress;
                    float size = (float) (0.65 - 0.4 * progress);
                    Vec3 off = new Vec3(Math.cos(a) * rad, Math.sin(a * 1.7) * 1.2, Math.sin(a) * rad);
                    debris[d].animate(off, new Vector3f(size, size, size), Visual.spin(i * 25.0F + d * 40.0F, 1.0F, 0.3F, 0.6F), 2);
                }
            }
            if (i % 8 == 0) {
                Fx.sound(level, c, SoundEvents.WARDEN_HEARTBEAT, 1.5F, 0.7F);
                Fx.shake(level, c, 18.0, 0.5F, 8);
            }

            // притяжение и периодический урон
            for (LivingEntity e : Fx.enemiesAround(level, player, c, radius)) {
                Vec3 to = c.subtract(e.position().add(0.0, e.getBbHeight() * 0.5, 0.0));
                double dist = to.length();
                if (dist > 1.0) {
                    Vec3 pull = to.normalize().scale(Math.min(0.35, 0.12 + 0.6 / dist));
                    Fx.launch(e, e.getDeltaMovement().scale(0.5).add(pull));
                }
                if (i % 10 == 0) {
                    Fx.magic(player, e, 2.5F);
                    e.addEffect(new MobEffectInstance(MobEffects.WITHER, 40, 0));
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
                    e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
                }
            }

            // финальное схлопывание
            if (i == duration - 1) {
                core.shrinkAndRemove(3);
                for (Visual v : ring) {
                    v.shrinkAndRemove(3);
                }
                for (Visual v : debris) {
                    v.shrinkAndRemove(3);
                }
                collapse(level, player, c, radius);
            }
        });
        return true;
    }

    private static void collapse(ServerLevel level, Player player, Vec3 c, double radius) {
        Fx.sound(level, c, SoundEvents.GENERIC_EXPLODE, 1.5F, 0.5F);
        Fx.sound(level, c, SoundEvents.WARDEN_SONIC_BOOM, 1.5F, 0.8F);
        level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, Fx.n(3), 0.5, 0.5, 0.5, 0.0);
        Fx.particles(level, ParticleTypes.REVERSE_PORTAL, c, 120, 0.5, 0.9);
        Fx.particles(level, ParticleTypes.SQUID_INK, c, 60, 0.4, 0.5);
        Fx.particles(level, ParticleTypes.SMOKE, c, 40, 0.6, 0.15);
        Fx.ring(level, ParticleTypes.SMOKE, c, 3.0, 36, 0.05);
        Fx.screenFx(level, c, 48.0, 3.2F, 22, Fx.argb(170, 10, 0, 20), 16);

        // 3D: тёмные ударные волны и вертикальный выброс
        final Vec3 floor = Arcane.ground(level, c.add(0.0, -1.0, 0.0));
        Arcane.impact(level, floor, 16.0F, COLOR);
        Arcane.pillar(level, floor, 18.0F, 5.0F, COLOR, 16);
        Arcane.vortex(level, floor, 7.0F, 6.0F, COLOR, 24);
        Arcane.crystalBurst(level, floor, 12, 2.0F, 7.0F, 2.0F, 4.8F, COLOR, 32);
        Arcane.ring(level, floor, 2.0F, (float) (radius * 2.6), COLOR, 9);
        TaskScheduler.schedule(2, () -> Arcane.ring(level, floor, 2.0F, (float) (radius * 3.0), Arcane.light(COLOR), 10));

        for (LivingEntity e : Fx.enemiesAround(level, player, c, radius)) {
            Fx.magic(player, e, 12.0F);
            Vec3 away = e.position().subtract(c);
            away = new Vec3(away.x, 0.0, away.z).normalize();
            Fx.launch(e, away.scale(1.3).add(0.0, 0.5, 0.0));
        }
    }

    /** Жатва душ: 4 импульса высасывают жизнь из врагов вокруг и лечат тебя. */
    @Override
    protected boolean tertiary(ServerLevel level, Player player) {
        final double radius = 8.0;
        Vec3 start = player.position();

        Fx.sound(level, start, SoundEvents.SOUL_ESCAPE, 1.5F, 0.6F);
        Fx.sound(level, start, SoundEvents.WARDEN_HEARTBEAT, 1.5F, 0.8F);
        Fx.screenFx(level, start, 20.0, 0.8F, 10, Fx.argb(60, 80, 0, 120), 10);
        // 3D: жатвенная печать на земле (следует за тобой) и небесная печать
        final List<Visual> reapGround = Arcane.groundSeal(level, start, 8.0F, COLOR, Arcane.GLYPH_DARK, Arcane.SEAL, 28);
        final List<Visual> reapSky = Arcane.skySeal(level, start, 6.0F, 5.0F, COLOR, 28);

        TaskScheduler.repeat(4, 5, i -> {
            if (!player.isAlive() || player.level() != level) {
                return;
            }
            Vec3 me = player.position().add(0.0, 1.1, 0.0);
            for (Visual v : reapGround) {
                v.setAnchor(player.position().add(0.0, 0.05, 0.0));
            }
            for (Visual v : reapSky) {
                v.setAnchor(player.position());
            }
            Arcane.ring(level, player.position(), 2.0F, (float) (radius * 2.2), i % 2 == 0 ? COLOR : Arcane.light(COLOR), 7);
            int shown = 0;
            int healed = 0;
            for (LivingEntity e : Fx.enemiesAround(level, player, player.position(), radius)) {
                Vec3 from = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
                Fx.magic(player, e, 3.5F);
                e.addEffect(new MobEffectInstance(MobEffects.WITHER, 40, 0));
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0));
                Fx.particles(level, ParticleTypes.SCULK_SOUL, from, 4, 0.3, 0.02);

                if (shown < 8) { // не плодим слишком много сущностей-эффектов
                    shown++;
                    Visual.beam(level, Blocks.PURPLE_CONCRETE, from, me, 0.07F).shrinkAndRemove(5);
                    Arcane.impact(level, e.position(), 2.8F, COLOR);
                    Visual orb = Visual.cube(level, Blocks.CRYING_OBSIDIAN, from, 0.35F);
                    orb.animateTo(me, new Vector3f(0.2F, 0.2F, 0.2F), new Quaternionf(), 5);
                    orb.removeAfter(9);
                }
                if (healed < 4) {
                    healed++;
                    player.heal(1.0F);
                }
            }
            Fx.sound(level, player.position(), SoundEvents.SOUL_ESCAPE, 1.0F, 1.0F + i * 0.1F);
            Fx.shake(level, player.position(), 14.0, 0.6F, 5);
        });
        return true;
    }

    @Override
    protected int glyphModel() {
        return Arcane.GLYPH_DARK;
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareMain() {
        return ParticleTypes.PORTAL;
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareAccent() {
        return ParticleTypes.SCULK_SOUL;
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
        target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
        attacker.heal(1.0F);

        Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        Fx.particles(level, ParticleTypes.SMOKE, c, 12, 0.35, 0.05);
        Fx.particles(level, ParticleTypes.SCULK_SOUL, c, 3, 0.3, 0.02);
        Fx.particles(level, ParticleTypes.REVERSE_PORTAL, c, 10, 0.3, 0.2);
        Fx.sound(level, c, SoundEvents.SOUL_ESCAPE, 0.7F, 0.8F);
        Fx.sound(level, c, SoundEvents.WARDEN_ATTACK_IMPACT, 0.5F, 1.4F);
    }

    @Override
    protected void aura(ServerLevel level, Player player) {
        Vec3 h = Fx.handPos(player);
        level.sendParticles(ParticleTypes.PORTAL, h.x, h.y, h.z, Fx.n(3), 0.2, 0.3, 0.2, 0.3);
        level.sendParticles(ParticleTypes.SMOKE, h.x, h.y, h.z, Fx.n(1), 0.15, 0.2, 0.15, 0.01);
        if (level.random.nextInt(4) == 0) {
            level.sendParticles(ParticleTypes.SCULK_SOUL, h.x, h.y, h.z, Fx.n(1), 0.15, 0.2, 0.15, 0.01);
        }
    }

    /** В руке: ночное зрение в темноте. */
    @Override
    protected void heldPassive(ServerLevel level, Player player) {
        if (level.getMaxLocalRawBrightness(player.blockPosition()) < 5) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false, false));
        }
    }
}
