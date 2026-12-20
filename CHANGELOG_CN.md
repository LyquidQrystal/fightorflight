# V0.12.0:

### 新特性：

* 招式动画改用 Cobblemon 数据包里招式自带的 timeline，不再一律是通用动作；命中也可以等到动画播完才结算。
    * `play_move_action_effect_animation`（默认关闭）：在施法者身上播放招式自己的 `action_effect` timeline
      （包括目标一侧的受击反应关键帧），代替通用的 physical/special/status 动作。Cobblemon 数据里没有真正动画
      的招式保持原样。
    * `delay_melee_hit_until_animation_end`（默认关闭）：把近战命中和以自身为中心的范围伤害推迟到动画最后一帧。
      时长从动画数据里量出来（用最后一个关键帧，不用 `animation_length`，后者含结尾保持姿势的时间），
      目标侧的受击反应不计入。
    * `freeze_movement_while_casting`（默认关闭）：播动画期间施法者原地不动。
    * 近战、接触型招式和远程都覆盖；远程仍然是边播边发射；多段招式整段只播一次。
    * timeline 自带的粒子关键帧两侧都会放，Cobblemon 1.8.4 的 138 个招式 timeline 里有 133 个带粒子，所以
      喷射火焰的火焰、十万伏特的电弧这类招式专属特效现在也会在世界战斗里出现。骨骼动画才是必须有 stateful
      动画的：只有 23 个 timeline 有，其余仍用通用的 physical/special 动作，只是多了粒子。完全没有 timeline 的
      招式不受影响。
* 新增一组开关决定动画特性对哪类宝可梦生效；野生/玩家和是不是头目这两条轴互不影响：
    * `move_animation_for_wild_pokemon`（默认关闭，不生效）
    * `move_animation_for_player_pokemon`（默认开启，生效）
    * `move_animation_for_wild_alpha_pokemon`（默认开启，生效）
    * `move_animation_for_player_alpha_pokemon`（默认关闭，不生效）
* 玩家宝可梦在对战外击败非宝可梦生物时可以获得经验。
    * 列表 `mob_kill_exp_list` 启用且包含被击败的生物时，基础经验取列表值（如 `"minecraft:zombie=100"`）；
      列表关闭或生物不在列表中时，基础经验 = 最大生命值 × `mob_kill_exp_health_multiplier`（默认 5，僵尸为 100）。
    * 列表项写 0 表示击杀该生物不给经验，且不回退到血量公式。
    * 发放时套用现有对战外经验的加成：Cobblemon 全局经验倍率、幸运蛋、非原训练师、可升级进化和高亲密度；
      FOF 的 `experience_multiplier` 以及最低/最高经验限制仍然只对击杀宝可梦生效。
    * `mob_kill_exp_enabled` 是总开关。`pokemon_share_yield` 开启时，所有伤害过该生物的玩家宝可梦平分经验；
      关闭时只给最后一击的宝可梦。野生宝可梦、玩家和盔甲架不计入。
    * 配置界面的列表编辑器可编辑该列表：点击实体类型填入 id，在 `=` 后输入经验值并按回车即可。
* 复眼和超幸运新增对战外的掉落效果（只对玩家持有的宝可梦生效）。
    * 玩家宝可梦击败野生宝可梦时，只要伤害过它的玩家宝可梦中有未濒死的个体带复眼或超幸运，掉落概率提高：
      50%/5%/1% 变为 60%/20%/5%（同第五世代规则），其他概率乘以 `ability_kill_drop_fallback_multiplier`
      （默认 1.5），最高 100%。`ability_kill_drop_bonus_enabled` 是这项加成的开关。
    * 玩家宝可梦击败非宝可梦生物时，只要伤害过它的玩家宝可梦中有未濒死的个体带复眼或超幸运，这次掉落的
      抢夺等级按 `ability_kill_looting_level`（默认 1）计算，原版掉落表的抢夺规则照常生效。
    * 任意玩家持有的宝可梦击败的生物现在和驯服的狼一样算玩家击杀：`killed_by_player` 掉落池会开启、
      主人的幸运值参与掉落计算，并会掉落原版经验球。`pokemon_kill_player_credit_enabled` 是开关。

