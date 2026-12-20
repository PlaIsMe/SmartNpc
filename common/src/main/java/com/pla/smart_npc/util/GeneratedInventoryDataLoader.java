package com.pla.smart_npc.util;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.logging.LogUtils;
import com.pla.smart_npc.clazz.Difficulty;
import com.pla.smart_npc.clazz.PlayerNpcInterest;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

public final class GeneratedInventoryDataLoader extends SimpleJsonResourceReloadListener<JsonElement> {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile List<Entry> entries = List.of();

    public GeneratedInventoryDataLoader() {
        super(ExtraCodecs.JSON, FileToIdConverter.json("generated_inventory"));
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager manager, ProfilerFiller profiler) {
        List<Entry> loaded = new ArrayList<>();
        new TreeMap<>(resources).forEach((file, json) -> {
            try {
                JsonObject root = GsonHelper.convertToJsonObject(json, "generated inventory");
                loaded.addAll(parseEntries(file, GsonHelper.getAsJsonArray(root, "items")));
            } catch (JsonParseException exception) {
                LOGGER.warn("Skipping generated inventory file {}: {}", file, exception.getMessage());
            }
        });
        entries = List.copyOf(loaded);
    }

    public static void seed(PlayerNpcEntity npc) {
        MinecraftServer server = npc.getServer();
        Difficulty difficulty = server == null ? Difficulty.EASY : ProgressionUtil.getDifficulty(server);
        RollContext context = new RollContext(npc, difficulty, new Random());
        for (Entry entry : entries) {
            entry.grant(context);
        }
    }

    private static List<Entry> parseEntries(ResourceLocation file, JsonArray array) {
        List<Entry> result = new ArrayList<>();
        for (JsonElement element : array) {
            Entry entry = parseEntry(file, element);
            if (entry != null) {
                result.add(entry);
            }
        }
        return List.copyOf(result);
    }

    private static Entry parseEntry(ResourceLocation file, JsonElement element) {
        try {
            JsonObject object = GsonHelper.convertToJsonObject(element, "entry");
            Grant grant = parseGrant(file, object);
            if (grant == null) {
                return null;
            }
            Difficulty min = parseDifficulty(object, "min_difficulty", Difficulty.EASY);
            Difficulty max = parseDifficulty(object, "max_difficulty", Difficulty.HARD);
            double chance = GsonHelper.getAsDouble(object, "chance", 1.0);
            if (min.ordinal() > max.ordinal() || !Double.isFinite(chance) || chance < 0.0 || chance > 1.0) {
                throw new JsonParseException("invalid difficulty range or chance");
            }
            PlayerNpcInterest interest = object.has("interest")
                    ? PlayerNpcInterest.valueOf(GsonHelper.getAsString(object, "interest").toUpperCase(Locale.ROOT))
                    : null;
            Entry fallback = object.has("fallback") ? parseEntry(file, object.get("fallback")) : null;
            return new Entry(grant, min, max, interest, chance, fallback);
        } catch (JsonParseException | IllegalArgumentException | ArithmeticException exception) {
            LOGGER.warn("Skipping generated inventory entry in {}: {}", file, exception.getMessage());
            return null;
        }
    }

    private static Grant parseGrant(ResourceLocation file, JsonObject object) {
        if (object.has("entries")) {
            List<Entry> children = parseEntries(file, GsonHelper.getAsJsonArray(object, "entries"));
            Range picks = object.has("min_picks") || object.has("max_picks")
                    ? parseRange(object, "min_picks", "max_picks", 1)
                    : null;
            return new Pool(children, picks);
        }

        String id = GsonHelper.getAsString(object, "id");
        String path = file.getPath();
        String namespace = path.substring(path.lastIndexOf('/') + 1);
        ResourceLocation itemId = ResourceLocation.tryParse(id.contains(":") ? id : namespace + ":" + id);
        Item item = itemId == null ? Items.AIR : BuiltInRegistries.ITEM.getOptional(itemId).orElse(Items.AIR);
        if (item == Items.AIR) {
            return null;
        }

        Range count = parseRange(object, "min_count", "max_count", 1);
        boolean unique = GsonHelper.getAsBoolean(object, "unique", false);
        double windBurst = GsonHelper.getAsDouble(object, "wind_burst_chance", 0);
        if (!Double.isFinite(windBurst) || windBurst < 0 || windBurst > 1 || windBurst > 0 && item != Items.MACE) {
            throw new JsonParseException("wind_burst_chance requires a mace and a probability from 0 to 1");
        }
        return new ItemGrant(item, count, unique, windBurst);
    }

