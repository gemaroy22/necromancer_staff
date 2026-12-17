package com.example.elementalblades.util;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import com.example.elementalblades.item.ModItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Серверный 3D-эффект на базе display-сущностей Minecraft 1.19.4+ (block_display / item_display).
 * Это настоящие блоки и предметы, которые можно масштабировать, вращать и плавно двигать
 * (клиент сам интерполирует анимацию), поэтому для них не нужен клиентский рендерер.
 *
 * Все размеры — в блоках. Блочный дисплей "центрируется": центр куба = переданная точка.
 * Сущность-"якорь" можно переносить (setAnchor), а положение внутри якоря задаётся смещением.
 */
public final class Visual {
    public static final String FX_TAG = "elementalblades_fx";

    /** Живые эффекты. Нужны, чтобы убрать их при остановке сервера и не оставлять мусор в мире. */
    static final Map<UUID, Entity> ACTIVE = new HashMap<>();

    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

    private final ServerLevel level;
    private final Entity entity; // null, если создать сущность не удалось
    private final boolean cube;
    private final long spawnTime;
    private Vec3 offset;
    private Vector3f scale;
    private Quaternionf rot;

    private Visual(ServerLevel level, Entity entity, boolean cube, Vector3f scale, Quaternionf rot) {
        this.level = level;
        this.entity = entity;
        this.cube = cube;
        this.spawnTime = level.getGameTime();
        this.offset = Vec3.ZERO;
        this.scale = new Vector3f(scale);
        this.rot = new Quaternionf(rot);
    }

    // ------------------------------------------------------------------ создание

    public static Visual block(ServerLevel level, Block block, Vec3 center, Vector3f scale, Quaternionf rot) {
        return spawn(level, EntityType.BLOCK_DISPLAY, center, true, scale, rot,
                tag -> tag.put("block_state", NbtUtils.writeBlockState(block.defaultBlockState())));
    }

    public static Visual cube(ServerLevel level, Block block, Vec3 center, float size) {
        return block(level, block, center, new Vector3f(size, size, size), new Quaternionf());
    }

    public static Visual item(ServerLevel level, ItemStack stack, Vec3 center, float size, Quaternionf rot) {
        return spawn(level, EntityType.ITEM_DISPLAY, center, false, new Vector3f(size, size, size), rot, tag -> {
            tag.put("item", stack.save(new CompoundTag()));
            tag.putString("item_display", "fixed");
        });
    }

    /**
     * Светящийся эффект-спрайт (магическая печать, луч, кристалл...). model — номер узора (см. Arcane),
     * color — RGB-цвет свечения. Плоские узоры лежат в плоскости XZ (нормаль = +Y), размер задаёт scale (x, 1, z).
     */
    public static Visual sprite(ServerLevel level, int model, int color, Vec3 center, Vector3f scale, Quaternionf rot) {
        final ItemStack stack = new ItemStack(ModItems.FX.get());
        stack.getOrCreateTag().putInt("CustomModelData", model);
        stack.getOrCreateTag().putInt("fxColor", color & 0xFFFFFF);
        return spawn(level, EntityType.ITEM_DISPLAY, center, false, scale, rot, tag -> {
            tag.put("item", stack.save(new CompoundTag()));
            tag.putString("item_display", "fixed");
        });
    }

    /**
     * Спрайт, который всегда повёрнут лицом к игроку (billboard). Узор должен лежать в плоскости XY
     * (вертикальные узоры вроде RAYS); поворот rot вращает его в плоскости экрана.
     */
    public static Visual billboard(ServerLevel level, int model, int color, Vec3 center, Vector3f scale, Quaternionf rot) {
        final ItemStack stack = new ItemStack(ModItems.FX.get());
        stack.getOrCreateTag().putInt("CustomModelData", model);
        stack.getOrCreateTag().putInt("fxColor", color & 0xFFFFFF);
        return spawn(level, EntityType.ITEM_DISPLAY, center, false, scale, rot, tag -> {
            tag.put("item", stack.save(new CompoundTag()));
            tag.putString("item_display", "fixed");
            tag.putString("billboard", "center");
        });
    }

    /** Плоский диск (тонкая плита), плоскость которой перпендикулярна normal. twist — поворот вокруг нормали. */
    public static Visual disc(ServerLevel level, Block block, Vec3 center, float diameter, float thickness,
                              Vec3 normal, float twist) {
        Quaternionf q = facing(normal).rotateY(twist);
        return block(level, block, center, new Vector3f(diameter, thickness, diameter), q);
    }