### Bug修复：

* `self_centered_aoe_moves` 里的特殊招式（喷烟、放电、污泥波，以及你自己加进去的招式）现在和同列表的物理招式一样攻击：
  宝可梦会贴近目标，播放招式自己的动画，并以自身为中心爆发，同样可以配置成等动画播完再结算伤害。之前它们会被判到远程分支，
  朝目标射一支箭。

# V0.11.4:

### 新特性：

* 数据包驱动的受击效果：宝可梦攻击其他实体时，被攻击方可以基于这次命中施加状态效果并改变伤害。
    * 触发器放在 `data/<命名空间>/fof_ability_trigger/*.json`，一个文件可以被多个特性共用。
    * 选择器：`abilities` 只匹配宝可梦，`entities` / `entityTypeTags` 只匹配其他生物。两条路径互不重叠，
      所以一个文件可以同时写两者。
    * 触发条件：招式属性、招式名（留空表示不限）。
    * 效果：可以是任意状态效果（可配置等级、持续时间、作用对象 `self` 或 `attacker`），也可以是直接回复
      （`type: heal`，用 `fraction` 表示最大血量的比例，或用 `amount` 表示固定血量）。
    * 伤害倍率：`super_effective`（克制）、`not_very_effective`（抵抗）、`no_effect`（无效）、`custom`（自定义，
      读取 `damageMultiplierValue`）或不填。前三种直接使用属性克制配置里的倍率。
    * `ignoredByMoldBreaker` 决定破格（特性或招式）能否绕过该触发器，默认可以绕过。
    * 默认内置 17 个特性（避雷针、储水、蓄电、食土、食草、引水、引火、焦香之躯、电气引擎、干燥皮肤、蒸汽机、
      热交换、遇水凝固、正义之心、胆怯、飘浮、鳗鳗高升）和 1 个实体示例（岩浆怪受到水系攻击获得抗性提升1，弱于遇水凝固的2级，因为它的主要目的是个例子）。大多数是把对应属性改为
      `no_effect_multiplier`，然后回复四分之一血量（用 `heal()`，不用瞬间治疗或再生）或获得 30 秒能力提升；
      干燥皮肤受到火属性攻击时还会承受 1.25 倍伤害。具体数值见文件本身。（不知道有没有人在意，但是引火特性在主系列只提高火属性的招式的伤害，我懒得搞专属效果，所以现在直接做成类似食草的效果）
    * 新增配置项 `activate_defensive_trigger`（默认开启），`/reload` 即可应用数据包改动。
* 配置文件编辑界面。可以通过命令/fofconfig打开。NeoForge端可以直接在mod页面打开。Fabric端暂时没有ModMenu支持。
* 为近战招式添加冲锋机制：使用冲锋招式时，宝可梦会向前冲锋，并对沿途的目标造成伤害。
    * 冲锋招式配置在 `charge_moves`；范围更大的招式配置在 `wide_charge_moves`（判定半径更大、竖直判定更高），列在这里的招式同样算冲锋招式，不需要在
      `charge_moves` 里重复填写。
    * 冲锋距离、持续 tick 数、判定范围和伤害倍率均可配置；判定范围按宝可梦自身碰撞箱的倍率计算，大范围冲锋使用更高的倍率。
    * 新增最小冲锋距离（`min_charge_distance`，默认2格）：目标更近时仍会冲满这个距离，此时会越过目标。
    * 冲锋过程中会在判定范围内生成与招式属性对应的粒子。
    * 冲锋期间招式使用时，冷却不会在冲锋途中提前开始。
    * 特殊招式同样可以冲锋：开启招式效果时，冲锋招式会强制按近战的方式执行。
* 反作用力伤害的招式现在会对使用者造成伤害。魔法防守和坚硬脑袋可以防止这种伤害。舍身特性会增加这类技能的伤害。

### Bug修复:

