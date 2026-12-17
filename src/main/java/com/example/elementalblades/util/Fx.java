package com.example.elementalblades.util;

import com.example.elementalblades.item.ElementalSwordItem;
import com.example.elementalblades.network.ModNetwork;
import com.example.elementalblades.network.ScreenFxPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.List;

/** Общие помощники: частицы, звуки, поиск целей, урон. */
public final class Fx {
    private Fx() {
    }

    // ------------------------------------------------------------------ частицы

    /** Общий множитель количества частиц во всех эффектах мода (1.0 — как раньше). */
    public static final double PARTICLE_SCALE = 2.5;

    /** Масштабирует количество частиц на PARTICLE_SCALE (минимум 1, максимум 500 за вызов). */
    public static int n(int count) {
        return Math.max(1, Math.min(500, (int) Math.round(count * PARTICLE_SCALE)));
    }

    public static void particles(ServerLevel level, ParticleOptions type, Vec3 pos, int count, double spread, double speed) {
        level.sendParticles(type, pos.x, pos.y, pos.z, n(count), spread, spread, spread, speed);
    }

    /** Частицы, разлетающиеся из точки во все стороны (count не масштабируется: каждая — отдельный пакет). */
    public static void burst(ServerLevel level, ParticleOptions type, Vec3 pos, int count, double speed) {
        for (int i = 0; i < count; i++) {
            double x = level.random.nextGaussian();
            double y = level.random.nextGaussian();
            double z = level.random.nextGaussian();
            double len = Math.sqrt(x * x + y * y + z * z);
            if (len < 1.0E-4) {
                continue;
            }
            level.sendParticles(type, pos.x, pos.y, pos.z, 0, x / len, y / len, z / len, speed);
        }
    }

    /** Вертикальный столб частиц от base вверх на height. */
    public static void column(ServerLevel level, ParticleOptions type, Vec3 base, double height, double radius, int count) {
        level.sendParticles(type, base.x, base.y + height * 0.5, base.z, n(count), radius, height * 0.5, radius, 0.0);
    }

    /** Расширяющееся по земле кольцо частиц: радиус растёт от from до to за ticks тиков. */
    public static void expandingRing(ServerLevel level, ParticleOptions type, Vec3 center,
                                     double from, double to, int ticks, int points) {
        final int steps = Math.max(1, ticks);
        TaskScheduler.repeat(steps, 1, i -> {
            double r = from + (to - from) * (i + 1) / steps;
            ring(level, type, center, r, points, 0.0);
        });
    }

    /** Кольцо частиц в горизонтальной плоскости. */
    public static void ring(ServerLevel level, ParticleOptions type, Vec3 center, double radius, int points, double speed) {
        int total = n(points);
        for (int i = 0; i < total; i++) {
            double angle = Math.PI * 2.0 * i / total;
            level.sendParticles(type,
                    center.x + Math.cos(angle) * radius, center.y, center.z + Math.sin(angle) * radius,
                    1, 0.0, 0.0, 0.0, speed);
        }
    }

    /** Линия из частиц между двумя точками. */
    public static void line(ServerLevel level, ParticleOptions type, Vec3 from, Vec3 to, double step) {
        Vec3 delta = to.subtract(from);
        double length = delta.length();
        if (length < 0.001) {
            return;
        }
        Vec3 dir = delta.scale(1.0 / length);
        for (double t = 0.0; t <= length; t += step / 1.8) {
            Vec3 p = from.add(dir.scale(t));
            level.sendParticles(type, p.x, p.y, p.z, 2, 0.08, 0.08, 0.08, 0.0);
        }
    }

    // ------------------------------------------------------------------ звук

