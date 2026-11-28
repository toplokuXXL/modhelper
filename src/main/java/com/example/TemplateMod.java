package com.example;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.EntityHitResult;
import org.lwjgl.glfw.GLFW;

public class TemplateMod implements ModInitializer {
    private static KeyBinding openMenuKey;

    @Override
    public void onInitialize() {
        if (FabricLoader.getInstance().getEnvironmentType() != EnvType.CLIENT) return;

        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Открыть меню модератора",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                "ModHelper"
        ));

        // 1. Открытие по Shift + ЛКМ на игрока
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClient && entity instanceof PlayerEntity target && player.isSneaking()) {
                MinecraftClient.getInstance().execute(() ->
                        MinecraftClient.getInstance().setScreen(new ModActionScreen(target.getName().getString()))
                );
                return ActionResult.FAIL;
            }
            return ActionResult.PASS;
        });

        // 2. Открытие по клавише R при наведении на игрока
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenuKey.wasPressed()) {
                if (client.crosshairTarget instanceof EntityHitResult entityHit
                        && entityHit.getEntity() instanceof PlayerEntity target) {
                    client.setScreen(new ModActionScreen(target.getName().getString()));
                }
            }
        });
    }

    public static class ModActionScreen extends Screen {
        private final String targetName;
        private boolean warnMode = false;
        private TextFieldWidget daysField;
        private TextFieldWidget reasonField;

        public ModActionScreen(String targetName) {
            super(Text.literal("Меню модератора"));
            this.targetName = targetName;
        }

        @Override
        protected void init() {
            this.clearChildren();
            int centerX = this.width / 2;
            int centerY = this.height / 2;

            if (!warnMode) {
                this.addDrawableChild(ButtonWidget.builder(Text.literal("§cВызвать на СС (/ss)"), button -> {
                    sendCommand("ss " + targetName);
                }).dimensions(centerX - 85, centerY - 35, 170, 22).build());

                this.addDrawableChild(ButtonWidget.builder(Text.literal("§bТелепорт (/tp)"), button -> {
                    sendCommand("tp " + targetName);
                }).dimensions(centerX - 85, centerY - 8, 170, 22).build());

                this.addDrawableChild(ButtonWidget.builder(Text.literal("§eВыдать Warn (/warn)"), button -> {
                    this.warnMode = true;
                    this.init();
                }).dimensions(centerX - 85, centerY + 19, 170, 22).build());
            } else {
                daysField = new TextFieldWidget(this.textRenderer, centerX - 85, centerY - 32, 170, 20, Text.literal("Дни"));
                daysField.setPlaceholder(Text.literal("Сколько дней (например: 7d)"));
                this.addDrawableChild(daysField);

                reasonField = new TextFieldWidget(this.textRenderer, centerX - 85, centerY - 6, 170, 20, Text.literal("Причина"));
                reasonField.setPlaceholder(Text.literal("Причина варна..."));
                this.addDrawableChild(reasonField);

                this.addDrawableChild(ButtonWidget.builder(Text.literal("§aВыдать Warn"), button -> {
                    String days = daysField.getText().trim();
                    String reason = reasonField.getText().trim();
                    if (!days.isEmpty() && !reason.isEmpty()) {
                        sendCommand("warn " + targetName + " " + days + " " + reason);
                    }
                }).dimensions(centerX - 85, centerY + 22, 110, 20).build());

                this.addDrawableChild(ButtonWidget.builder(Text.literal("Назад"), button -> {
                    this.warnMode = false;
                    this.init();
                }).dimensions(centerX + 30, centerY + 22, 55, 20).build());
            }
        }

        private void sendCommand(String commandWithoutSlash) {
            if (this.client != null && this.client.getNetworkHandler() != null) {
                this.client.getNetworkHandler().sendChatCommand(commandWithoutSlash);
            }
            this.close();
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            this.renderBackground(context, mouseX, mouseY, delta);
            int centerX = this.width / 2;
            int centerY = this.height / 2;
            int boxWidth = 196;
            int boxHeight = 115;
            int left = centerX - boxWidth / 2;
            int top = centerY - boxHeight / 2 - 5;

            context.fill(left, top, left + boxWidth, top + boxHeight, 0xCC121218);
            context.drawBorder(left, top, boxWidth, boxHeight, 0xFF6C5CE7);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("Игрок: §f§l" + targetName), centerX, top + 8, 0xFFA29BFE);

            super.render(context, mouseX, mouseY, delta);
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }
}

