package com.example;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class ModeratorMainScreen extends Screen {
    
    public ModeratorMainScreen() {
        super(Text.literal("ModHelper - Главное меню"));
    }

    protected void init() {
        int centerX = this.width / 2;
        int startY = this.height / 4;

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Список игроков"), button -> {
            if (this.client != null && this.client.player != null) {
                this.client.player.sendMessage(Text.literal("Меню игроков в разработке"), false);
            }
        }).dimensions(centerX - 100, startY, 200, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), button -> {
            MinecraftClient.getInstance().setScreen(null);
        }).dimensions(centerX - 100, startY + 40, 200, 20).build());
    }

    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 20, 0xFFFFFF);
        super.render(context, mouseX, mouseY, delta);
    }
}