    /** Тонкий луч между двумя точками. */
    public static Visual beam(ServerLevel level, Block block, Vec3 from, Vec3 to, float thickness) {
        Vec3 d = to.subtract(from);
        float length = (float) Math.max(d.length(), 0.01);
        return block(level, block, from.add(to).scale(0.5), new Vector3f(thickness, length, thickness), facing(d));
    }

    /** Расширяющаяся волна по земле (две плиты под углом 45° дают "звезду"), исчезает сама. */
    public static void ringPulse(ServerLevel level, Block block, Vec3 center, float from, float to, int ticks) {
        for (int k = 0; k < 2; k++) {
            Visual v = disc(level, block, center, from, 0.06F, UP, k * (float) (Math.PI / 4.0));
            v.resize(to, 0.06F, to, ticks);
            v.removeAfter(ticks + 3);
        }
        // частицы того же материала расходятся вместе с волной
        BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, block.defaultBlockState());
        Fx.expandingRing(level, dust, center.add(0.0, 0.1, 0.0), from * 0.5, to * 0.5, Math.max(ticks, 2),
                10 + (int) (to * 3.0));
        Fx.particles(level, dust, center.add(0.0, 0.3, 0.0), 14, Math.max(0.4, from * 0.4), 0.12);
    }

    /** Зигзагообразная молния-дуга из светящихся лучей. Живёт ~5 тиков. */
    public static void lightning(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        double len = d.length();
        if (len < 0.2) {
            return;
        }
        int segments = Math.max(2, Math.min(5, (int) (len / 2.2)));
        Vec3 previous = from;
        for (int s = 1; s <= segments; s++) {
            Vec3 next = to;
            if (s < segments) {
                next = from.add(d.scale((double) s / segments)).add(
                        (level.random.nextDouble() - 0.5) * 1.0,
                        (level.random.nextDouble() - 0.5) * 1.0,
                        (level.random.nextDouble() - 0.5) * 1.0);
            }
            beam(level, Blocks.WHITE_CONCRETE, previous, next, 0.07F).shrinkAndRemove(3);
            beam(level, Blocks.YELLOW_STAINED_GLASS, previous, next, 0.24F).shrinkAndRemove(4);
            Fx.line(level, ParticleTypes.ELECTRIC_SPARK, previous, next, 0.5);
            previous = next;
        }
        Fx.burst(level, ParticleTypes.ELECTRIC_SPARK, to, 10, 0.35);
        Fx.burst(level, ParticleTypes.ELECTRIC_SPARK, from, 6, 0.25);
    }

    // ------------------------------------------------------------------ вращения

    /** Поворот, переводящий ось +Y в направление dir. */
    public static Quaternionf facing(Vec3 dir) {
        Vector3f to = new Vector3f((float) dir.x, (float) dir.y, (float) dir.z);
        if (to.lengthSquared() < 1.0E-6F) {
            return new Quaternionf();
        }
        to.normalize();
        return new Quaternionf().rotationTo(new Vector3f(0.0F, 1.0F, 0.0F), to);
    }

    /** Поворот на degrees градусов вокруг произвольной оси. */
    public static Quaternionf spin(float degrees, float ax, float ay, float az) {
        Vector3f axis = new Vector3f(ax, ay, az);
        if (axis.lengthSquared() < 1.0E-6F) {
            return new Quaternionf();
        }
        axis.normalize();
        return new Quaternionf().rotationAxis((float) Math.toRadians(degrees), axis.x, axis.y, axis.z);
    }

    // ------------------------------------------------------------------ анимация

    /**
     * Плавно перейти к новому состоянию за ticks тиков (минимум 2).
     * offset — положение центра относительно якоря. Если вызвать сразу после создания,
     * анимация автоматически откладывается на 2 тика, чтобы клиент успел получить стартовый кадр.
     */
    public Visual animate(Vec3 offset, Vector3f scale, Quaternionf rot, int ticks) {
        if (dead()) {
            return this;
        }
        this.offset = offset;
        this.scale = new Vector3f(scale);
        this.rot = new Quaternionf(rot);
        final CompoundTag transform = transformTag();
        final int duration = Math.max(ticks, 2);
        int wait = pendingDelay();
        if (wait > 0) {
            TaskScheduler.schedule(wait, () -> applyTransform(transform, duration));
        } else {
            applyTransform(transform, duration);
        }
        return this;
    }

    /** То же, но цель задана в мировых координатах. */
    public Visual animateTo(Vec3 worldCenter, Vector3f scale, Quaternionf rot, int ticks) {
        if (dead()) {
            return this;
        }
        return animate(worldCenter.subtract(entity.position()), scale, rot, ticks);
    }

    /** Изменить размер, оставив центр и поворот. */
    public Visual resize(float sx, float sy, float sz, int ticks) {
        return animate(offset, new Vector3f(sx, sy, sz), rot, ticks);
    }

    /** Повернуть, оставив центр и размер. */
    public Visual spinTo(Quaternionf newRot, int ticks) {
        return animate(offset, scale, newRot, ticks);
    }

    /** Перенести якорь (сама сущность следует за точкой; смещение внутри якоря не меняется). */
    public Visual setAnchor(Vec3 pos) {
        if (!dead()) {
            entity.setPos(pos.x, pos.y, pos.z);
        }
        return this;
    }

    public Vec3 anchor() {
        return entity == null ? Vec3.ZERO : entity.position();
    }

    // ------------------------------------------------------------------ удаление

    public void remove() {
        if (entity == null) {
            return;
        }
        ACTIVE.remove(entity.getUUID());
        if (!entity.isRemoved()) {
            entity.discard();
        }
    }

    public void removeAfter(int ticks) {
        TaskScheduler.schedule(ticks, this::remove);
    }

    /** Схлопнуть до точки за ticks тиков и удалить. */
    public void shrinkAndRemove(int ticks) {
        if (dead()) {
            return;
        }
        int duration = Math.max(ticks, 2);
        resize(0.01F, 0.01F, 0.01F, duration);
        removeAfter(pendingDelay() + duration + 1);
    }

    public boolean isAlive() {
        return !dead();
    }

    // ------------------------------------------------------------------ внутреннее

    private boolean dead() {
        return entity == null || entity.isRemoved();
    }

    private int pendingDelay() {
        return (int) Math.max(0L, 2L - (level.getGameTime() - spawnTime));
    }

    private static Visual spawn(ServerLevel level, EntityType<?> type, Vec3 anchor, boolean cube,
                                Vector3f scale, Quaternionf rot, Consumer<CompoundTag> content) {
        Entity entity = type.create(level);
        Visual visual = new Visual(level, entity, cube, scale, rot);
        if (entity == null) {
            return visual;
        }
        CompoundTag tag = entity.saveWithoutId(new CompoundTag());

        ListTag pos = new ListTag();
        pos.add(DoubleTag.valueOf(anchor.x));
        pos.add(DoubleTag.valueOf(anchor.y));
        pos.add(DoubleTag.valueOf(anchor.z));
        tag.put("Pos", pos);

        tag.put("transformation", visual.transformTag());
        tag.putInt("interpolation_duration", 0);
        tag.putFloat("view_range", 3.0F);

        CompoundTag light = new CompoundTag();
        light.putInt("block", 15);
        light.putInt("sky", 15);
        tag.put("brightness", light); // светится в темноте

        content.accept(tag);

        entity.load(tag);
        entity.addTag(FX_TAG);
        entity.setInvulnerable(true);
        ACTIVE.put(entity.getUUID(), entity);
        level.addFreshEntity(entity);
        return visual;
    }

    private void applyTransform(CompoundTag transform, int duration) {
        if (dead()) {
            return;
        }
        UUID uuid = entity.getUUID();
        CompoundTag tag = entity.saveWithoutId(new CompoundTag());
        tag.put("transformation", transform.copy());
        tag.putInt("interpolation_duration", duration);
        tag.putInt("start_interpolation", -1); // начать сейчас
        entity.load(tag);
        entity.setUUID(uuid);
    }

    /** Преобразование: translation + left_rotation * scale. Для блоков центрируем куб вокруг offset. */
    private CompoundTag transformTag() {
        float tx = (float) offset.x;
        float ty = (float) offset.y;
        float tz = (float) offset.z;
        if (cube) {
            Vector3f half = new Vector3f(scale).mul(0.5F);
            rot.transform(half);
            tx -= half.x;
            ty -= half.y;
            tz -= half.z;
        }
        CompoundTag t = new CompoundTag();
        t.put("left_rotation", floats(rot.x, rot.y, rot.z, rot.w));
        t.put("right_rotation", floats(0.0F, 0.0F, 0.0F, 1.0F));
        t.put("scale", floats(scale.x, scale.y, scale.z));
        t.put("translation", floats(tx, ty, tz));
        return t;
    }

    private static ListTag floats(float... values) {
        ListTag list = new ListTag();
        for (float v : values) {
            list.add(FloatTag.valueOf(v));
        }
        return list;
    }
}
