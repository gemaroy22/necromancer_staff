package com.example.elementalblades.util;

import com.example.elementalblades.ElementalBlades;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;

/** Уборка display-эффектов: они не должны переживать остановку сервера или выгрузку чанка. */
@Mod.EventBusSubscriber(modid = ElementalBlades.MODID)
public final class VisualEvents {
    private VisualEvents() {
    }

    /** Эффект, загруженный с диска (то есть не созданный в этой сессии), тут же отменяем. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        Entity entity = event.getEntity();
        if (entity.getTags().contains(Visual.FX_TAG) && !Visual.ACTIVE.containsKey(entity.getUUID())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide()) {
            Visual.ACTIVE.remove(event.getEntity().getUUID());
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        for (Entity entity : new ArrayList<>(Visual.ACTIVE.values())) {
            entity.discard();
        }
        Visual.ACTIVE.clear();
    }
}
