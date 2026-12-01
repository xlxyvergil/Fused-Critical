package com.xlxyvergil.fusedcritcore.combat;

import com.xlxyvergil.fusedcritcore.FusedCritCore;
import com.xlxyvergil.fusedcritcore.attribute.CoreAttributes;
import com.xlxyvergil.fusedcritcore.event.CritSettledEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// 暴击结算：Warframe 分级 —— tier = floor(crit_chance)，小数部分以概率升一级，
// 倍率 = 1 + tier x (crit_damage - 1)。暴击参数固定读核心自有属性，与归一化目标解耦。
@Mod.EventBusSubscriber(modid = FusedCritCore.MODID)
public final class CritSettlement {

    // 无来源实体（环境伤害）时使用的默认暴击判定参数
    public static final double DEFAULT_CRIT_CHANCE = 0.05D;
    public static final double DEFAULT_CRIT_DAMAGE = 1.5D;

    private CritSettlement() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingHurt(LivingHurtEvent event) {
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
        MinecraftForge.EVENT_BUS.post(
                new CritSettledEvent(attacker, target, original, event.getAmount(), tier, multiplier));
    }

    // 读取攻击者的暴击参数；无攻击者用默认值，属性未绑定返回 null
    private static double[] resolveParams(LivingHurtEvent event) {
        if (event.getSource().getEntity() instanceof LivingEntity attacker) {
            AttributeInstance chance = attacker.getAttribute(CoreAttributes.CRIT_CHANCE.get());
            AttributeInstance damage = attacker.getAttribute(CoreAttributes.CRIT_DAMAGE.get());
            if (chance == null || damage == null) {
                return null;
            }
            return new double[]{chance.getValue(), damage.getValue()};
        }
        return new double[]{DEFAULT_CRIT_CHANCE, DEFAULT_CRIT_DAMAGE};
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