* 修复了野生宝可梦在禁用玩家伤害宝可梦后仍可以被攻击的bug。
* 箭矢命中发射时目标以外的实体时，只要发射者还在，就按实际命中的目标重新计算一次伤害。
* 使用招式/击中时触发的招式效果在招式对目标无效时不再生效。

# V0.11.3:

### Bug修复:

* 修复一个会导致NullPointerException的bug。

# V0.11.2:

### 新特性：

* 以下的特性生效：
    * 电气皮肤
    * 飞行皮肤
    * 龙皮肤
    * 妖精皮肤
    * 一般皮肤
    * 冰冻皮肤
    * 湿润之声
    * 技术高手
    * 锋锐
    * 强壮之颚
    * 铁拳
    * 超级发射器
    * 朋克摇滚(目前只能增强声音类招式，不能减少自己受到的声音类招式的伤害)
    * 火焰鬃毛
    * 水泡
    * 龙颚
    * 搬岩
    * 钢能力者
    * 硬爪
* 目标优先级系统：攻击目标改为按优先级选择（玩家命令 > 自卫 > 保护主人 > 被挑衅 > 自动战斗 > 野生无端仇恨），传感器与行为不会再互相覆盖目标。
* 连续攻击的远程攻击可以正常使用了
* 和平/中立/敌对生物群系列表现在可以用生物群系标签。

### 修改：

* 重写了宝可梦状态的同步方式：不再向 `PokemonEntity#defineSynchedData` 注入数据，改为用独立的网络包发送客户端需要的那部分状态。这样就不会再和其他同样
  mixin 这个方法的模组冲突。
* 优化弹射物瞄准。
* 移除了部分未使用的config。

# V0.11.1:

### 新特性

* 如果你启用了野生宝可梦的主动攻击，头目宝可梦都会成为敌对宝可梦
* 野生的头目宝可梦现在战斗时会尝试使用技能并随机切换。它们也可能尝试使用远程攻击（可配置）
* 现在宝可梦切换技能的时候屏幕右边会有提示

### 修改：

* 非头目野生宝可梦不再尝试使用技能（之前有些技能可以用，如果你仍旧需要这个特性可以将wild_pokemon_can_use_move设为true）
* 让宝可梦的攻击性受到方块宝可梦的体型系统影响而不是Cobblemon Size Variation mod的。
* 提高了AOE类技能的判定范围的高度

### Bug修复：

* 修复了如果一个宝可梦被另外一群宝可梦击败，但那群宝可梦中有几个在敌人死之前昏厥了，那几个宝可梦仍会影响经验分配的bug。
* 修复do_pokemon_attack_in_battle不能正常运行的bug。

# V0.11.0:

V0.11.0是为了方块宝可梦1.7设计的，但它似乎在方块宝可梦1.8也能正常运行。所以我只更新了gradle里面的依赖（应该不会影响mod）。请在评论区或github的issue提交bug。

### 新特性：

* 宝可梦现在可以在和平难度攻击
* 修改远程攻击的机制，宝可梦会在尝试使用远程攻击时获得缓慢，蓄力一段时间再进行攻击。
    * 宝可梦蓄力期间不能更改技能。
    * 蓄力的招式，使用后下一回合自己将无法动弹的招式以及少部分招式有更长的蓄力时间。
    * 大部分招式整个过程不超过1秒所以不影响大部分玩家。
* 自定义属性效果：使用json文件给生物指定的弱点或抵抗。让整合包/数据包作者可以创造更多和别的mod的生物进行交互（文档还没写完，可以参考mod文件中的data/fightorflight/fof_type_data中的文件）
* 节肢生物（蜘蛛、蜜蜂等）被宝可梦攻击时会被视为虫属性。
* 哞菇被宝可梦攻击时会被视为虫属性和草属性。
* 笨拙特性的宝可梦无法使用携带物品。
* 给宝可杖加入自动战斗命令，它会让你的宝可梦自动攻击周围的野生宝可梦
    * 宝可梦的友好度达到100才会执行这个命令（可以在config修改）
    * 不会攻击野生的闪光宝可梦，除非你把not_attacking_wild_shiny设置为false。