    public static void sound(Level level, Vec3 pos, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    // ------------------------------------------------------------------ экран (тряска камеры и вспышки)

    public static int argb(int a, int r, int g, int b) {
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /**
     * Тряска камеры и/или цветная вспышка экрана у всех игроков в радиусе radius от pos.
     * Сила падает с расстоянием. shake — амплитуда в градусах (0.5 слабо, 3 очень сильно),
     * flashArgb — ARGB, альфа = максимальная яркость вспышки. Нулевые значения отключают часть эффекта.
     */
    public static void screenFx(ServerLevel level, Vec3 pos, double radius,
                                float shake, int shakeTicks, int flashArgb, int flashTicks) {
        if ((shake <= 0.0F || shakeTicks <= 0) && ((flashArgb >>> 24) == 0 || flashTicks <= 0)) {
            return;
        }
        ModNetwork.CHANNEL.send(
                PacketDistributor.NEAR.with(() ->
                        new PacketDistributor.TargetPoint(pos.x, pos.y, pos.z, radius, level.dimension())),
                new ScreenFxPacket(pos.x, pos.y, pos.z, (float) radius, shake, shakeTicks, flashArgb, flashTicks));
    }

    public static void shake(ServerLevel level, Vec3 pos, double radius, float strength, int ticks) {
        screenFx(level, pos, radius, strength, ticks, 0, 0);
    }

    // ------------------------------------------------------------------ цели

    public static boolean isValidTarget(Player owner, LivingEntity entity) {
        if (entity == owner || !entity.isAlive() || entity.isSpectator()) {
            return false;
        }
        if (entity.isAlliedTo(owner)) {
            return false;
        }
        if (Summons.isSummonOf(owner, entity)) {
            return false;
        }
        if (entity instanceof TamableAnimal pet && pet.isOwnedBy(owner)) {
            return false;
        }
        return !(entity instanceof ArmorStand);
    }

    public static List<LivingEntity> enemiesAround(ServerLevel level, Player owner, Vec3 center, double radius) {
        AABB box = new AABB(center.x - radius, center.y - radius, center.z - radius,
                center.x + radius, center.y + radius, center.z + radius);
        double radiusSqr = radius * radius;
        return level.getEntitiesOfClass(LivingEntity.class, box,
                e -> isValidTarget(owner, e) && e.distanceToSqr(center) <= radiusSqr);
    }

    // ------------------------------------------------------------------ урон и движение

    /** Физический урон от имени игрока. */
    public static void hit(Player owner, LivingEntity target, float amount) {
        target.invulnerableTime = 0;
        target.hurt(owner.damageSources().playerAttack(owner), amount);
        mark(owner, target);
    }

    /** Магический урон от имени игрока. */
    public static void magic(Player owner, LivingEntity target, float amount) {
        target.invulnerableTime = 0;
        target.hurt(owner.damageSources().indirectMagic(owner, owner), amount);
        mark(owner, target);
    }

    /** Звуковой урон (как у вардена): игнорирует броню. Засчитывается игроку. */
    public static void sonic(Player owner, LivingEntity target, float amount) {
        target.invulnerableTime = 0;
        target.hurt(owner.damageSources().sonicBoom(owner), amount);
        mark(owner, target);
    }

    /** Подсветка противника, в которого попал скилл: свечение на 5 секунд и вспышка цвета оружия. */
    private static void mark(Player owner, LivingEntity target) {
        if (!target.isAlive()) {
            return;
        }
        boolean fresh = !target.hasEffect(MobEffects.GLOWING);
        target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, false, false, false));
        if (fresh && target.level() instanceof ServerLevel sl && owner.getMainHandItem().getItem() instanceof ElementalSwordItem sword) {
            Arcane.core(sl, target.position().add(0.0, target.getBbHeight() * 0.6, 0.0), 1.8F, sword.getThemeColor(), 10);
        }
    }

    /** Задать скорость и синхронизировать её с клиентом (важно для игроков). */
    public static void launch(Entity entity, Vec3 velocity) {
        entity.setDeltaMovement(velocity);
        entity.hurtMarked = true;
    }

    // ------------------------------------------------------------------ рывок

    /** Свободная точка впереди игрока для рывка: до maxDist блоков, не внутри стен. Null, если места нет. */
    public static Vec3 dashDestination(ServerLevel level, Player player, double maxDist) {
        Vec3 start = player.position();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(maxDist));

        BlockHitResult hit = level.clip(new ClipContext(eye, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double travel = hit.getType() == HitResult.Type.MISS
                ? maxDist
                : Math.max(0.0, eye.distanceTo(hit.getLocation()) - 0.7);

        for (double t = travel; t >= 1.5; t -= 0.5) {
            Vec3 candidate = eye.add(look.scale(t)).subtract(0.0, player.getEyeHeight(), 0.0);
            AABB moved = player.getBoundingBox().move(candidate.subtract(start));
            if (level.noCollision(player, moved)) {
                return candidate;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ прицел

    /**
     * Точка, на которую смотрит игрок: позиция существа, точка попадания в блок
     * либо (если ничего нет) верхняя поверхность земли под точкой на максимальной дальности.
     */
    public static Vec3 rayTarget(Player player, double range) {
        Level level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(range));

        BlockHitResult block = level.clip(new ClipContext(eye, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        boolean missed = block.getType() == HitResult.Type.MISS;
        Vec3 limit = missed ? end : block.getLocation();

        AABB box = player.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0);
        EntityHitResult entity = ProjectileUtil.getEntityHitResult(level, player, eye, limit, box,
                e -> !e.isSpectator() && e.isPickable() && e != player);
        if (entity != null) {
            return entity.getEntity().position();
        }
        if (missed) {
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING,
                    BlockPos.containing(end.x, end.y, end.z));
            return Vec3.atBottomCenterOf(top);
        }
        return block.getLocation();
    }

    /** Примерное положение меча в руке игрока (для ауры). */
    public static Vec3 handPos(Player player) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0, look.z).normalize();
        Vec3 right = flat.cross(new Vec3(0.0, 1.0, 0.0));
        double side = player.getMainArm() == HumanoidArm.RIGHT ? 1.0 : -1.0;
        return player.position()
                .add(0.0, player.getBbHeight() * 0.62, 0.0)
                .add(right.scale(0.4 * side))
                .add(flat.scale(0.45));
    }
}
