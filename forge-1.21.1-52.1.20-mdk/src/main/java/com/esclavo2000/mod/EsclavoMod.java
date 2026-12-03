package com.esclavo2000.mod;

import com.esclavo2000.mod.network.ModNetwork;
import com.esclavo2000.mod.entity.ModEntities;
import com.esclavo2000.mod.events.ModBridgeEvents;
import com.esclavo2000.mod.network.PythonBridgeClient;
import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(EsclavoMod.MOD_ID)
public class EsclavoMod {
    public static final String MOD_ID = "esclavo2000";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static PythonBridgeClient bridgeClient;

    public EsclavoMod(FMLJavaModLoadingContext context) {
        bridgeClient = new PythonBridgeClient("127.0.0.1", 8765);
        bridgeClient.start();

        MinecraftForge.EVENT_BUS.register(new ModBridgeEvents());
        ModEntities.register(context.getModEventBus());
        ModNetwork.register();
        LOGGER.info("Esclavo 2000 Mod inicializado. Puente Python en 127.0.0.1:8765");
    }

    public static PythonBridgeClient getBridge() {
        return bridgeClient;
    }
}