### 修改：

* 修改部分属性的招式击中目标时产生的粒子效果。
* 微调了没有特殊效果的特殊招式创建的弹射物。
* 降低弹射物速度。之前太快了很难注意到。现在仍然很快但你会注意到有东西飞过去了。
* 重做属性效果系统以兼容自定义属性效果系统，它在大部分情况下应该和之前差不多。

### Bug修复：

* 修复白名单相关的config没有正常运行的bug。
* 修复蓄力的招式，使用后下一回合自己将无法动弹的招式没有更长的冷却时间的bug（我感觉它从来没生效过所以应该没人注意到这是个bug。）
* 修复部分远程攻击不能被正常使用的bug。
* 修复玩家在pvp_immunity设为true的时候在PvP回合制对战中仍然可以伤害别的玩家的宝可梦的bug。

### 新Config:

* enable_auto_battle_command: 是否允许使用自动战斗命令
* auto_battle_friendship_requirement: 宝可梦执行自动战斗命令所需的友好度。默认值为100。
* auto_battle_weaker_pokemon_only: 如果设置为true, 宝可梦在自动战斗中不会攻击更高等级的宝可梦。
* base_move_duration: 技能的基础持续时间，用tick计时。
* extra_recharging_moves: 不属于蓄力的招式或使用后下一回合自己将无法动弹的招式，但出于平衡性原因也需要更长的蓄力时间的技能。

# V0.10.9:

### Bug修复：

* 修复日志文件的测试信息输出
* 修复宝可梦只能通过近战获取经验的bug。

# V0.10.8:

### 新特性：

* 添加对Cobblemon Size Variation的支持，野生宝可梦的大小会影响其攻击性。默认情况下大的宝可梦有更强的攻击性。添加了新的config来使得你可以作出自己的修改
* 重新加回野生宝可梦逃跑的特性。目前由于方块宝可梦对宝可梦的AI修改导致这个特性不是很稳定，可能出现打了不敌对的野生宝可梦也不跑。

### 修改：

* 修改经验获取机制，如果一个宝可梦被玩家的宝可梦击杀，所有造成伤害且没有昏厥的宝可梦将获得经验和基础点数。经验会被宝可梦数量影响，但基础点数不会受到影响。
* 野生宝可梦现在总是会尝试攻击最后一个攻击它的生物

### 新Config：

