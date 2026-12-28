package com.example.autoattack;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;

public class AutoAttackClient implements ClientModInitializer {

    private static boolean enabled = true;
    private static boolean pendingAutoAttack = false;
    private static int delayTicks = 0;

    // 20 tick = 1 giây. Đổi thành 60 (3 giây) nếu máy tải chunk lâu.
    private static final int RECONNECT_DELAY_TICKS = 30;

    @Override
    public void onInitializeClient() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (enabled) {
                pendingAutoAttack = true;
                delayTicks = RECONNECT_DELAY_TICKS;
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            pendingAutoAttack = false;
            delayTicks = 0;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!pendingAutoAttack) {
                return;
            }

            if (client.player == null || client.level == null || client.screen != null) {
                return;
            }

            if (delayTicks > 0) {
                delayTicks--;
                return;
            }

            KeyMapping attackKey = client.options.keyAttack;
            if (!attackKey.isDown()) {
                attackKey.setDown(true);
            }

            pendingAutoAttack = false;
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommandManager.literal("autoattack")
                .executes(context -> {
                    enabled = !enabled;
                    String status = enabled ? "§aĐÃ BẬT" : "§cĐÃ TẮT";
                    context.getSource().sendFeedback(
                        Component.literal("§7[AutoAttack] Tự đập block sau reconnect: " + status)
                    );
                    return 1;
                })
            );
        });
    }
}
