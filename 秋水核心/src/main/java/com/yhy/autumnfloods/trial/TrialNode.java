package com.yhy.autumnfloods.trial;

import at.petrak.hexcasting.api.casting.SpellList;

/** 一次运行：运行的整张列表、代数、发起它的那次运行。 */
public record TrialNode(SpellList list, int generation, TrialNode parent) {}
