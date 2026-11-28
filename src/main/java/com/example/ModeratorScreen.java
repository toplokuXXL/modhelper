package com.example;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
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

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Кикнуть"), button -> {
            if (this.client != null && this.client.player != null) {
                this.client.player.networkHandler.sendChatCommand("kick " + targetPlayerName);
            }
            MinecraftClient.getInstance().setScreen(null);
        }).dimensions(centerX - 100, startY, 200, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Сделать скриншот"), button -> {
            // Логика скриншота в разработке
            MinecraftClient.getInstance().setScreen(null);
        }).dimensions(centerX - 100, startY + 30, 200, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Отмена"), button -> {
            MinecraftClient.getInstance().setScreen(null);
        }).dimensions(centerX - 100, startY + 60, 200, 20).build());
    }

    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 20, 0xFFFFFF);
        super.render(context, mouseX, mouseY, delta);
    }
}
