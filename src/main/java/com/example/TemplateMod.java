package com.example;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import org.lwjgl.glfw.GLFW;

public class TemplateMod implements ModInitializer {
    private static KeyMapping openMenuKey;

    @Override
    public void onInitialize() {
        if (FabricLoader.getInstance().getEnvironmentType() != EnvType.CLIENT) return;

        KeyMapping.Category modCategory = KeyMapping.Category.register(
                ResourceLocation.fromNamespaceAndPath("template-mod", "main")
        );

        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "Открыть меню модератора",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                modCategory
        ));

        // 1. Открытие по Shift + ЛКМ на игрока
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClientSide() && entity instanceof Player target && player.isShiftKeyDown()) {
                Minecraft.getInstance().execute(() ->
                        Minecraft.getInstance().setScreen(new ModActionScreen(target.getName().getString()))
                );
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        // 2. Открытие по клавише R при наведении на игрока
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenuKey.consumeClick()) {
                if (client.hitResult instanceof EntityHitResult entityHit
                        && entityHit.getEntity() instanceof Player target) {
                    client.setScreen(new ModActionScreen(target.getName().getString()));
                }
            }
        });
    }

    public static class ModActionScreen extends Screen {
        private final String targetName;
        private boolean warnMode = false;
        private EditBox daysField;
        private EditBox reasonField;

        public ModActionScreen(String targetName) {
            super(Component.literal("Меню модератора"));
            this.targetName = targetName;
        }

        @Override
        protected void init() {
            this.clearWidgets();
            int centerX = this.width / 2;
            int centerY = this.height / 2;

            if (!warnMode) {
                this.addRenderableWidget(Button.builder(Component.literal("§cВызвать на СС (/ss)"), button -> {
                    sendCommand("ss " + targetName);
                }).bounds(centerX - 85, centerY - 35, 170, 22).build());

                this.addRenderableWidget(Button.builder(Component.literal("§bТелепорт (/tp)"), button -> {
                    sendCommand("tp " + targetName);
                }).bounds(centerX - 85, centerY - 8, 170, 22).build());

                this.addRenderableWidget(Button.builder(Component.literal("§eВыдать Warn (/warn)"), button -> {
                    this.warnMode = true;
                    this.init();
                }).bounds(centerX - 85, centerY + 19, 170, 22).build());
            } else {
                daysField = new EditBox(this.font, centerX - 85, centerY - 32, 170, 20, Component.literal("Дни"));
                daysField.setHint(Component.literal("Сколько дней (например: 7d)"));
                this.addRenderableWidget(daysField);

                reasonField = new EditBox(this.font, centerX - 85, centerY - 6, 170, 20, Component.literal("Причина"));
                reasonField.setHint(Component.literal("Причина варна..."));
                this.addRenderableWidget(reasonField);

                this.addRenderableWidget(Button.builder(Component.literal("§aВыдать Warn"), button -> {
                    String days = daysField.getValue().trim();
                    String reason = reasonField.getValue().trim();
                    if (!days.isEmpty() && !reason.isEmpty()) {
                        sendCommand("warn " + targetName + " " + days + " " + reason);
                    }
                }).bounds(centerX - 85, centerY + 22, 110, 20).build());

                this.addRenderableWidget(Button.builder(Component.literal("Назад"), button -> {
                    this.warnMode = false;
                    this.init();
                }).bounds(centerX + 30, centerY + 22, 55, 20).build());
            }
        }

        private void sendCommand(String commandWithoutSlash) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getConnection() != null) {
                mc.getConnection().sendCommand(commandWithoutSlash);
            }
            this.onClose();
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            this.renderBackground(graphics, mouseX, mouseY, delta);
            int centerX = this.width / 2;
            int centerY = this.height / 2;
            int boxWidth = 196;
            int boxHeight = 115;
            int left = centerX - boxWidth / 2;
            int top = centerY - boxHeight / 2 - 5;

            graphics.fill(left, top, left + boxWidth, top + boxHeight, 0xCC121218);
            graphics.renderOutline(left, top, boxWidth, boxHeight, 0xFF6C5CE7);
            graphics.drawCenteredString(this.font, Component.literal("Игрок: §f§l" + targetName), centerX, top + 8, 0xFFA29BFE);

            super.render(graphics, mouseX, mouseY, delta);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
