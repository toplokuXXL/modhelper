package com.example;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TemplateModClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("template-mod");
    
    // Создаем клавишу (Правый Shift)
    public static KeyBinding moderatorMenuKey;

    @Override
    public void onInitializeClient() {
        LOGGER.info("Client side initialized!");

        // 1. РЕГИСТРАЦИЯ КЛАВИШИ (Правый Shift)
        moderatorMenuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.modhelper.menu",
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_RIGHT_SHIFT,
            "category.modhelper"
        ));

        // 2. ОТКРЫТИЕ МЕНЮ ПРИ НАЖАТИИ КЛАВИШИ
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;
            while (moderatorMenuKey.wasPressed()) {
                client.setScreen(new ModeratorMainScreen());
            }
        });

        // 3. КЛИК ПО ИГРОКУ (Shift + ЛКМ)
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!world.isClient()) return ActionResult.PASS;
            
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null || !client.player.hasPermissionLevel(2)) {
                return ActionResult.PASS; 
            }

            // Если зажат Shift (игрок крадется) и это другой игрок
            if (player.isSneaking() && entity instanceof PlayerEntity target && target != client.player) {
                client.execute(() -> {
                    client.setScreen(new ModeratorScreen(target.getGameProfile().getName()));
                });
                return ActionResult.SUCCESS;
            }

            return ActionResult.PASS;
        });
    }
}
