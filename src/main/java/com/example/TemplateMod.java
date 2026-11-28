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
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class TemplateMod implements ModInitializer {
    private static KeyMapping openMenuKey;

    @Override
    public void onInitialize() {
        if (FabricLoader.getInstance().getEnvironmentType() != EnvType.CLIENT) return;

        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "Открыть меню модератора",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                KeyMapping.Category.MISC
        ));

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClientSide() && entity instanceof Player target && player.isShiftKeyDown()) {
                Minecraft.getInstance().execute(() ->
                        Minecraft.getInstance().setScreen(new ModActionScreen(target.getName().getString()))
                );
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenuKey.consumeClick()) {
                if (client.player == null) continue;
                String target = client.player.getName().getString();
                if (client.hitResult instanceof EntityHitResult entityHit
                        && entityHit.getEntity() instanceof Player aimedPlayer) {
                    target = aimedPlayer.getName().getString();
                }
                client.setScreen(new ModActionScreen(target));
            }
        });
    }

    public static class ModActionScreen extends Screen {
        private String targetName;
        private String searchQuery = "";
        private boolean warnMode = false;
        private EditBox searchField;
        private EditBox daysField;
        private EditBox reasonField;
        private int scrollOffset = 0;

        public ModActionScreen(String initialTarget) {
            super(Component.literal("ModHelper Visuals"));
            this.targetName = initialTarget;
        }

        private List<String> getFilteredPlayers() {
            List<String> names = new ArrayList<>();
            Minecraft mc = Minecraft.getInstance();
            String query = searchQuery.toLowerCase(Locale.ROOT).trim();

            if (mc.getConnection() != null) {
                for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
                    String name = info.getProfile().name();
                    if (query.isEmpty() || name.toLowerCase(Locale.ROOT).contains(query)) {
                        names.add(name);
                    }
                }
            }
            names.sort(String.CASE_INSENSITIVE_ORDER);
            return names;
        }

        @Override
        protected void init() {
            this.clearWidgets();
            int totalWidth = 320;
            int totalHeight = 180;
            int left = (this.width - totalWidth) / 2;
            int top = (this.height - totalHeight) / 2;

            searchField = new EditBox(this.font, left + 8, top + 24, 102, 16, Component.literal("Поиск"));
            searchField.setHint(Component.literal("Поиск ника..."));
            searchField.setValue(searchQuery);
            searchField.setResponder(text -> {
                this.searchQuery = text;
                this.scrollOffset = 0;
                this.rebuildPlayerButtons();
            });
            this.addRenderableWidget(searchField);
            rebuildAllButtons(left, top);
        }

        private void rebuildPlayerButtons() {
            int totalWidth = 320;
            int totalHeight = 180;
            int left = (this.width - totalWidth) / 2;
            int top = (this.height - totalHeight) / 2;
            this.clearWidgets();
            this.addRenderableWidget(searchField);
            rebuildAllButtons(left, top);
        }
        private void rebuildAllButtons(int left, int top) {
            List<String> players = getFilteredPlayers();
            int maxVisible = 6;
            if (scrollOffset > Math.max(0, players.size() - maxVisible)) {
                scrollOffset = Math.max(0, players.size() - maxVisible);
            }

            for (int i = 0; i < Math.min(maxVisible, players.size()); i++) {
                String playerName = players.get(i + scrollOffset);
                boolean isSelected = playerName.equalsIgnoreCase(targetName);
                int btnY = top + 45 + i * 21;

                this.addRenderableWidget(new VisualButton(
                        left + 8, btnY, 102, 18,
                        playerName,
                        isSelected ? 0xFF6C5CE7 : 0xFF1E1E28,
                        isSelected ? 0xFF7D6EE8 : 0xFF2B2B3A,
                        btn -> {
                            this.targetName = playerName;
                            this.rebuildPlayerButtons();
                        }
                ));
            }

            int rightX = left + 124;
            int btnWidth = 186;

            if (!warnMode) {
                this.addRenderableWidget(new VisualButton(
                        rightX, top + 36, btnWidth, 25,
                        "§c⚡ Вызвать на СС (/ss)",
                        0xFF2A1820, 0xFF4A2030,
                        btn -> sendCommand("ss " + targetName)
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 68, btnWidth, 25,
                        "§b👁 Спектатор + TP (/tp)",
                        0xFF162636, 0xFF1F3B54,
                        btn -> teleportInSpectator(targetName)
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 100, btnWidth, 25,
                        "§e⚠ Выдать Warn (/warn)",
                        0xFF2E2616, 0xFF4D3E1E,
                        btn -> {
                            this.warnMode = true;
                            this.rebuildPlayerButtons();
                        }
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 138, btnWidth, 22,
                        "§7Режим наблюдателя (/gm 3)",
                        0xFF1C1C26, 0xFF2A2A38,
                        btn -> sendCommand("gamemode spectator")
                ));
            } else {
                daysField = new EditBox(this.font, rightX, top + 38, btnWidth, 20, Component.literal("Дни"));
                daysField.setHint(Component.literal("Срок (напр: 7d или 7)"));
                this.addRenderableWidget(daysField);

                reasonField = new EditBox(this.font, rightX, top + 68, btnWidth, 20, Component.literal("Причина"));
                reasonField.setHint(Component.literal("Причина варна..."));
                this.addRenderableWidget(reasonField);

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 100, 120, 24,
                        "§a✔ Выдать Warn",
                        0xFF163322, 0xFF1E4D32,
                        btn -> {
                            String days = daysField.getValue().trim();
                            String reason = reasonField.getValue().trim();
                            if (!days.isEmpty() && !reason.isEmpty()) {
                                sendCommand("warn " + targetName + " " + days + " " + reason);
                            }
                        }
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX + 126, top + 100, 60, 24,
                        "Назад",
                        0xFF252530, 0xFF353545,
                        btn -> {
                            this.warnMode = false;
                            this.rebuildPlayerButtons();
                        }
                ));
            }
        }

        private void teleportInSpectator(String target) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getConnection() != null) {
                mc.getConnection().sendCommand("gamemode spectator");
                CompletableFuture.delayedExecutor(150, TimeUnit.MILLISECONDS).execute(() ->
                        mc.execute(() -> {
                            if (mc.getConnection() != null) {
                                mc.getConnection().sendCommand("tp " + target);
                            }
                        })
                );
            }
            this.onClose();
        }

        private void sendCommand(String commandWithoutSlash) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getConnection() != null) {
                mc.getConnection().sendCommand(commandWithoutSlash);
            }
            this.onClose();
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            List<String> players = getFilteredPlayers();
            if (players.size() > 6) {
                if (scrollY < 0 && scrollOffset < players.size() - 6) {
                    scrollOffset++;
                    this.rebuildPlayerButtons();
                } else if (scrollY > 0 && scrollOffset > 0) {
                    scrollOffset--;
                    this.rebuildPlayerButtons();
                }
            }
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            graphics.fill(0, 0, this.width, this.height, 0x8808080C);

            int totalWidth = 320;
            int totalHeight = 180;
            int left = (this.width - totalWidth) / 2;
            int top = (this.height - totalHeight) / 2;

            graphics.fill(left, top, left + totalWidth, top + totalHeight, 0xE6111118);
            graphics.fill(left, top, left + totalWidth, top + 2, 0xFF7C4DFF);
            graphics.renderOutline(left, top, totalWidth, totalHeight, 0xFF2D2D3D);
            graphics.fill(left + 116, top + 6, left + 117, top + totalHeight - 6, 0xFF262636);

            graphics.drawString(this.font, Component.literal("§7Игроки онлайн"), left + 10, top + 10, 0xFFAAAAAA, false);
            graphics.drawString(this.font, Component.literal("§7Цель: §f§l" + targetName), left + 124, top + 10, 0xFFFFFFFF, false);

            super.render(graphics, mouseX, mouseY, delta);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    public static class VisualButton extends AbstractButton {
        private final int baseColor;
        private final int hoverColor;
        private final Consumer<VisualButton> onPress;

        public VisualButton(int x, int y, int width, int height, String text, int baseColor, int hoverColor, Consumer<VisualButton> onPress) {
            super(x, y, width, height, Component.literal(text));
            this.baseColor = baseColor;
            this.hoverColor = hoverColor;
            this.onPress = onPress;
        }

        @Override
        public void onPress() {
            this.onPress.accept(this);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            int color = this.isHoveredOrFocused() ? hoverColor : baseColor;
            int borderColor = this.isHoveredOrFocused() ? 0xFF7C4DFF : 0xFF2E2E3E;

            graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, color);
            graphics.renderOutline(this.getX(), this.getY(), this.width, this.height, borderColor);

            int textX = this.getX() + (this.width - Minecraft.getInstance().font.width(this.getMessage())) / 2;
            int textY = this.getY() + (this.height - 8) / 2;
            graphics.drawString(Minecraft.getInstance().font, this.getMessage(), textX, textY, 0xFFFFFFFF, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {
            this.defaultButtonNarrationText(narration);
        }
    }
}
