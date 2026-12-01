package com.xlxyvergil.fusedcritcore.event;

import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.eventbus.api.Event;

// 核心完成一次暴击结算后抛出，供宿主做伤害数字、粒子和统计。
// 结算本身已写入事件金额，监听方不要再次改伤害。
public class CritSettledEvent extends Event {

    private final LivingEntity attacker;
    private final LivingEntity target;
    private final float originalAmount;
    private final float finalAmount;
    private final int tier;
    private final double multiplier;

    public CritSettledEvent(LivingEntity attacker, LivingEntity target, float originalAmount,
                            float finalAmount, int tier, double multiplier) {
        super();
        this.attacker = attacker;
        this.target = target;
        this.originalAmount = originalAmount;
        this.finalAmount = finalAmount;
        this.tier = tier;
        this.multiplier = multiplier;
    }

    // 无来源实体（环境伤害、无主伤害）时为 null
    public LivingEntity getAttacker() {
        return attacker;
    }

    public LivingEntity getTarget() {
        return target;
    }

    // 护甲结算前的原始伤害
    public float getOriginalAmount() {
        return originalAmount;
    }

    // 暴击结算后的伤害（tier 为 0 时等于 originalAmount）
    public float getFinalAmount() {
        return finalAmount;
    }

    // 暴击档位，0 表示未暴击；宿主用它决定伤害数字颜色
    public int getTier() {
        return tier;
    }

    public double getMultiplier() {
        return multiplier;
    }

    public boolean isCritical() {
        return tier > 0;
    }
}
