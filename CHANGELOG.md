# 更新记录

## 1.1.3

- 依赖的核心升到 `fusedcritical` 1.0.4（CurseForge 文件 10136355）：核心显示名改为 `Fused Critical`，仓库更名为 `xlxyvergil/Fused-Critical-Core`
- 本模组没有任何行为变化，属性 id、配置、伤害数字逻辑均未改动

## 1.1.2

- `neoforge.mods.toml` 里的注释改为英文，模组元数据不再包含中文
- 核心坐标指向重新上传的 `fusedcrit-core-1.0.3`（CurseForge 文件 10135847），核心本身仍是 1.0.3，没有行为变化

## 1.1.1

### 重要：核心改由 CurseForge 独立分发，本模组不再内嵌

从这一版起，`fusedcritical`（Fused Critical Core）不再以 jar-in-jar 形式塞进本模组，改为独立的 CurseForge 模组。

- **必须同时安装 Fused Critical Core**，只装本模组会被 FML 以「缺少依赖 fusedcritical」拒绝加载；在 CurseForge 客户端里安装本模组会自动带上核心
- 依赖方式改为 `curse.maven:fused-critical-core-1859610:10120559`（编译期按 CurseForge 坐标取，运行时由玩家自己那份核心提供），核心同时从 1.0.2 升到 1.0.3
- 本模组 jar 体积相应回落（核心的类与 lang 不再重复打包），属性 id、lang 键、配置文件名一概不变，老存档与老配置无需迁移
- 升级时若 Launcher 只替换了本模组，请确认 `mods/` 里有一份 `fusedcrit-core-*.jar`

## 1.0.9

### 修复：`critRateIds` / `critDamageIds` 一直是空的

旧逻辑用「配置文件不存在，或缺这一版应有的配置项」判断首次生成。这个判据不成立——加载器读配置时**必然先把文件写出来**，等到模组能扫描注册表的时候，文件早已存在且键齐全，于是扫描从来没执行过，两个列表在真实整合包里永远是空列表。

- 删掉文件/键判据（`captureConfigStateBeforeLoad`、`EXPECTED_KEYS`、`needsSeeding`）
- 改为**每次启动都扫描并覆写**两个列表（`COMMON_SETUP` 阶段、注册表已冻结）
- 新增配置键 `disableAutoScan`（默认 `false`）：设成 `true` 时不扫描、不写文件，两个列表完全手写维护
- 写入改为**覆写**（排序后整体替换），不再是并集
- 日志改为实际写入了哪些 id：`已按扫描结果覆写暴击属性列表：暴击率 N 项 [...]，暴伤 N 项 [...]`

## 1.0.8

### 新增：伤害数字总开关 `damageNumberEnabled`（默认关闭）

- 新增配置键 `damageNumberEnabled`，**默认 `false`**：本模组不发送、不渲染任何伤害数字，交给你另外安装的伤害显示模组接管
- 只拦显示：暴击结算（倍率放行）、属性归一化、其它配置项的逻辑一概不受影响
- 关掉时连伤害数字网络包都不发，不会和别的模组的数字叠成两份
- 想恢复本模组自己的数字：把 `damageNumberEnabled` 设成 `true`
- `damageNumberHiddenEntityIds` 保留，仅在总开关打开时才有意义（默认仍屏蔽 Dummmmmmy 靶子，它自己会显示）
- `ConfigSeeder.EXPECTED_KEYS` 同步加入该键：老配置升级时按既有规则补扫一次暴击属性（并入，不覆盖已有条目）

## 1.0.7

### 简化：名单只来自扫描，删掉内置已知表

- 删除 `KnownCritIds`：它的 12 个 id 全部能被扫描规则命中（`crit` / `cri_` / `luck_hit` 词根 + `chance` / `rate` / `damage` / `amplifier`），
  本身就是扫描结果的副本，没有独立价值
- `critRateIds` / `critDamageIds` 默认值改为**空列表**：扫不到就不产生条目，要什么直接编辑配置
- 扫描结果改为**并入**（并集、排序去重），不再整体覆盖：延迟扫描时不会冲掉你手写的条目
- 并入时把具体 id 打进日志，不用翻配置文件就知道写进去了什么

