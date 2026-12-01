package com.xlxyvergil.fusedcritical.display;

import com.xlxyvergil.fusedcritical.FusedCritical;
import com.xlxyvergil.fusedcritical.config.FusedConfig;
import com.xlxyvergil.fusedcritical.network.NetworkHandler;
import com.xlxyvergil.fusedcritcore.attribute.CoreAttributes;
import com.xlxyvergil.fusedcritcore.event.CritSettledEvent;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

// 伤害数字显示：暴击结算由内嵌的 fusedcrit-core 在 LivingIncomingDamageEvent 完成并发出 CritSettledEvent，
// 这里只负责记录档位 + 在 LivingDamageEvent.Post（护甲/吸收结算后的真实扣血）上发包。
// 档位与「哪一次命中」配对：核心在事件里带上 DamageSource，MC 会把这个同一实例一路传给 LivingDamageEvent.Post，
// 所以在同一个调用栈里按 (DamageSource 实例, 目标) 匹配是精确的，同 tick 内同一目标被多次命中也不会串号。
// 显示受两层开关控制：damageNumberEnabled 总开关（默认关，交给其它伤害显示模组），
// 以及「不显示伤害数字」实体列表（默认 dummmmmmy:target_dummy，由该实体自身显示）。
// 两者都只拦截显示，暴击结算照常进行。
@EventBusSubscriber(modid = FusedCritical.MODID)
public final class DamageNumberDisplay {

    // 待消费的档位：核心同步抛出后立刻登记，LivingDamageEvent.Post 消费后移除
    private static final List<Pending> PENDING = new ArrayList<>();

    // 上一次登记的刻，用于清掉「结算后被取消、等不到 LivingDamageEvent.Post」的残留
    private static long lastTick = Long.MIN_VALUE;

    private DamageNumberDisplay() {}

    // 核心每次结算都会发（含未暴击的 tier=0），只在这里记录档位
    @SubscribeEvent
    public static void onCritSettled(CritSettledEvent event) {
        LivingEntity target = event.getTarget();
        if (target.level().isClientSide || isDamageNumberSuppressed(target)) {
            return;
        }
        long tick = target.level().getGameTime();
        if (tick != lastTick) {
            PENDING.clear();
            lastTick = tick;
        }
        PENDING.add(new Pending(event.getSource(), target.getId(), event.getTier()));
    }

    // 只显示不结算：newDamage 是护甲/吸收结算后的真实扣血，颜色用同一次命中登记的 tier
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamage(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        // 服务端才显示；总开关关闭或命中「不显示伤害数字」实体时跳过
        if (target.level().isClientSide || isDamageNumberSuppressed(target)) {
            return;
        }
        LivingEntity attacker = event.getSource().getEntity() instanceof LivingEntity a ? a : null;
        NetworkHandler.sendDamageNumber(target, event.getNewDamage(), resolveTier(target, event), attacker);
    }

    // 用同一次命中登记的 tier；没有登记（例如不是核心结算的伤害）则按攻击者暴击率兜底
    private static int resolveTier(LivingEntity target, LivingDamageEvent.Post event) {
        DamageSource source = event.getSource();
        for (Iterator<Pending> it = PENDING.iterator(); it.hasNext(); ) {
            Pending pending = it.next();
            if (pending.source() == source && pending.targetId() == target.getId()) {
                it.remove();
                return pending.tier();
            }
        }
        return critColorTier(event);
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

    // 一次登记的档位：DamageSource 实例即「这一次命中」的身份，targetId 用于同源多目标（横扫、AoE）
    private record Pending(DamageSource source, int targetId, int tier) {}
}
