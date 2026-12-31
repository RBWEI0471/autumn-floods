package com.yhy.autumnfloods.light;

/** 粗光束截面上的子射线：中心一根，向外每约 0.7 格半径加一圈。 */
final class SubRays {
    // 最外圈略缩进截面内：对准方块中心时不蹭到邻格。
    private static final double OUTER = 0.9;
    private static final double[][][] CACHE = new double[5][][];

    static {
        for (int rings = 1; rings <= 4; rings++) {
            double[][] points = new double[1 + 3 * rings * (rings + 1)][];
            points[0] = new double[]{0, 0};
            int index = 1;
            for (int ring = 1; ring <= rings; ring++)
                for (int i = 0; i < ring * 6; i++) {
                    double angle = Math.PI * 2 * i / (ring * 6);
                    points[index++] = new double[]{Math.cos(angle) * ring / rings * OUTER, Math.sin(angle) * ring / rings * OUTER};
                }
            CACHE[rings] = points;
        }
    }

    private SubRays() {}

    /** 单位圆内的坐标，乘以截面半径即偏移。 */
    static double[][] offsets(double radius) {
        return CACHE[Math.max(1, Math.min(4, (int) Math.ceil(radius / 0.7 - 1e-6)))];
    }
}