* force_enable_flee: 启用野生宝可梦逃跑的特性。
* pokemon_share_yield: 如果这项为true（默认为true），所有攻击一个宝可梦的宝可梦会获得经验和基础点数，否则只有最后造成伤害的会获得。
* ender_dragon_has_dragon_type:
  如果这项为true（默认为false），计算末影龙受到的伤害的时候将它视为拥有龙属性。注意，属性克制的效果会被末影龙自己的减伤影响（查看[这里](https://zh.minecraft.wiki/w/%E6%9C%AB%E5%BD%B1%E9%BE%99#%E5%8F%97%E4%BC%A4%E5%AE%B3%E8%A1%8C%E4%B8%BA)
  以获取更多的信息）
* min_xp_from_pokemon: 玩家的宝可梦用即时制方式令其他宝可梦昏厥时获取的经验的最小值
* max_xp_from_pokemon: 玩家的宝可梦用即时制方式令其他宝可梦昏厥时获取的经验的最大值。如果这个值小于0则没有限制（默认值为-1，没有限制）

### Bug修复：

* 修复friendly_fire_immunity_owner和相关的config没有起到预期的效果的bug
* 修复宝可梦生气的粒子效果出现在被动的野生宝可梦周围的bug。

# V0.10.7:

### 新特性:

* 修改了部分代码使得一个很久以前添加的快捷键能够重新正常工作了。它的用途是跟一个敌对宝可梦发起战斗，让玩家不用瞄准它们也能发起战斗。
* 由本mod发起的回合制战斗会使用当前选择的宝可梦开始战斗，若是宝可梦攻击另一个宝可梦发起的战斗会由那个宝可梦开始战斗

### 新Config:

* peaceful_biome: 宝可梦在这些生物群系会变得和平。
* neutral_biome: 宝可梦在这些生物群系会变得中立。
* aggressive_biome: 宝可梦在这些生物群系会变得敌对。（需要启用主动攻击）

### Bug修复:

* 修复玩家的宝可梦受到攻击后不会自我保护的bug。

# V0.10.6:

### 新特性:

* force_wild_battle_on_player_attack: 当这个为true时，玩家攻击野生宝可梦时会发起战斗
* force_player_battle_on_player_attack: 当这个为true时，玩家攻击另一个玩家的宝可梦时会发起战斗。（未测试）

### 修改:

* 修改吃剩的东西的机制使得玩家不再可以通过反复把宝可梦放出再收回来更快的回复宝可梦的血量

### Bug修复:

* 修复了与方块宝可梦1.7.2及以上的版本一同使用会导致宝可梦使用幽灵系技能时游戏会崩溃的bug。

# V0.10.5:

### 已恢复的重要特性：

* 宝可杖指令（移动，攻击，原地驻守）。

### Bug修复：

* 修复了宝可梦的愤怒效果会出现在无法攻击的宝可梦上的bug。

# V0.10.4:

### 已恢复的重要特性：

* 捕捉失败会激怒宝可梦

### Bug修复：

* 可能修复了修改血量上限的mod对宝可梦无法生效的bug。
* 修复宝可梦被激怒后叫得过于频繁的bug。
* 修复玩家宝可梦不能攻击别的玩家或他们的宝可梦的bug。
* 修复not_attacking_wild_shiny没有正常运行的bug。
* 修复宝可梦在战斗中仍旧能攻击的bug。
* 修复can_progress_use_move_evolution拼写错误。

### 已知的bug：

* 骑上宝可梦后可能会无法攻击。收回并重新放出来可以解决（最近比较忙，有空再看看方块宝可梦的代码）
* [Nether Invader](https://modrinth.com/mod/nether-invader)
  会导致所有宝可梦无法主动攻击（我不是很确定的什么原因。NearestVisibleLivingEntities类的方法findClosest无法返回正确的值，可能是由它的mixin导致的。)

# v0.10.3:

### 已恢复的重要特性:

* 恢复野生宝可梦敌对时会发出叫声和粒子效果的特性
* 恢复宝可梦速度能影响宝可梦移速的特性（目前只在跟随目标的时候起作用）

### 新config:

* not_attacking_wild_shiny: 当这个设为true的时候，玩家的宝可梦将不会攻击野生的闪光宝可梦

### 新特性:

* 为大部分技能添加了方块宝可梦的声音效果

### 0.10中间漏的几个我直接写到b站懒得复制过来了。直接看我b站动态吧。关注bilibili LyquidQrystal喵，关注LyquidQrystal谢谢喵

# V0.9.0:

这个版本只支持方块宝可梦1.6和1.6.1！支持方块宝可梦1.7的新版本将在几天后发布。  
Cobblemon 1.7已经发布了，0.9.0将成为最后一个支持方块宝可梦1.6.1且增加了新特性的版本。但是我仍然会修复2026.1.1之前提交的bug。

### 新特性：

* 与电光一闪类似的有先制度的近战技能会在宝可梦与目标有一定距离且宝可梦正在尝试使用这一类技能的时候快速接近目标（其实是传送）
* 部分技能会在目标脚底创造一个风暴。这个风暴会在被创建一段时间后触发。
* 部分技能会在目标脚底创造一个漩涡。它在激活后会伤害范围内的敌人并减缓它们的行动
* 宝可梦的体型（更准确的说是碰撞箱的半径）会影响上述范围技能的作用半径

### 新的config:

* quick_attack_like_move: 机制和电光一闪类似的技能
* delayed_aoe_at_target_position: 通过创建范围伤害区域造成伤害的技能
* delayed_aoe_can_float: 可以在空中使用的AOE技能，如果一个技能被包括在上面但不包括在这个列表，则这些技能在攻击空中的目标时只能在它们下方的地面上使用。与之相反，如果技能在这个列表的话则可以在空中目标的位置上使用。
* delayed_aoe_rise_up_tornado: 暴风类技能。这类技能的碰撞箱的高度高于漩涡类，意味着这类技能可以更有效的攻击空中目标
* delayed_aoe_bounding_whirlpool: 漩涡类技能。伤害目标并减速。
* delayed_aoe_is_instant: 技能效果和伤害只进行一次判定的技能。可以比较漩涡类技能和暴风类技能

### 旧的懒得翻了直接看我b站动态写好的吧。关注bilibili LyquidQrystal喵，关注LyquidQrystal谢谢喵

# V0.8.4:

### New Features:

* Player's Pokemon can hurt the ender dragon now.(Recommended to use with some riding addon.)

### New Config:

* player_pokemon_can_hurt_ender_dragon:If set to true, your pokemon can hurt ender dragon.
* wild_pokemon_can_hurt_ender_dragon:If set to true, wild pokemon can hurt ender dragon.
* aggressive_pokemon_catchable: If set to true, aggressive will be not catchable outside the battle.
* force_wild_battle_on_player_hurt: If set to true, a battle will be started when hurt by a wild Pokemon.
* force_player_battle_on_player_hurt: If set to true, a battle will be started when hurt by a player's Pokemon.
* force_player_battle_check_team: If this is set to true, only the players of different team can start a battle by using
  the pokemon to attack the player/the player's pokemon.

### Bug Fixes:

* Fixed the bug that force_wild_battle_on_pokemon_hurt is not working correctly

# v0.6.2

This is just a build using the last commit before I was trying to update to 1.21.1. It should help to solve the problem
that the forge version is behaving differently from the fabric version. It's been over 10 months so I can't remember the
differences very well.

# V0.8.3

#### Attention:

The way we calculate the aggression is changed greatly. If you're enabling Pokemon's proactive attack, the Pokemon might
be more/less aggressive than before. I'm sorry for any possible inconvenience I may cause, but it's an important change
I have to made to make the config edit easier to understand.

### New Features:

* Implemented Spikes and its variations(Toxic Spikes, Stealth Rock and Sticky Web)
* Player's Pokemon can throw the spikes now.
    * Stone Axe and Ceaseless Edge can create stealth rock/spikes, too.
* Status moves need to be used manually now.(Select them with the Poke Staff and right click/press the hotkey you set
  again)
* Using the taunt moves(Taunt, Torment, Rage Powder, Follow Me) will force the mobs targeting the owner to attack the
  Pokemon.
*
    * Reworked aggression system.
    * It is the sum of 5 values now. Most of them have an editable base value and multiplier to allow you have a deeper
      customization. The threshold is editable, too. More detailed information is written in the config file.(keywords
      that you might use when searching through the config file: aggression_level, aggression_atk_def_dif,
      aggression_light_level, aggression_nature, aggression_intimidation)

### Bug Fixes:

* Fixed the bug that the cooldown of unselected moves is unusually fast.
* Fixed the bug that can_use_held_item is not working correctly.
* Fixed the bug that the bullet/ball projectiles didn't explode when hitting mobs.
* Fixed the bug that the color of the bullet/ball projectiles wasn't influenced by the move's type.
* Fixed the bug that friendly fire related configs are not working as expected.

# V0.8.2

### New Features:

* If you installed LivelierPokemon, the cat Pokemon will attack Creeper proactively.(can be disabled in the config, the
  cat pokemon category is in livelierpokemon-categories.json5 if you installed that mod.)

#### New Config:

* can_use_held_item. If the pokemon can use held item(This config has the highest priority)
* can_use_held_item_damage_influencing. If the pokemon can use damage-increasing held item
* can_use_held_item_hp_influencing. If the pokemon can use hp-restoring/damage-inflicting held item(Life Orb not
  included)

### Bug Fixes:

* Pokemon's explosion won't accidentally destroy gravestone from Pneumono_'s mod.(It's the only one reported in the
  issue, might be useful for the other blocks that shouldn't be destroyed by explosion)

# v0.8.1

### New Features:

* Added tooltip for Oran Lucky Egg
* Rocky helmet(Held Item)/Rough Skin(Ability)/Iron Barbs(Ability) hurts the attacker now.
* Whenever the Pokémon holding Shell Bell deals damage with a move, it restores HP equal to 1/8 of the damage dealt now.
* Pokemon holding Assault Vest won't try to use status moves now.
* Pokemon holding Leftovers will be healed slowly.
* Pokemon holding Sticky Barb will be hurt slowly. The holder can't be changed on contact currently.
* Poison type Pokemon holding Black Sludge will be healed slowly. The other Pokemon will be hurt slowly.

### Changes:

* Some damage types is changed to indirect magic to avoid being recognized as making contact with a Pokemon.

### Bug Fixes:

* Fixed the log spam when the player enters the spectator mode and the Pokemon is out.
* Fixed the bug that the projectiles could cause friendly fire.

### Misc:

* More optimization, possibly solving performance issue.

# v0.8.0

### New Features:

* Player's pokemons can use the status move that raises the user's stats to enhance themselves now(The move needs to be
  selected by the player).
* Added new config pokemon_proactive_level to stop the pokemon from attacking neutural mobs that are not hostile to the
  owner.
* Added new config should_check_poke_staff to set if the player needs to hold the Poke Staff to use the command
  keybinds.

### Bug Fixes:

* The cooldown of the not selected moves can be reduced correctly now.

### Misc:

* Optimized a part of the algorithm, possibly solving performance issues

# v0.7.9

### New features:

* Moves use independent cooldown time now.
* There will be an internal cooldown(10 ticks, 0.5s) when switching the moves and the move's cooldown is lower than 10
  ticks.
* The cooldown of moves with a charging turn(Solar Beam) or moves that require recharging(Hyper Beam) will be doubled.

### Bug Fixes:

* Fix the bug that the arrow_projectile might cause a crash
* Fix the bug that the melee attack and range attack can't change fluently.

# v0.7.8

### New features:

* Added configs to enable/disable the move indicator, adjust its position and size.

### Bug Fixes:

* Fixed the log spam on the neoforge side.
* Fixed the bug that range attack won't trigger the battle when the config is enabled.

# v0.7.7

### New features:

- Type effectiveness for Pokemon: 2x damage for super effective moves, 0.5x damage for not very super effective moves
  and 0.1x damage for no effect.
- Adaptability can enhance the STAB now.
- Added a new indicator located in the lower right corner of the screen that shows the move's name, type and cooldown.
- New config options: slow_down_after_hurt slows the pokemon after being attacked, an alternative choice of
  stop_running_after_hurt.(Disabled by default)
- New config options: activate_type_effect use the classical type effect that was used in the original version and
  before v0.7.5.(Disabled by default)
- New config options: activate_move_effect use the move effect added in v0.7.5, you can enable them together.(Enabled by
  default)
- New config options: all_pokemon_targeting_whitelist, wild_pokemon_targeting_whitelist and
  player_owned_pokemon_targeting_whitelist

### Fixes:

- Probably fixed the bug that some pokemon's move can't be recognized if it learns it at a low level.

## v0.7.6

A small update that fixes some small bug before I start working on the other features.

### New Features:

- New config options: A config option to disable failed captures counted as provocation

### Fixes:

- Bug fixes:Fix the bug that health_sync_for_wild_pokemon is disabled when set to true
    - If I just revert it, every player has to edit the config to use their preferred choice. To avoid that, it will be
      renamed to enable_health_sync_for_wild_pokemon so you won't need to edit the config if you use the default
      setting.
- Bug fixes:Fix the bug that attack_damage_player is not working.
- Bug fixes:Fix the bug that the tracing projectile is being influenced by the gravity when tracing the target.

## v0.7.5

### New Features:

- New config options: light_dependent_unprovoked_attack: The aggression system will only work in the dark areas if
  enabled.(Similar to the spiders in Minecraft, disabled by default)
- New config options: do_pokemon_defend_creeper_proactive: Player owned pokemon can attack creeper proactively.(disabled
  by default.)
- Combat overhaul
    - Remove the type effects(levitate for psychic, weakness for fight,etc.)
    - Give more special effect to different moves(Stat changing/Status related attack moves)
        - Pokemon gain strength after using Power-up Punch, gain weakness and resistance weakened(a new effect added by
          myself) after using Close Combat,etc.
            - I want to make it easy so the effect level WON'T stack like the core series.
        - Moves that can apply status conditions can apply status effects from Minecraft:
            - Burn -> Weakness & set the entity on fire.
            - Poison -> Poison
            - Badly Poison -> Poison II
            - Freeze & Sleep -> Mining Fatigue II & Slowness III & Increase the frozen time.
            - Paralysis -> Mining Fatigue & Slowness
            - Flinch -> Mining Fatigue & Slowness II
            - Confusion -> Confusion
        - Serene Grace can increase the chance to trigger the additional effect
        - Sheer Force no longer boost all the moves. It works like the core series now.(Some moves are not supported
          yet. Sparkling Aria can trigger Sheer Force in Pokemon S/V, but it can't be learnt by the Pokemon which has
          Sheer Force, so I didn't add it.)

### Changes

- Pokemon on shoulders should stop targeting now.

### Fixes:

- Bug fixes: The tracing projectiles should work correctly now.
- Bug fixes: The explosive projectiles can deal the damage properly now.
- Bug fixes: The invulnerable time should work properly for pokemon entity now;

## v0.6.1

* **Animation Support** Support for animations from cobblemon mod when attacking(These animations are not designed for
  this mod so it might be weird)
* Wild Pokemon cries correctly when provoked.
* Player's Pokemon can taunt wild Pokemon.
* Added a new hotkey that let your pokemon start a battle with the pokemon that tries to attack you.
* Some abilities(intimidate, unnerve, pressure) can lower the nearby pokemon's aggro.
* The Wimpod line Pokemon will be recalled when taking damage and the health is below 50%.
* Using move outside battle can be used to evolve a Pokemon like Annihilape.
* Pokemon aiming optimization, increasing the accuracy.
* More specific move classification.
* The projectiles of ball and bomb moves can cause a small explosion that don't break the blocks.
* Balance tweaks.
* Bug fixes.

## v0.6.0

- **Lower Pokemon Damage:** I noticed that some players commented on the curseforge page that the pokemon damage was too
  high ,so I lowered the default value of the maximum damage.
- **Configurable aggresion:** Added a multiplier so that you can multiply the level of the pokemon when calculating its
  aggresion.
- **Faster Pokemon:** Pokemon with a higher speed stat can run faster.(can be changed in the config)
- **Range attack!:** Added a range attack for pokemon whose Sp.ATK is higher than its ATK.
-
    - Wild pokemon are not allowed to use the range attack.(can be enabled in the config)
- **Different ways of range attack:** If a pokemon has some special moves,they will shoot different bullet.
-
    - The moves' type and power will influence the projectile's if the moves is a special move.However, if your pokemon
      doesn't have these moves, the type of the projectile will be based on the pokemon's primary type and the power
      will be set to 60(can be changed in the config).
-
    - You can use the Poke Staff to select the move you want to use, even forcing a special attacker to melee!(use JEI
      to check the recipe)
- **Special effect for moves**
-
    - The panicked pokemon can teleport to a nearby position if it learns the teleport move.(can be disabled in the
      config)
-
    - Player's pokemon will be recalled automatically when using moves like U-turn and hitting the target(melee)
      /shooting(range)
-
    - Explosive moves can cause an explosion.
- **Mobs killed by your pokemon will drop items and experience like it was killed by a tamed wolf.**
- Your pokemon can gain experience and ev by killing pokemon without starting a pokemon battle(needs to be **the last
  mob** that deals the damage,can be disabled in the config)
- Adds the Oran Lucky Egg(held item) to gain more experience from pokemon killed by your pokemon,right-click your
  pokemon while sneaking to give the item to the pokemon.(**The Oran Lucky Egg won't give you extra xp from any other
  ways!**)