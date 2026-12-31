package com.yhy.autumnfloods.light;

/** 效果系数。脚本经 AutumnFloods.light.tuning 直接改。n 为同一刻照到目标的份数。 */
public final class LightTuning {
    /** 每刻前进格数与射程（格）。 */
    public double speed = 1, range = 128;
    /** 蓝：每秒 n×damage 点伤害；黄：每秒治疗 n×heal 点。 */
    public double damage = 1, heal = 1;
    /** 红脆弱 ×(1+n×ratio)，青坚韧 ÷(1+n×ratio)；照 rise 刻到顶，离开后 fall 刻消完。 */
    public double ratio = 0.1;
    public int rise = 20, fall = 200;
    /** 绿推、品红拉：每刻加速 n×push 格。 */
    public double push = 0.02;
    /** 蓝挖掘：相当于挖掘速度 n×mine 的合适工具。 */
    public double mine = 1;
    /** 红烧炼、青冻结：一个方块需要的份数×刻（800 即 40 份秒）。 */
    public double cook = 800;
    /** 绿加速：机器每刻多运行 n/accelerate 刻，最多 1 刻。 */
    public double accelerate = 16;
    /** 黄生长：每刻以 n/grow 的概率触发随机刻。 */
    public double grow = 1024;
    /** 脱离光照多少刻后方块进度清空。 */
    public int blockMemory = 40;
    /** 部件之间、部件与光源的最小间距；留误差余量，正好 1 格的摆法不因小数失败。新部件落在旧部件 replace 以内算原处替换。 */
    public double spacing = 0.98, replace = 0.25;
    /** 部件收光半径。 */
    public double partRadius = 0.4;
    /** 光柱半径：radiusBase 起，份数每翻一倍加 radiusStep，上限 radiusMax。 */
    public double radiusBase = 0.25, radiusStep = 0.25, radiusMax = 3;
    /** 前方多少格内会射进部件的一段算炮身内的光。 */
    public double aim = 64;
    /** 辅色蓝的速度与射程倍数。 */
    public double blueFactor = 2;
}
