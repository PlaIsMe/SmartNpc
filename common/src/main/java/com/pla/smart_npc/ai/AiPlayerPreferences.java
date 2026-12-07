package com.pla.smart_npc.ai;

import com.pla.smart_npc.SmartNpc;
import com.pla.smart_npc.util.SmartNpcNbt;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** World-scoped consent survives logout, death and server restarts. */
public final class AiPlayerPreferences extends SavedData {
    private static final SavedDataType<AiPlayerPreferences> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(SmartNpc.MODID, "ai_preferences"), AiPlayerPreferences::new, CompoundTag.CODEC.xmap(AiPlayerPreferences::load, AiPlayerPreferences::save), null);
    private final Set<UUID> optedOut = new HashSet<>();
    public static AiPlayerPreferences get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }
    private static AiPlayerPreferences load(CompoundTag tag) {
        AiPlayerPreferences result = new AiPlayerPreferences();
        ListTag entries = tag.getListOrEmpty("OptOut");
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag entry = entries.getCompoundOrEmpty(i);
            if (SmartNpcNbt.hasUuid(entry, "Id")) result.optedOut.add(SmartNpcNbt.getUuid(entry, "Id"));
        }
        return result;
    }
    public boolean allows(UUID player) { return !optedOut.contains(player); }
    public void setAllowed(UUID player, boolean allowed) {
        if (allowed ? optedOut.remove(player) : optedOut.add(player)) setDirty();
    }
    private CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag entries = new ListTag();
        for (UUID id : optedOut) {
            CompoundTag entry = new CompoundTag();
            SmartNpcNbt.putUuid(entry, "Id", id);
            entries.add(entry);
        }
        tag.put("OptOut", entries);
        return tag;
    }
}
