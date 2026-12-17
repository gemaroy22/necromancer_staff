package com.example.elementalblades.util;

import com.example.elementalblades.ElementalBlades;
import net.minecraft.core.particles.ParticleTypes;
import com.example.elementalblades.item.NecromancerStaffItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Призванные существа (нежить посоха некроманта).
 * Слушаются владельца, не бьют его и друг друга, не роняют добычу и опыт, исчезают по таймеру
 * и не переживают перезапуск сервера.
 */
@Mod.EventBusSubscriber(modid = ElementalBlades.MODID)
public final class Summons {
    public static final String TAG = "elementalblades_summon";
    private static final String OWNER_PREFIX = "ebowner_";
    private static final int MAX_PER_OWNER = 10;
    private static final int COLOR = 0x45F0C8;

    private static final Map<UUID, List<Mob>> OWNED = new HashMap<>();
    private static final Set<UUID> LIVE = new HashSet<>();

    private Summons() {
    }

    // ------------------------------------------------------------------ принадлежность

    public static String ownerTag(Player owner) {
        return OWNER_PREFIX + owner.getStringUUID();
    }

    public static boolean isSummonOf(Player owner, Entity entity) {
        return entity.getTags().contains(ownerTag(owner));
    }

    /** Живые призванные существа владельца (список очищается от погибших). */
    public static List<Mob> of(Player owner) {
        List<Mob> list = OWNED.computeIfAbsent(owner.getUUID(), k -> new ArrayList<>());
        list.removeIf(m -> !m.isAlive() || m.isRemoved());
        return list;
    }

    // ------------------------------------------------------------------ призыв

