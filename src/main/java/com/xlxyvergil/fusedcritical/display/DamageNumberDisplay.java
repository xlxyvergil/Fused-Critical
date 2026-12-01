package com.xlxyvergil.fusedcritical.display;

import com.xlxyvergil.fusedcritical.FusedCritical;
import com.xlxyvergil.fusedcritical.config.FusedConfig;
import com.xlxyvergil.fusedcritical.network.NetworkHandler;
import com.xlxyvergil.fusedcritcore.attribute.CoreAttributes;
import com.xlxyvergil.fusedcritcore.event.CritSettledEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.Map;

// 伤害数字显示侧：核心（fusedcrit-core）在 LivingHurtEvent 完成暴击结算并抛出 CritSettledEvent，
// 这里记录档位，再在自己的 LivingDamageEvent 里按护甲后的真实扣血发包。
// 显示受两层开关控制：damageNumberEnabled 总开关（默认关，交给其它伤害显示模组），
// 以及「不显示伤害数字」实体列表（默认 dummmmmmy:target_dummy，由该实体自身显示）。
// 两者都只拦截显示，暴击结算照常进行。
@Mod.EventBusSubscriber(modid = FusedCritical.MODID)
public final class DamageNumberDisplay {

    // 核心给出的暴击档位，hurt 记录、damage 读取后移除，按是否真暴击着色
    private static final Map<Integer, Integer> PENDING_TIER = new HashMap<>();

    private DamageNumberDisplay() {}

    // 核心结算完成：记录档位给 LivingDamageEvent 着色（不发包，不发伤害数字）
    @SubscribeEvent
    public static void onCritSettled(CritSettledEvent event) {
        LivingEntity target = event.getTarget();
        if (target.level().isClientSide || isDamageNumberSuppressed(target)) {
            return;
        }
        PENDING_TIER.put(target.getId(), event.getTier());
    }

    // 只显示不结算：amount 是护甲结算后的真实扣血，颜色用刚记录的 tier
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamage(LivingDamageEvent event) {
        LivingEntity target = event.getEntity();
        // 服务端才显示；总开关关闭或命中「不显示伤害数字」实体时跳过
        if (target.level().isClientSide || isDamageNumberSuppressed(target)) {
            return;
        }
        LivingEntity attacker = event.getSource().getEntity() instanceof LivingEntity a ? a : null;
        NetworkHandler.sendDamageNumber(target, event.getAmount(), resolveTier(target, event), attacker);
    }

    // 优先用记录的 tier，没记录则按攻击者暴击率兜底
    private static int resolveTier(LivingEntity target, LivingDamageEvent event) {
        Integer tier = PENDING_TIER.remove(target.getId());
        if (tier != null) {
            return tier;
        }
        return critColorTier(event);
    }

    // 兜底：按攻击者暴击率取档位（读核心自有属性，与归一接收方无关），无攻击者/属性缺失按白
    private static int critColorTier(LivingDamageEvent event) {
        if (event.getSource().getEntity() instanceof LivingEntity attacker) {
            AttributeInstance chanceIns = attacker.getAttribute(CoreAttributes.CRIT_CHANCE.get());
            if (chanceIns != null) {
                return (int) Math.floor(chanceIns.getValue());
            }
        }
        return 0;
    }

    // 总开关关闭，或命中「不显示伤害数字」屏蔽列表：本模组不做任何显示
    private static boolean isDamageNumberSuppressed(LivingEntity entity) {
        return !FusedConfig.isDamageNumberEnabled() || isDamageNumberHidden(entity);
    }

    // 命中「不显示伤害数字」屏蔽列表则不做本模组显示
    private static boolean isDamageNumberHidden(LivingEntity entity) {
        ResourceLocation type = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        return type != null && FusedConfig.isDamageNumberHidden(type.toString());
    }
}
