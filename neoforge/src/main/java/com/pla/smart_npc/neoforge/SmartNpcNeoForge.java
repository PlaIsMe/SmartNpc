package com.pla.smart_npc.neoforge;
import com.pla.smart_npc.SmartNpc;

import com.mojang.serialization.MapCodec;
import com.pla.smart_npc.config.SmartNpcClientConfig;
import com.pla.smart_npc.config.SmartNpcCompatConfig;
import com.pla.smart_npc.config.SmartNpcConfig;
import com.pla.smart_npc.config.SmartNpcConfigFiles;
import com.pla.smart_npc.config.SmartNpcNamesConfig;
import com.pla.smart_npc.event.NpcGearLoadEvent;
import com.pla.smart_npc.init.SmartNpcModCreativeTabs;
import com.pla.smart_npc.init.SmartNpcModEntities;
import com.pla.smart_npc.neoforge.client.SmartNpcModEntityRenderers;
import com.pla.smart_npc.init.SmartNpcModItems;
import com.pla.smart_npc.network.SmartNpcNetwork;
import com.pla.smart_npc.util.PlayerNpcForceTickManager;
import com.pla.smart_npc.world.PlayerNpcMobSpawnBiomeModifier;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(SmartNpc.MODID)
public class SmartNpcNeoForge {
    public static IEventBus MOD_BUS;
    public static final Logger LOGGER = LogManager.getLogger(SmartNpc.class);
    public static final String MODID = "smart_npc";
    public static final DeferredRegister<MapCodec<? extends BiomeModifier>> BIOME_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, SmartNpc.MODID);
    public static final DeferredHolder<MapCodec<? extends BiomeModifier>, MapCodec<PlayerNpcMobSpawnBiomeModifier>> PLAYER_NPC_SPAWNS =
            BIOME_MODIFIERS.register("player_npc_spawns", PlayerNpcMobSpawnBiomeModifier::makeCodec);

    public SmartNpcNeoForge(IEventBus modEventBus, ModContainer modContainer) {
        MOD_BUS = modEventBus;
        SmartNpc.init();
        modEventBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event) -> event.put(SmartNpcModEntities.PLAYER_NPC.get(), com.pla.smart_npc.entity.PlayerNpcEntity.createAttributes().build()));
        modEventBus.addListener((net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent event) -> event.register(SmartNpcModEntities.PLAYER_NPC.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND, net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, com.pla.smart_npc.entity.PlayerNpcEntity::canSpawn, net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE));
        modEventBus.addListener(this::registerTicketControllers);

        BIOME_MODIFIERS.register(modEventBus);


        modEventBus.addListener((net.neoforged.fml.event.config.ModConfigEvent.Loading event) -> onConfigChanged(event.getConfig()));
        modEventBus.addListener((net.neoforged.fml.event.config.ModConfigEvent.Reloading event) -> onConfigChanged(event.getConfig()));
        SmartNpcConfigFiles.migrate();
        modContainer.registerConfig(ModConfig.Type.LOCAL, SmartNpcConfig.SPEC, SmartNpcConfigFiles.COMMON);
        modContainer.registerConfig(ModConfig.Type.LOCAL, SmartNpcNamesConfig.SPEC, SmartNpcConfigFiles.NAMES);
        modContainer.registerConfig(ModConfig.Type.LOCAL, SmartNpcCompatConfig.SPEC, SmartNpcConfigFiles.COMPATIBILITY);

        if (FMLEnvironment.getDist().isClient()) {
            modContainer.registerConfig(ModConfig.Type.CLIENT, SmartNpcClientConfig.SPEC, SmartNpcConfigFiles.CLIENT);
            modEventBus.register(SmartNpcModEntityRenderers.class);
        }
    }


    private static void onConfigChanged(ModConfig config) {
        SmartNpcNamesConfig.onConfigChanged(config.getSpec(), config.getLoadedConfig());
    }

    private void registerTicketControllers(final RegisterTicketControllersEvent event) {
        event.register(com.pla.smart_npc.platform.neoforge.NpcPlatformImpl.NPC_TICKET);
    }

}
