package com.pla.smart_npc.util;

import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.platform.NpcPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockState;

public final class PlayerNpcBlockSoundUtil {
    private PlayerNpcBlockSoundUtil() {
    }

    public static void playMiningHitSound(ServerLevel serverLevel, BlockPos pos, BlockState state, PlayerNpcEntity playerNpc) {
        BlockSoundSet sounds = NpcPlatform.blockSounds(state, serverLevel, pos, playerNpc);
        sounds.hitSound().ifPresent(sound -> serverLevel.playSound(null, pos, sound.value(), SoundSource.BLOCKS, (sounds.volume() + 1.0F) / 8.0F, sounds.pitch() * 0.5F));
    }

    public static void playPlaceSound(ServerLevel serverLevel, BlockPos pos, BlockState state, PlayerNpcEntity playerNpc) {
        BlockSoundSet sounds = NpcPlatform.blockSounds(state, serverLevel, pos, playerNpc);
        sounds.placeSound().ifPresent(sound -> serverLevel.playSound(null, pos, sound.value(), SoundSource.BLOCKS, (sounds.volume() + 1.0F) / 2.0F, sounds.pitch() * 0.8F));
    }

    public static void playPlaceCue(Level level, BlockPos pos, ResourceKey<BlockSoundSet> soundSet, SoundSource source, float volume, float pitch) {
        level.registryAccess().lookupOrThrow(Registries.BLOCK_SOUND_SET).get(soundSet)
                .flatMap(sounds -> sounds.value().placeSound())
                .ifPresent(sound -> level.playSound(null, pos, sound.value(), source, volume, pitch));
    }
}
