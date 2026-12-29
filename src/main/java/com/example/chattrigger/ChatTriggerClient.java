package com.example.chattrigger;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class ChatTriggerClient implements ClientModInitializer {
    public static List<TriggerRule> rules = new ArrayList<>();
    private static final List<PendingAction> pendingActions = new ArrayList<>();
    private static KeyBinding openGuiKey;

    private enum Phase {
        WAIT_DELAY,
        HOLDING,
        WAIT_RESTORE
    }

    private static class PendingAction {
        Phase phase = Phase.WAIT_DELAY;
        int remainingTicks;
        int holdTicks;
        int previousSlot = -1;
        TriggerRule rule;
        KeyBinding heldKeyBinding;
        InputUtil.Key heldInputKey;

        PendingAction(int delayTicks, TriggerRule rule) {
            this.remainingTicks = delayTicks;
            this.rule = rule;
        }
    }

    @Override
    public void onInitializeClient() {
        rules = TriggerConfig.load();

        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.chattrigger.open_gui",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_O,
                "category.chattrigger"
        ));

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) onChatReceived(message);
        });
        ClientReceiveMessageEvents.CHAT.register((message, signedMessage, sender, params, timestamp) -> {
            onChatReceived(message);
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openGuiKey.wasPressed()) {
                client.setScreen(new TriggerConfigScreen(client.currentScreen));
            }
            if (client.player == null || pendingActions.isEmpty()) return;

            Iterator<PendingAction> it = pendingActions.iterator();
            while (it.hasNext()) {
                PendingAction job = it.next();

                switch (job.phase) {
                    case WAIT_DELAY -> {
                        if (job.remainingTicks > 0) {
                            job.remainingTicks--;
                            break;
                        }
                        startAction(client, job);
                        if (job.phase != Phase.HOLDING && job.phase != Phase.WAIT_RESTORE) {
                            it.remove();
                        }
                    }
                    case HOLDING -> {
                        keepPressing(job);
                        job.remainingTicks--;
                        if (job.remainingTicks <= 0) {
                            releaseAction(client, job);
                            if (job.rule.restoreSlot && job.previousSlot >= 0) {
                                job.phase = Phase.WAIT_RESTORE;
                                job.remainingTicks = 2;
                            } else {
                                it.remove();
                            }
                        }
                    }
                    case WAIT_RESTORE -> {
                        if (job.remainingTicks > 0) {
                            job.remainingTicks--;
                            break;
                        }
                        restoreSlotIfNeeded(client, job);
                        it.remove();
                    }
                }
            }
        });
    }

    private void onChatReceived(Text message) {
        String plain = message.getString();
        long now = System.currentTimeMillis();

        for (TriggerRule rule : rules) {
            if (!rule.enabled || rule.text == null || rule.text.isEmpty()) continue;
            if (!plain.contains(rule.text)) continue;
            if (now - rule.lastTriggeredMs < 500) continue;

            rule.lastTriggeredMs = now;
            int ticks = Math.max(0, (int) Math.round(rule.delaySeconds * 20.0));
            pendingActions.add(new PendingAction(ticks, rule));
        }
    }

    private void startAction(MinecraftClient client, PendingAction job) {
        if (client.player == null || client.interactionManager == null) return;

        TriggerRule rule = job.rule;
        int prevSlot = client.player.getInventory().selectedSlot;
        int targetSlot = Math.max(0, Math.min(8, rule.hotbarSlot - 1));

        job.previousSlot = prevSlot;
        client.player.getInventory().selectedSlot = targetSlot;

        int holdTicks = Math.max(0, (int) Math.round(rule.holdSeconds * 20.0));
        job.holdTicks = holdTicks;

        if (holdTicks > 0) {
            job.phase = Phase.HOLDING;
            job.remainingTicks = holdTicks;
            beginPress(client, job);
        } else {
            executeSingleAction(client, rule);
            if (rule.restoreSlot && prevSlot != targetSlot) {
                job.phase = Phase.WAIT_RESTORE;
                job.remainingTicks = 2;
            }
        }
    }

    private void executeSingleAction(MinecraftClient client, TriggerRule rule) {
        if (client.player == null || client.interactionManager == null) return;

        switch (rule.action) {
            case "RIGHT" -> client.interactionManager.interactItem(client.player, Hand.MAIN_HAND);
            case "LEFT" -> {
                client.player.swingHand(Hand.MAIN_HAND);
                KeyBinding.onKeyPressed(client.options.attackKey.getDefaultKey());
            }
            case "KEY" -> {
                KeyBinding kb = findMatchingKeyBinding(client, rule);
                if (kb != null) {
                    KeyBinding.onKeyPressed(kb.getDefaultKey());
                    kb.setPressed(true);
                    kb.setPressed(false);
                }
            }
        }
    }

    private void beginPress(MinecraftClient client, PendingAction job) {
        TriggerRule rule = job.rule;
        switch (rule.action) {
            case "RIGHT" -> {
                job.heldKeyBinding = client.options.useKey;
                job.heldKeyBinding.setPressed(true);
                client.interactionManager.interactItem(client.player, Hand.MAIN_HAND);
            }
            case "LEFT" -> {
                job.heldKeyBinding = client.options.attackKey;
                job.heldKeyBinding.setPressed(true);
                client.player.swingHand(Hand.MAIN_HAND);
            }
            case "KEY" -> {
                KeyBinding kb = findMatchingKeyBinding(client, rule);
                if (kb != null) {
                    job.heldKeyBinding = kb;
                    kb.setPressed(true);
                } else {
                    job.heldInputKey = toInputKey(rule);
                    if (job.heldInputKey != null && client.getWindow() != null) {
                        InputUtil.setKeyPressed(client.getWindow().getHandle(), job.heldInputKey.getCode(), true);
                    }
                }
            }
        }
    }

    private void keepPressing(PendingAction job) {
        if (job.heldKeyBinding != null) {
            job.heldKeyBinding.setPressed(true);
        }
    }

    private void releaseAction(MinecraftClient client, PendingAction job) {
        if (job.heldKeyBinding != null) {
            job.heldKeyBinding.setPressed(false);
            job.heldKeyBinding = null;
        }
        if (job.heldInputKey != null && client.getWindow() != null) {
            InputUtil.setKeyPressed(client.getWindow().getHandle(), job.heldInputKey.getCode(), false);
            job.heldInputKey = null;
        }
    }

    private void restoreSlotIfNeeded(MinecraftClient client, PendingAction job) {
        if (client.player == null || !job.rule.restoreSlot || job.previousSlot < 0) return;
        int currentSlot = client.player.getInventory().selectedSlot;
        int targetSlot = Math.max(0, Math.min(8, job.rule.hotbarSlot - 1));
        if (currentSlot == targetSlot && job.previousSlot != targetSlot) {
            client.player.getInventory().selectedSlot = job.previousSlot;
        }
    }

    private InputUtil.Key toInputKey(TriggerRule rule) {
        if (rule.keyCode < 0) return null;
        InputUtil.Type type = "MOUSE".equals(rule.keyInputType)
                ? InputUtil.Type.MOUSE
                : InputUtil.Type.KEYSYM;
        return type.createFromCode(rule.keyCode);
    }

    private KeyBinding findMatchingKeyBinding(MinecraftClient client, TriggerRule rule) {
        InputUtil.Key targetKey = toInputKey(rule);
        for (KeyBinding kb : client.options.allKeys) {
            boolean matched = false;
            if (targetKey != null) {
                matched = (targetKey.getCategory() == InputUtil.Type.MOUSE)
                        ? kb.matchesMouse(targetKey.getCode())
                        : kb.matchesKey(targetKey.getCode(), 0);
            } else if (rule.keyName != null && !rule.keyName.isEmpty()) {
                matched = kb.getTranslationKey().equals(rule.keyName);
            }
            if (matched) return kb;
        }
        return null;
    }
}
