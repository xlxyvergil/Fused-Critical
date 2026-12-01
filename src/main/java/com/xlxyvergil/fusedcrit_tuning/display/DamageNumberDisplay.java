package com.xlxyvergil.fusedcrit_tuning.display;

import com.xlxyvergil.fusedcrit_tuning.FusedCritical;
import com.xlxyvergil.fusedcrit_tuning.config.FusedConfig;
import com.xlxyvergil.fusedcrit_tuning.network.NetworkHandler;
import com.xlxyvergil.fusedcritcore.attribute.CoreAttributes;
import com.xlxyvergil.fusedcritcore.combat.CritSettlement;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

// 伤害数字显示：暴击结算由内嵌的 fusedcrit-core 在 LivingIncomingDamageEvent 完成，
// 这里在 LivingDamageEvent.Post（护甲/吸收结算后的真实扣血）上发包，档位直接问核心要。
// 核心结算与这里发包在同一个调用栈（HIGH → 护甲 → LOWEST），核心登记、这里取用，
// 用 DamageSource 实例标识「这一次命中」，同 tick 内同一目标被多次命中也不会串号。
// 显示受两层开关控制：damageNumberEnabled 总开关（默认关，交给其它伤害显示模组），
// 以及「不显示伤害数字」实体列表（默认 dummmmmmy:target_dummy，由该实体自身显示）。
// 两者都只拦截显示，暴击结算照常进行。
@EventBusSubscriber(modid = FusedCritical.MODID)
public final class DamageNumberDisplay {

    private DamageNumberDisplay() {}

    // 只显示不结算：newDamage 是护甲/吸收结算后的真实扣血，颜色用核心给的同一次命中档位
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamage(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        // 服务端才显示；总开关关闭或命中「不显示伤害数字」实体时跳过
        if (target.level().isClientSide || isDamageNumberSuppressed(target)) {
            return;
        }
        LivingEntity attacker = event.getSource().getEntity() instanceof LivingEntity a ? a : null;
        // 先问核心：这一击它结算过没有、几档
        int tier = CritSettlement.consumeTier(event.getSource(), target.getId());
        if (tier == CritSettlement.TIER_UNKNOWN) {
            // 不是核心结算的伤害（例如其它模组直接改伤），按攻击者暴击率兜底
            tier = critColorTier(event);
        }
        NetworkHandler.sendDamageNumber(target, event.getNewDamage(), tier, attacker);
    }

    // 兜底：按攻击者暴击率取档位，无攻击者/属性缺失按白
    private static int critColorTier(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof LivingEntity attacker) {
            AttributeInstance chanceIns = instanceOf(attacker, CoreAttributes.CRIT_CHANCE.get());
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
        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        return type != null && FusedConfig.isDamageNumberHidden(type.toString());
    }

    // 取实体上已绑定的属性实例；1.21.1 的 getAttribute 内部是 computeIfAbsent，查不存在的属性会凭空建实例而不返回 null，
    // 所以先用 hasAttribute 判断（等价于 1.20.1 里 getAttribute 返回 null 的情况）
    private static AttributeInstance instanceOf(final LivingEntity entity, final Attribute attr) {
        if (attr == null) {
            return null;
        }
        final Holder<Attribute> holder = BuiltInRegistries.ATTRIBUTE.wrapAsHolder(attr);
        return entity.getAttributes().hasAttribute(holder) ? entity.getAttribute(holder) : null;
    }
}
