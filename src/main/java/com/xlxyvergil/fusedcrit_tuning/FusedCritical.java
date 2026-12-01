package com.xlxyvergil.fusedcrit_tuning;

import com.mojang.logging.LogUtils;
import com.xlxyvergil.fusedcrit_tuning.compat.curios.CuriosCompat;
import com.xlxyvergil.fusedcrit_tuning.config.ConfigSeeder;
import com.xlxyvergil.fusedcrit_tuning.config.FusedConfig;
import com.xlxyvergil.fusedcrit_tuning.network.NetworkHandler;
import com.xlxyvergil.fusedcrit_tuning.normalize.CritNormalizeAttachments;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import org.slf4j.Logger;

@Mod(FusedCritical.MODID)
public class FusedCritical
{
    // 宿主 modid：暴击属性由内嵌的 fusedcrit-core 注册，命名空间仍是 fusedcritical
    public static final String MODID = "fusedcrit_tuning";
    private static final Logger LOGGER = LogUtils.getLogger();

    public FusedCritical(IEventBus modEventBus, ModContainer modContainer)
    {
        modEventBus.addListener(this::commonSetup);

        // 自定义网络包注册（NeoForge 的 payload 体系在 RegisterPayloadHandlersEvent 中完成）
        modEventBus.addListener(NetworkHandler::register);

        CritNormalizeAttachments.ATTACHMENTS.register(modEventBus);

        NeoForge.EVENT_BUS.register(this);

        // 配置文件名沿用拆分前的 fusedcritical-common.toml，老玩家的配置不会因改名被重置
        modContainer.registerConfig(ModConfig.Type.COMMON, FusedConfig.SPEC, "fusedcritical-common.toml");
    }

    private void commonSetup(final FMLCommonSetupEvent event)
    {
        // 属性注册已完成（COMMON_SETUP 阶段），这时才能扫描注册表。
        // 两件事都走 enqueueWork：本事件默认在并行 worker 线程上执行，注册 game bus 监听与写配置文件都不该在那里做。
        event.enqueueWork(() -> {
            // 每次启动按扫描结果覆写 critRateIds / critDamageIds（disableAutoScan = true 时跳过）
            ConfigSeeder.seedIfNeeded();
            CuriosCompat.tryInstall();
        });
        LOGGER.info("HELLO FROM COMMON SETUP");
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event)
    {
        LOGGER.info("HELLO from server starting");
    }
}