    /**
     * Призвать существо. life — время жизни в тиках. setup — настройка (снаряжение, здоровье, урон).
     * Лишние (старейшие) существа владельца исчезают, если их больше лимита.
     */
    public static <T extends Mob> T spawn(ServerLevel level, Player owner, EntityType<T> type, Vec3 pos, int life,
                                          Consumer<T> setup) {
        T mob = type.create(level);
        if (mob == null) {
            return null;
        }
        mob.moveTo(pos.x, pos.y, pos.z, level.random.nextFloat() * 360.0F, 0.0F);
        mob.addTag(TAG);
        mob.addTag(ownerTag(owner));
        SpawnGroupData data = mob instanceof Zombie ? new Zombie.ZombieGroupData(false, false) : null;
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.MOB_SUMMONED, data, null);
        mob.setPersistenceRequired();
        mob.setCanPickUpLoot(false);
        if (!mob.fireImmune()) {
            // шлем и огнестойкость, чтобы нежить не горела на солнце
            ItemStack helmet = new ItemStack(Items.LEATHER_HELMET);
            helmet.getOrCreateTag().putBoolean("Unbreakable", true);
            mob.setItemSlot(EquipmentSlot.HEAD, helmet);
            mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, life + 40, 0, false, false));
        }
        if (setup != null) {
            setup.accept(mob);
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            mob.setDropChance(slot, 0.0F);
        }
        LIVE.add(mob.getUUID());
        level.addFreshEntity(mob);

        List<Mob> list = of(owner);
        list.add(mob);
        while (list.size() > MAX_PER_OWNER) {
            vanish(level, list.remove(0));
        }
        final Mob m = mob;
        TaskScheduler.schedule(1, () -> tick(level, owner, m, life));
        return mob;
    }

    public static void setAttribute(Mob mob, Attribute attribute, double value) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    /** Усилить всех призванных существ владельца. */
    public static void buff(Player owner, int ticks) {
        for (Mob m : of(owner)) {
            m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, ticks, 1));
            m.addEffect(new MobEffectInstance(MobEffects.REGENERATION, ticks, 1));
            m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ticks, 0));
            m.heal(8.0F);
        }
    }

    /** Подходит ли существо как цель для призванных: враждебные мобы и те, с кем дерётся владелец. */
    private static boolean wanted(Player owner, LivingEntity e) {
        if (e instanceof Player || !Fx.isValidTarget(owner, e)) {
            return false;
        }
        return e instanceof Enemy || e == owner.getLastHurtMob() || e == owner.getLastHurtByMob();
    }

    private static void tick(ServerLevel level, Player owner, Mob mob, int left) {
        if (!mob.isAlive() || mob.isRemoved()) {
            return;
        }
        if (left <= 0 || owner.isRemoved() || !owner.isAlive() || owner.level() != level) {
            vanish(level, mob);
            return;
        }
        LivingEntity target = mob.getTarget();
        if (target != null && !wanted(owner, target)) {
            mob.setTarget(null);
            target = null;
        }
        if (target == null && left % 8 == 0) {
            LivingEntity best = null;
            double bestDist = Double.MAX_VALUE;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(16.0, 6.0, 16.0),
                    e -> wanted(owner, e))) {
                double d = e.distanceToSqr(mob);
                if (d < bestDist) {
                    bestDist = d;
                    best = e;
                }
            }
            if (best != null) {
                mob.setTarget(best);
                target = best;
            }
        }
        if (target == null && left % 10 == 0) {
            double d = mob.distanceToSqr(owner);
            if (d > 40.0 * 40.0) {
                mob.moveTo(owner.getX() + level.random.nextInt(5) - 2, owner.getY(), owner.getZ() + level.random.nextInt(5) - 2,
                        mob.getYRot(), 0.0F);
            } else if (d > 10.0 * 10.0) {
                mob.getNavigation().moveTo(owner, 1.15);
            }
        }
        if (left % 4 == 0) {
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, mob.getX(), mob.getY() + mob.getBbHeight() * 0.5, mob.getZ(),
                    Fx.n(1), 0.25, mob.getBbHeight() * 0.35, 0.25, 0.01);
        }
        if (left % 12 == 0) {
            level.sendParticles(ParticleTypes.SOUL, mob.getX(), mob.getY() + mob.getBbHeight() * 0.8, mob.getZ(),
                    Fx.n(1), 0.2, 0.2, 0.2, 0.02);
        }
        TaskScheduler.schedule(1, () -> tick(level, owner, mob, left - 1));
    }

    /** Существо рассыпается душами. */
    public static void vanish(ServerLevel level, Mob mob) {
        if (!mob.isAlive() || mob.isRemoved()) {
            return;
        }
        Vec3 p = mob.position();
        Fx.particles(level, ParticleTypes.SOUL, p.add(0.0, mob.getBbHeight() * 0.5, 0.0), 14, 0.35, 0.06);
        Fx.particles(level, ParticleTypes.SOUL_FIRE_FLAME, p.add(0.0, mob.getBbHeight() * 0.5, 0.0), 12, 0.3, 0.05);
        Fx.sound(level, p, SoundEvents.SOUL_ESCAPE, 0.9F, 1.0F);
        Arcane.ring(level, p, 0.6F, 3.2F, COLOR, 6);
        mob.discard();
    }

    // ------------------------------------------------------------------ события

    /** Призванное существо, загруженное с диска (то есть не созданное в этой сессии), не нужно. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        Entity entity = event.getEntity();
        if (entity.getTags().contains(TAG) && !LIVE.contains(entity.getUUID())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide()) {
            LIVE.remove(event.getEntity().getUUID());
        }
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (event.getEntity().getTags().contains(TAG)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onExperience(LivingExperienceDropEvent event) {
        if (event.getEntity().getTags().contains(TAG)) {
            event.setDroppedExperience(0);
        }
    }

    /** Владелец призванного существа (если он сейчас на сервере). */
    public static ServerPlayer ownerOf(Entity summon) {
        if (summon.getServer() == null) {
            return null;
        }
        for (String tag : summon.getTags()) {
            if (tag.startsWith(OWNER_PREFIX)) {
                try {
                    return summon.getServer().getPlayerList().getPlayer(UUID.fromString(tag.substring(OWNER_PREFIX.length())));
                } catch (IllegalArgumentException e) {
                    return null;
                }
            }
        }
        return null;
    }

    /**
     * Нежить и посох некроманта не вредят игрокам: призванные не наносят урон никаким игрокам,
     * а владелец с посохом в руке не наносит урон другим игрокам (ни ударом, ни скиллами).
     * Также призванные не бьют владельца и друг друга (в том числе стрелами).
     */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        Entity attacker = event.getSource().getEntity();
        if (attacker == null) {
            return;
        }
        if (event.getEntity() instanceof Player
                && ((attacker instanceof Player p && p.getMainHandItem().getItem() instanceof NecromancerStaffItem)
                || attacker.getTags().contains(TAG))) {
            event.setCanceled(true);
            return;
        }
        if (!attacker.getTags().contains(TAG)) {
            return;
        }
        LivingEntity victim = event.getEntity();
        for (String tag : attacker.getTags()) {
            if (tag.startsWith(OWNER_PREFIX)
                    && (victim.getTags().contains(tag) || victim.getStringUUID().equals(tag.substring(OWNER_PREFIX.length())))) {
                event.setCanceled(true);
                return;
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        for (List<Mob> list : OWNED.values()) {
            for (Mob m : list) {
                m.discard();
            }
        }
        OWNED.clear();
        LIVE.clear();
    }
}
