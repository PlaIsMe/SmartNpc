package com.pla.smart_npc.entity;

import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

/** Clip names supplied by the Fluid & Foolish resource pack. */
public enum PunchyNpcEmote {
    HELLO("hello_nleg", 32),
    HELLO_B("hello_nlegB", 32),
    COOL("cool_emote", 102),
    SHUUBA("shuuba_dance", 90);

    private static final PunchyNpcEmote[] EMOTES = values();
    private final String clip;
    private final int durationTicks;

    PunchyNpcEmote(String clip, int durationTicks) {
        this.clip = clip;
        this.durationTicks = durationTicks;
    }

    public String clip() {
        return this.clip;
    }

    public int durationTicks() {
        return this.durationTicks;
    }

    public byte id() {
        return (byte) (ordinal() + 1);
    }

    public static PunchyNpcEmote random(RandomSource random) {
        return EMOTES[random.nextInt(EMOTES.length)];
    }

    @Nullable
    public static PunchyNpcEmote fromId(int id) {
        return id > 0 && id <= EMOTES.length ? EMOTES[id - 1] : null;
    }
}
