package com.pla.smart_npc.client.renderer;

import com.pla.smart_npc.entity.PlayerNpcEntity;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;

public final class FakePlayerRenderState extends PlayerRenderState {
    public PlayerNpcEntity npc;
    public float partialTick;
    public boolean hideHead;
}
