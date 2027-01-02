package com.pla.smart_npc.client.gui.config;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.pla.smart_npc.SmartNpc;
import com.pla.smart_npc.config.SmartNpcConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.ConfigValue;
import net.minecraftforge.common.ForgeConfigSpec.ValueSpec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** A page is a draft of one registered TOML file. Rebuilding widgets never changes the spec. */
final class SpecScreen extends OceanScreen {
    private final ForgeConfigSpec spec;
    private final List<Setting> settings = new ArrayList<>();
    private Component error;
    private Action save;

    SpecScreen(Screen parent, String key, ForgeConfigSpec spec) {
        super(parent, tr(key));
        this.spec = spec;
        collect(spec.getValues());
    }

    private void collect(UnmodifiableConfig section) {
        for (Object value : section.valueMap().values()) {
            if (value instanceof UnmodifiableConfig child) collect(child);
            else if (value instanceof ConfigValue<?> config) settings.add(new Setting(config, spec.getSpec().get(config.getPath())));
        }
    }

    @Override
    protected void init() {
        super.init();
        int offset = 0;
        int control = Math.min(190, (right - left) / 3);
        int x = right - control - 52;
        for (Setting setting : settings) {
            Action label = new Action(left, 0, x - left - 4, 26, setting.label, () -> {}) {
                @Override
                void content(GuiGraphics g, int x, int y, int mx, int my) {
                    g.drawString(font, fit(getMessage().getString(), getWidth() - 10), x + 5, y + 4, setting.valid ? TEXT : ERROR, false);
                    g.drawString(font, fit(setting.path, getWidth() - 10), x + 5, y + 15, MUTED, false);
                }
            };
            label.active = false;
            row(label.hint(setting.help), offset);
            if (setting.value instanceof Boolean) {
                Action toggle = new Action(x, 0, control, 20, Component.empty(), () -> setting.value = !((Boolean) setting.value)) {
                    @Override
                    protected void renderWidget(GuiGraphics g, int mx, int my, float partialTick) {
                        selected = (Boolean) setting.value;
                        setMessage(selected ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF);
                        super.renderWidget(g, mx, my, partialTick);
                    }
                };
                row(toggle.hint(setting.help), offset + 3);
            } else if (setting.value instanceof List<?> list && !setting.isSpawn()) {
                row(new Action(x, 0, control, 20, tr("list", list.size()), () ->
                        minecraft.setScreen(new StringListScreen(this, setting.label, setting.help, list, values -> setting.value = values)))
                        .hint(setting.help), offset + 3);
            } else {
                var field = input(x, 0, control, setting.label, 128, setting.text, setting::parse);
                field.setTooltip(Tooltip.create(setting.help));
                row(field, offset + 4);
            }
            row(new Action(right - 48, 0, 41, 20, tr("restore"), () -> {
                setting.reset(setting.rule.getDefault());
                rebuildWidgets();
            }).hint(tr("reset", setting.rule.getDefault().toString())), offset + 3);
            offset += 30;
        }
        button(right - 143, height - 25, 65, CommonComponents.GUI_CANCEL, this::onClose);
        save = button(right - 74, height - 25, 74, tr("save"), this::commit).primary();
    }

    @Override
    void drawPage(GuiGraphics g, int mouseX, int mouseY) {
        save.active = settings.stream().allMatch(s -> s.valid);
        Component message = error != null ? error : tr(save.active ? "settings_hint" : "invalid");
        g.drawString(font, fit(message.getString(), right - left - 150), left, height - 19, save.active && error == null ? MUTED : ERROR);
    }

    private void commit() {
        if (settings.stream().anyMatch(s -> !s.valid)) return;
        List<Setting> changes = settings.stream().filter(s -> !Objects.equals(s.value, s.initial)).toList();
        if (changes.stream().anyMatch(s -> !Objects.equals(s.config.get(), s.initial))) {
            error = tr("stale");
            return;
        }
        if (!changes.isEmpty()) {
            try {
                changes.forEach(s -> s.config.set(s.value));
                spec.save();
            } catch (RuntimeException failure) {
                changes.forEach(s -> s.config.set(s.initial));
                SmartNpc.LOGGER.error("Could not save Smart NPC settings", failure);
                error = tr("failed");
                return;
            }
        }
        onClose();
    }

    private static final class Setting {
        final ConfigValue<Object> config;
        final ValueSpec rule;
        final Object initial;
        final String path;
        final Component label, help;
        Object value;
        String text;
        boolean valid;

        @SuppressWarnings("unchecked")
        Setting(ConfigValue<?> config, ValueSpec rule) {
            this.config = (ConfigValue<Object>) config;
            this.rule = rule;
            initial = config.get();
            path = String.join(".", config.getPath());
            label = tr("value." + path);
            help = Component.literal(Objects.toString(rule.getComment(), path)
                    + (rule.getRange() == null ? "" : "\n" + rule.getRange()));
            reset(initial);
        }

        void reset(Object value) {
            this.value = value;
            text = value instanceof List<?> list ? String.join(", ", list.stream().map(Object::toString).toList()) : value.toString();
            valid = true;
        }

        boolean isSpawn() {
            return config.equals(SmartNpcConfig.PLAYER_NPC_SPAWN);
        }

        void parse(String input) {
            text = input;
            valid = false;
            try {
                String raw = input.trim();
                if (isSpawn()) {
                    List<Integer> spawn = Arrays.stream(raw.split(",", -1)).map(String::trim).map(Integer::valueOf).toList();
                    if (spawn.size() != 3 || spawn.get(0) < 0 || spawn.get(0) > 1000 || spawn.get(1) < 1
                            || spawn.get(2) < spawn.get(1) || spawn.get(2) > 64) return;
                    value = spawn;
                } else if (initial instanceof Integer) value = Integer.valueOf(raw);
                else if (initial instanceof Double) {
                    double number = Double.parseDouble(raw);
                    if (!Double.isFinite(number)) return;
                    value = number;
                } else value = raw;
                valid = rule.test(value);
            } catch (NumberFormatException ignored) {
                // Incomplete numbers are expected while typing.
            }
        }
    }
}