    private static Difficulty parseDifficulty(JsonObject object, String key, Difficulty defaultValue) {
        Difficulty difficulty = Difficulty.findByName(GsonHelper.getAsString(object, key, defaultValue.name()));
        if (difficulty == null) {
            throw new JsonParseException("unknown " + key);
        }
        return difficulty;
    }

    private static Range parseRange(JsonObject object, String minKey, String maxKey, int defaultMin) {
        int min = object.has(minKey) ? GsonHelper.getAsBigDecimal(object, minKey).intValueExact() : defaultMin;
        int max = object.has(maxKey) ? GsonHelper.getAsBigDecimal(object, maxKey).intValueExact() : min;
        if (min < 0 || max < min) {
            throw new JsonParseException("invalid " + minKey + " and " + maxKey + " range");
        }
        return new Range(min, max);
    }

    private record RollContext(PlayerNpcEntity npc, Difficulty difficulty, Random random) {
    }

    private record Range(int min, int max) {
        int roll(Random random) {
            return (int) random.nextLong(this.min, (long) this.max + 1);
        }
    }

    private interface Grant {
        void grant(RollContext context);
    }

    private record Entry(Grant contents, Difficulty min, Difficulty max, PlayerNpcInterest interest,
                         double chance, Entry fallback) {
        Grant select(RollContext context) {
            int tier = context.difficulty().ordinal();
            if (tier < this.min.ordinal() || tier > this.max.ordinal()
                    || this.interest != null && !context.npc().hasInterest(this.interest)) {
                return null;
            }
            if (this.chance >= 1.0 || context.random().nextDouble() < this.chance) {
                return this.contents;
            }
            return this.fallback == null ? null : this.fallback.select(context);
        }

        void grant(RollContext context) {
            Grant selected = this.select(context);
            if (selected != null) {
                selected.grant(context);
            }
        }
    }

    private record ItemGrant(Item item, Range count, boolean unique, double windBurst) implements Grant {
        @Override
        public void grant(RollContext context) {
            if (this.unique && context.npc().hasInventoryItem(this.item)) {
                return;
            }
            int amount = this.count.roll(context.random());
            if (amount == 0) {
                return;
            }
            ItemStack stack = new ItemStack(this.item, amount);
            if (!stack.isDamageableItem()) {
                InventoryUtils.addItem(context.npc().getInventory(), stack);
                return;
            }
            // Roll wear separately for each generated copy. Stop when the inventory has no room.
            for (int i = 0; i < amount; i++) {
                ItemStack generated = stack.copyWithCount(1);
                generated.setDamageValue(EquipmentDataLoader.getRandomDamage(generated));
                if (windBurst > 0 && context.random().nextDouble() < windBurst) {
                    context.npc().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(Enchantments.WIND_BURST)
                            .ifPresent(enchantment -> generated.enchant(enchantment, 1));
                }
                if (!InventoryUtils.addItem(context.npc().getInventory(), generated)) {
                    break;
                }
            }
        }
    }

    private record Pool(List<Entry> children, Range picks) implements Grant {
        @Override
        public void grant(RollContext context) {
            if (this.picks == null) {
                for (Entry child : this.children) {
                    child.grant(context);
                }
                return;
            }

            List<Grant> eligible = new ArrayList<>();
            for (Entry child : this.children) {
                Grant selected = child.select(context);
                if (selected != null) {
                    eligible.add(selected);
                }
            }
            int max = Math.min(this.picks.max(), eligible.size());
            int count = new Range(Math.min(this.picks.min(), max), max).roll(context.random());
            for (int i = 0; i < count; i++) {
                eligible.remove(context.random().nextInt(eligible.size())).grant(context);
            }
        }
    }
}