### 删除 scanSeedVersion：改用"配置项齐不齐"判断首次生成

自动扫描的触发条件不再依赖任何标记键：**配置文件不存在，或存在但缺少这一版应有的配置项**（首次安装 / 从旧版本升级）→ 扫一次并入；配置项齐全 → 列表完全归用户。

- 少一个需要"请勿手改"的键，配置文件里只剩真正有用的设置
- 只判断键在不在、不看值：把 `critRateIds` 的内容清空或删掉几行，不会被扫描结果填回去
- 判断在 mod 构造阶段、配置被读取之前完成；加载器读取时补缺键、补完即存盘，补键只补缺的项，不会改你调过的值
- 新增配置键时把它加进 `ConfigSeeder.EXPECTED_KEYS`，老配置升级时才会补扫一次
- 想在换整合包后重新扫一遍：删除 `config/fusedcritical-common.toml` 再启动（其余配置项一并回默认值）

### 反向语义词改为配置项

`reduction` / `taken` / `resist` / `immun` 等词不再写死在扫描器里，改成新配置键 `scanBlacklistWords` 的默认值
（`reduction` / `resist` / `taken` / `received` / `immun` / `penalty` / `dampen` / `absorb`）：

- 默认仍然排除这些词——防御向属性（"受到的暴伤""暴击抗性"）一旦被当成加成归 0，修饰符会反向迁到接收方属性上，
  伤害数字错得毫无征兆，在配置里也看不出来
- 可以往里加词，也可以整表清空（清空 = 只按暴击词根扫描，不再排除任何词）
- 只影响自动扫描；你手动写进 `critRateIds` / `critDamageIds` 的条目不受它影响

## 1.0.6

### 破坏性变更：暴击属性改为完全由配置驱动

- 归一化不再在运行期扫描属性注册表，只读取配置里的 `critRateIds` / `critDamageIds`
- 移除 `zeroRateIds`、`zeroDamageIds`、`blacklistRateIds`、`blacklistDamageIds` 四个配置键，
  由 `critRateIds` / `critDamageIds` 取代（列表自身即白名单，不再需要黑名单）
- 新增 `scanSeedVersion`：首次生成配置（或从旧版本升级、文件里还没有这个键）时扫描注册表，
  把结果写入两个列表一次，之后永不自动改动

**迁移**：升级后若某些属性不再被归一化，手动补进 `critRateIds` / `critDamageIds` 即可。
旧文件里的 4 个旧键已不再被读取，可以直接删除。

### 其他

- 新增 `KnownCritIds` 内置已知表：作为两个列表的默认值，并在扫描时并入结果（命名规则漏判时兜底），
  保证升级用户的原有属性不丢
- 扫描规则扩展：支持 `crit` / `cri_`（如 `myosotis:cri_chance`）/ `luck_hit`（幸运一击当暴击）等多种命名
- 扫描新增反向语义词排除（`reduction` / `taken` / `resist` / `immun` 等），
  避免把"受到的暴击伤害""暴击抗性"这类属性当成加成归零并搬走
- 一个属性只会被归入「暴击率」或「暴伤」其中一个分类，修掉旧逻辑里同一属性可能同时进两个集合、
  被归零两次、修饰符被搬两份的隐患
- 配置里没有任何源属性时，归一化整体短路：不查属性实例、不为实体建迁移账本
- 配置写入与 Curios 监听注册移到 `FMLCommonSetupEvent` 的同步队列（`enqueueWork`），
  不再在并行加载线程上做这两件事
- 配置里的属性 id 解析失败 / 未注册时记 DEBUG 日志（列了但没装对应模组的情况）
- 版本号统一为 1.0.6

### 构建

- Curios 改为官方 maven 坐标（`top.theillusivec4.curios:curios-neoforge`，`artifact()` 元数据源）
- L2 Tabs / L2 Core 随仓库提交（`libs/`，约 470 KB），`.gitignore` 改为 `libs/*` + 显式放行这两个 jar，
  clone 下来可直接构建
- 恢复 `gradlew` 的可执行位（100755），CI 在 Linux runner 上才能执行

## 1.0.4 及更早

此版本之前没有维护更新记录。
