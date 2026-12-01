package com.xlxyvergil.fusedcritcore;

import com.xlxyvergil.fusedcritcore.attribute.CoreAttributes;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

// 统一暴击核心：只负责注册暴击属性并结算暴击，不读任何配置文件。
// 由使用方以 jar-in-jar 形式内嵌，FML 的 JarJarSelector 保证只加载一份。
@Mod(FusedCritCore.MODID)
public final class FusedCritCore {

    // 核心 modid：沿用 fusedcritical，属性命名空间与现有存档、语言文件键保持不变
    public static final String MODID = "fusedcritical";

    public FusedCritCore(FMLJavaModLoadingContext context) {
        CoreAttributes.ATTRIBUTES.register(context.getModEventBus());
    }
}
