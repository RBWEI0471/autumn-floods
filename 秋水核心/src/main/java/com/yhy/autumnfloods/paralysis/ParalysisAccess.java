package com.yhy.autumnfloods.paralysis;

public interface ParalysisAccess {
    int af$paralysisTicks();
    boolean af$paralysisBreaksInvulnerability();
    void af$setParalysis(int ticks, boolean breaksInvulnerability);
    // 客户端：不跑实体 tick 时仍照服务端发来的位置插值，肢体停住。
    void af$followServer();
}
