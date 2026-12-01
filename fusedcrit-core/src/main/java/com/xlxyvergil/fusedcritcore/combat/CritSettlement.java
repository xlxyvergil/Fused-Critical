package com.xlxyvergil.fusedcritcore.combat;

import com.xlxyvergil.fusedcritcore.FusedCritCore;
import com.xlxyvergil.fusedcritcore.attribute.CoreAttributes;
import com.xlxyvergil.fusedcritcore.event.CritSettledEvent;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

// 暴击结算（1.21.1 用 LivingIncomingDamageEvent，等价 1.20.1 的 LivingHurtEvent）：
// Warframe 分级 —— tier = floor(crit_chance)，小数部分以概率升一级，
// 倍率 = 1 + tier x (crit_damage - 1)。暴击参数固定读核心自有属性，与归一化目标解耦。
@EventBusSubscriber(modid = FusedCritCore.MODID)
public final class CritSettlement {

    // 无来源实体（环境伤害）时使用的默认暴击判定参数
    public static final double DEFAULT_CRIT_CHANCE = 0.05D;
    public static final double DEFAULT_CRIT_DAMAGE = 1.5D;

    private CritSettlement() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        double[] params = resolveParams(event);
        if (params == null) {
            return;
        }

        LivingEntity target = event.getEntity();
        LivingEntity attacker = event.getSource().getEntity() instanceof LivingEntity a ? a : null;

        int tier = tier(target, params[0]);
        double multiplier = 1.0D + tier * (params[1] - 1.0D);
        float original = event.getAmount();

        if (multiplier > 1.0D + 1.0E-6D) {
            event.setAmount(original * (float) multiplier);
        }

        // amount 是护甲前的原始值，只在此结算；宿主据此显示伤害数字
        NeoForge.EVENT_BUS.post(
                new CritSettledEvent(attacker, target, original, event.getAmount(), tier, multiplier));
    }

    // 读取攻击者的暴击参数；无攻击者用默认值，属性未绑定返回 null
    private static double[] resolveParams(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof LivingEntity attacker) {
            AttributeInstance chance = instanceOf(attacker, CoreAttributes.CRIT_CHANCE.get());
            AttributeInstance damage = instanceOf(attacker, CoreAttributes.CRIT_DAMAGE.get());
            if (chance == null || damage == null) {
                return null;
            }
            return new double[]{chance.getValue(), damage.getValue()};
        }
        return new double[]{DEFAULT_CRIT_CHANCE, DEFAULT_CRIT_DAMAGE};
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

    // 计算暴击等级：tier = floor(crit_chance)，小数部分以概率升一级
    private static int tier(LivingEntity target, double critChance) {
        int tier = (int) Math.floor(critChance);
        double frac = critChance - tier;
        if (target.getRandom().nextDouble() < frac) {
            tier++;
        }
        return tier;
    }
}
