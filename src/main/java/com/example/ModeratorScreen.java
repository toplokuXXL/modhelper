package com.example;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class ModeratorScreen extends Screen {
    private final String targetPlayerName;

    public ModeratorScreen(String targetPlayerName) {
        super(Text.literal("Модерация: " + targetPlayerName));
        this.targetPlayerName = targetPlayerName;
    }

    protected void init() {
        int centerX = this.width / 2;
        int startY = this.height / 4;

        // Кнопка "Кикнуть"
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Кикнуть"), button -> {
            if (this.client != null && this.client.player != null) {
                this.client.player.networkHandler.sendChatCommand("kick " + targetPlayerName);
            }
            MinecraftClient.getInstance().setScreen(null);
        }).dimensions(centerX - 100, startY, 200, 20).build());

        // Кнопка "Отмена"
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Отмена"), button -> {
            MinecraftClient.getInstance().setScreen(null);
        }).dimensions(centerX - 100, startY + 40, 200, 20).build());
    }
    
    // Мы полностью убрали метод render(), так как он вызывает ошибки в 1.21.11
}
