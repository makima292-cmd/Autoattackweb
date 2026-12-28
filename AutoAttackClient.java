package com.example.autoattack;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.HitResult;
import org.lwjgl.glfw.GLFW;

import java.util.concurrent.ThreadLocalRandom;

public class AutoAttackClient implements ClientModInitializer {

    private static boolean enabled = true;
    private static boolean pendingAutoAttack = false;
    private static int delayTicks = 0;

    // 20 tick = 1 giây -> ngẫu nhiên từ 2 giây (40 tick) đến 5 giây (100 tick)
    private static final int MIN_DELAY_TICKS = 40;
    private static final int MAX_DELAY_TICKS = 100;

    private static KeyMapping toggleKey;

    @Override
    public void onInitializeClient() {
        // Đăng ký phím tắt mặc định là phím K (đổi được trong Options -> Controls -> Key Binds -> Miscellaneous)
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "Toggle AutoAttack",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_K,
            KeyMapping.Category.MISC
        ));

        // Khi kết nối vào server, chọn ngẫu nhiên độ trễ 2–5 giây
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (enabled) {
                pendingAutoAttack = true;
                delayTicks = ThreadLocalRandom.current().nextInt(MIN_DELAY_TICKS, MAX_DELAY_TICKS + 1);
            }
        });

        // Xóa trạng thái chờ khi mất kết nối
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            pendingAutoAttack = false;
            delayTicks = 0;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Xử lý bấm phím tắt bật/tắt mod
            while (toggleKey.consumeClick()) {
                enabled = !enabled;
                if (!enabled) {
                    pendingAutoAttack = false;
                    delayTicks = 0;
                }
                if (client.player != null) {
                    String status = enabled ? "§aĐÃ BẬT" : "§cĐÃ TẮT";
                    client.player.displayClientMessage(
                        Component.literal("§7[AutoAttack] Tự đập block sau reconnect: " + status),
                        true
                    );
                }
            }

            if (!pendingAutoAttack || !enabled) {
                return;
            }

            // Đợi tải xong nhân vật và tắt hết màn hình loading/menu
            if (client.player == null || client.level == null || client.screen != null) {
                return;
            }

            if (delayTicks > 0) {
                delayTicks--;
                return;
            }

            // Chỉ tự đập khi tâm ngắm đang chỉ vào block
            if (client.hitResult != null && client.hitResult.getType() == HitResult.Type.BLOCK) {
                KeyMapping attackKey = client.options.keyAttack;
                if (!attackKey.isDown()) {
                    attackKey.setDown(true);
                }
            }

            pendingAutoAttack = false;
        });

        // Giữ lệnh /autoattack dự phòng
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommandManager.literal("autoattack")
                .executes(context -> {
                    enabled = !enabled;
                    if (!enabled) {
                        pendingAutoAttack = false;
                        delayTicks = 0;
                    }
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
