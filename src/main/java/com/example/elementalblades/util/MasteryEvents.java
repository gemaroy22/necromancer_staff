package com.example.elementalblades.util;

import com.example.elementalblades.ElementalBlades;
import com.example.elementalblades.item.ElementalSwordItem;
import com.example.elementalblades.item.NecromancerStaffItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Мастерство: убийство моба оружием в руке (или нежитью, призванной посохом некроманта) прибавляет
 * одно очко мастерства этому оружию. Пороги скиллов: Z — 50, X — 100, C — 200 убийств.
 */
@Mod.EventBusSubscriber(modid = ElementalBlades.MODID)
public final class MasteryEvents {
    private MasteryEvents() {
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide() || !(dead instanceof Mob) || dead.getTags().contains(Summons.TAG)) {
            return;
        }
        Entity source = event.getSource().getEntity();
        if (source instanceof ServerPlayer player) {
            credit(player, false);
        } else if (source != null && source.getTags().contains(Summons.TAG)) {
            ServerPlayer owner = Summons.ownerOf(source);
            if (owner != null) {
                credit(owner, true);
            }
        }
    }

    /** Засчитать убийство оружию в основной руке; убийства нежити идут только посоху некроманта. */
    private static void credit(ServerPlayer player, boolean bySummon) {
        ItemStack stack = player.getMainHandItem();
        if (stack.getItem() instanceof ElementalSwordItem sword) {
            if (bySummon && !(sword instanceof NecromancerStaffItem)) {
                return;
            }
            sword.addKill(player, stack);
        }
    }
}
