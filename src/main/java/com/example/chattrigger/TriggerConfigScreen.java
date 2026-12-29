package com.example.chattrigger;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class TriggerConfigScreen extends Screen {
    private final Screen parent;
    private final List<RowWidgets> rows = new ArrayList<>();
    private int scrollOffset = 0;

    private int listeningRowIndex = -1;

    private static class RowWidgets {
        int ruleIndex;
        TriggerRule rule;
        TextFieldWidget textField;
        TextFieldWidget delayField;
        TextFieldWidget slotField;
        TextFieldWidget holdField;
        ButtonWidget actionBtn;
        ButtonWidget restoreBtn;
        ButtonWidget keyCaptureBtn;
        ButtonWidget deleteBtn;
    }

    public TriggerConfigScreen(Screen parent) {
        super(Text.literal("Chat Trigger Rules"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        clearChildren();
        rows.clear();

        int startY = 36;
        int rowHeight = 26;
        int visibleCount = Math.max(1, (this.height - 90) / rowHeight);

        for (int i = 0; i < visibleCount; i++) {
            int index = i + scrollOffset;
            if (index >= ChatTriggerClient.rules.size()) break;

            TriggerRule rule = ChatTriggerClient.rules.get(index);
            int y = startY + i * rowHeight;

            RowWidgets rw = new RowWidgets();
            rw.ruleIndex = index;
            rw.rule = rule;

            rw.textField = new TextFieldWidget(textRenderer, 10, y, 110, 20, Text.literal("text"));
            rw.textField.setMaxLength(128);
            rw.textField.setText(rule.text);
            rw.textField.setChangedListener(s -> rule.text = s);
            addDrawableChild(rw.textField);

            rw.delayField = new TextFieldWidget(textRenderer, 124, y, 36, 20, Text.literal("sec"));
            rw.delayField.setText(String.valueOf(rule.delaySeconds));
            rw.delayField.setChangedListener(s -> {
                try {
                    rule.delaySeconds = Math.max(0.0, Double.parseDouble(s));
                } catch (NumberFormatException ignored) {}
            });
            addDrawableChild(rw.delayField);

            rw.slotField = new TextFieldWidget(textRenderer, 164, y, 24, 20, Text.literal("slot"));
            rw.slotField.setText(String.valueOf(rule.hotbarSlot));
            rw.slotField.setChangedListener(s -> {
                try {
                    int v = Integer.parseInt(s);
                    rule.hotbarSlot = Math.max(1, Math.min(9, v));
                } catch (NumberFormatException ignored) {}
            });
            addDrawableChild(rw.slotField);

            rw.holdField = new TextFieldWidget(textRenderer, 192, y, 36, 20, Text.literal("hold"));
            rw.holdField.setText(String.valueOf(rule.holdSeconds));
            rw.holdField.setChangedListener(s -> {
                try {
                    rule.holdSeconds = Math.max(0.0, Double.parseDouble(s));
                } catch (NumberFormatException ignored) {}
            });
            addDrawableChild(rw.holdField);

            rw.actionBtn = ButtonWidget.builder(Text.literal(rule.action), btn -> {
                rule.action = switch (rule.action) {
                    case "RIGHT" -> "LEFT";
                    case "LEFT" -> "KEY";
                    default -> "RIGHT";
                };
                btn.setMessage(Text.literal(rule.action));
                updateKeyButtonState(rw);
            }).dimensions(232, y, 48, 20).build();
            addDrawableChild(rw.actionBtn);

            rw.restoreBtn = ButtonWidget.builder(getRestoreLabel(rule), btn -> {
                rule.restoreSlot = !rule.restoreSlot;
                btn.setMessage(getRestoreLabel(rule));
            }).dimensions(284, y, 46, 20).build();
            addDrawableChild(rw.restoreBtn);

            rw.keyCaptureBtn = ButtonWidget.builder(getKeyLabel(rule, index), btn -> {
                listeningRowIndex = (listeningRowIndex == index) ? -1 : index;
                refreshKeyButtons();
            }).dimensions(334, y, 114, 20).build();
            updateKeyButtonState(rw);
            addDrawableChild(rw.keyCaptureBtn);

            rw.deleteBtn = ButtonWidget.builder(Text.literal("X"), btn -> {
                if (listeningRowIndex == index) listeningRowIndex = -1;
                ChatTriggerClient.rules.remove(index);
                init();
            }).dimensions(452, y, 22, 20).build();
            addDrawableChild(rw.deleteBtn);

            rows.add(rw);
        }

        int bottomY = this.height - 30;
        addDrawableChild(ButtonWidget.builder(Text.literal("+ 行を追加"), btn -> {
            ChatTriggerClient.rules.add(new TriggerRule());
            init();
        }).dimensions(10, bottomY, 90, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("保存して閉じる"), btn -> {
            listeningRowIndex = -1;
            TriggerConfig.save(ChatTriggerClient.rules);
            if (client != null) client.setScreen(parent);
        }).dimensions(this.width - 110, bottomY, 100, 20).build());
    }

    private Text getRestoreLabel(TriggerRule rule) {
        return rule.restoreSlot ? Text.literal("§a戻:ON") : Text.literal("§7戻:OFF");
    }

    private void updateKeyButtonState(RowWidgets rw) {
        boolean isKeyAction = "KEY".equals(rw.rule.action);
        rw.keyCaptureBtn.active = isKeyAction;
        rw.keyCaptureBtn.setMessage(getKeyLabel(rw.rule, rw.ruleIndex));
    }

    private void refreshKeyButtons() {
        for (RowWidgets rw : rows) {
            updateKeyButtonState(rw);
        }
    }

    private Text getKeyLabel(TriggerRule rule, int index) {
        if (listeningRowIndex == index) {
            return Text.literal("§e[キー押下/Esc]");
        }
        if (rule.keyCode < 0) {
            return Text.literal("§7未設定");
        }
        InputUtil.Key key = toInputKey(rule);
        String boundName = findMatchingKeyBindingName(key);
        if (boundName != null) {
            return Text.literal(boundName + " (" + key.getLocalizedText().getString() + ")");
        }
        return key.getLocalizedText();
    }

    private InputUtil.Key toInputKey(TriggerRule rule) {
        InputUtil.Type type = "MOUSE".equals(rule.keyInputType)
                ? InputUtil.Type.MOUSE
                : InputUtil.Type.KEYSYM;
        return type.createFromCode(rule.keyCode);
    }

    private String findMatchingKeyBindingName(InputUtil.Key key) {
        if (client == null || client.options == null) return null;
        for (KeyBinding kb : client.options.allKeys) {
            if (kb.matchesKey(key.getCode(), 0) || kb.matchesMouse(key.getCode())) {
                return Text.translatable(kb.getTranslationKey()).getString();
            }
        }
        return null;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (listeningRowIndex >= 0 && listeningRowIndex < ChatTriggerClient.rules.size()) {
            TriggerRule rule = ChatTriggerClient.rules.get(listeningRowIndex);
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                listeningRowIndex = -1;
                refreshKeyButtons();
                return true;
            }
            rule.keyInputType = "KEYSYM";
            rule.keyCode = keyCode;
            rule.keyName = InputUtil.Type.KEYSYM.createFromCode(keyCode).getTranslationKey();
            listeningRowIndex = -1;
            refreshKeyButtons();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (listeningRowIndex >= 0 && listeningRowIndex < ChatTriggerClient.rules.size()) {
            TriggerRule rule = ChatTriggerClient.rules.get(listeningRowIndex);
            rule.keyInputType = "MOUSE";
            rule.keyCode = button;
            rule.keyName = InputUtil.Type.MOUSE.createFromCode(button).getTranslationKey();
            listeningRowIndex = -1;
            refreshKeyButtons();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);
        String hint = listeningRowIndex >= 0
                ? "§eキーまたはマウスボタンを押してください（Escでキャンセル）"
                : "Text      | Delay | Slot | Hold  | Action | Restore | Key";
        context.drawTextWithShadow(textRenderer, hint, 10, 18, 0xFFFFFF);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (listeningRowIndex >= 0) return true;
        if (verticalAmount < 0 && scrollOffset + 1 < ChatTriggerClient.rules.size()) {
            scrollOffset++;
            init();
            return true;
        } else if (verticalAmount > 0 && scrollOffset > 0) {
            scrollOffset--;
            init();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void close() {
        listeningRowIndex = -1;
        TriggerConfig.save(ChatTriggerClient.rules);
        if (client != null) client.setScreen(parent);
    }
}
