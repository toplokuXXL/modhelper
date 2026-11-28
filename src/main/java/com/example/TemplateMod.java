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
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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
        private int mode = 0; // 0 = главное, 1 = правила игры (3.1-3.8), 2 = правила чата (4.1-4.6)
        private EditBox searchField;
        private int scrollOffset = 0;

        public ModActionScreen(String initialTarget) {
            super(Component.literal("PvPCult ModHelper"));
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
            int totalWidth = 350;
            int totalHeight = 205;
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
            int totalWidth = 350;
            int totalHeight = 205;
            int left = (this.width - totalWidth) / 2;
            int top = (this.height - totalHeight) / 2;
            this.clearWidgets();
            this.addRenderableWidget(searchField);
            rebuildAllButtons(left, top);
        }
        private void rebuildAllButtons(int left, int top) {
            List<String> players = getFilteredPlayers();
            int maxVisible = 7;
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

            int rightX = left + 122;
            int btnWidth = 218;
            int halfW = 107;

            if (mode == 0) {
                this.addRenderableWidget(new VisualButton(
                        rightX, top + 32, btnWidth, 25,
                        "§c⚡ Вызвать на СС (/ss)",
                        0xFF2A1820, 0xFF4A2030,
                        btn -> sendCommand("ss " + targetName)
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 63, btnWidth, 25,
                        "§b👁 Следить (/spec)",
                        0xFF162636, 0xFF1F3B54,
                        btn -> sendCommand("spec " + targetName)
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 94, btnWidth, 25,
                        "§4⛔ Наказания игры (3.1–3.8)",
                        0xFF331818, 0xFF522222,
                        btn -> {
                            this.mode = 1;
                            this.rebuildPlayerButtons();
                        }
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 125, btnWidth, 25,
                        "§6🔇 Муты чата (4.1–4.6)",
                        0xFF261C33, 0xFF3C2B52,
                        btn -> {
                            this.mode = 2;
                            this.rebuildPlayerButtons();
                        }
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 166, btnWidth, 24,
                        "§7Режим наблюдателя (/spec)",
                        0xFF1C1C26, 0xFF2A2A38,
                        btn -> sendCommand("spec")
                ));
            } else if (mode == 1) {
                this.addRenderableWidget(new VisualButton(
                        rightX, top + 28, halfW, 20,
                        "§c3.1 Читы (30d)",
                        0xFF331818, 0xFF522222,
                        btn -> sendCommand("ban " + targetName + " 30d 3.1 Стороннее ПО")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX + halfW + 4, top + 28, halfW, 20,
                        "§c3.1 Призн. (20d)",
                        0xFF331818, 0xFF522222,
                        btn -> sendCommand("ban " + targetName + " 20d 3.1 Признание")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 52, halfW, 20,
                        "§c3.2 Обход (60d)",
                        0xFF331818, 0xFF522222,
                        btn -> sendCommand("ban " + targetName + " 60d 3.2 Обход блокировки")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX + halfW + 4, top + 52, halfW, 20,
                        "§c3.8 Мобилка (30d)",
                        0xFF331818, 0xFF522222,
                        btn -> sendCommand("ban " + targetName + " 30d 3.8 Игра с мобильного устройства")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 76, halfW, 20,
                        "§e3.5 Накрут (1h)",
                        0xFF2E2616, 0xFF4D3E1E,
                        btn -> sendCommand("ban " + targetName + " 1h 3.5 Накрутка статистики")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX + halfW + 4, top + 76, halfW, 20,
                        "§e3.5 Накрут (1d)",
                        0xFF2E2616, 0xFF4D3E1E,
                        btn -> sendCommand("ban " + targetName + " 1d 3.5 Накрутка статистики")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 104, halfW, 20,
                        "§e3.6 Варн (1 шаг)",
                        0xFF2E2616, 0xFF4D3E1E,
                        btn -> sendCommand("warn " + targetName + " 3.6 Помеха PvP")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX + halfW + 4, top + 104, halfW, 20,
                        "§e3.6 Кик (2 шаг)",
                        0xFF2E2616, 0xFF4D3E1E,
                        btn -> sendCommand("kick " + targetName + " 3.6 Помеха PvP")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 128, halfW, 20,
                        "§c3.6 Бан 15m (3)",
                        0xFF331818, 0xFF522222,
                        btn -> sendCommand("ban " + targetName + " 15m 3.6 Помеха PvP")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX + halfW + 4, top + 128, halfW, 20,
                        "§c3.6 Бан 30m (4)",
                        0xFF331818, 0xFF522222,
                        btn -> sendCommand("ban " + targetName + " 30m 3.6 Помеха PvP (повтор)")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 166, btnWidth, 24,
                        "Назад в меню",
                        0xFF252530, 0xFF353545,
                        btn -> {
                            this.mode = 0;
                            this.rebuildPlayerButtons();
                        }
                ));
            }
            else if (mode == 2) {
                this.addRenderableWidget(new VisualButton(
                        rightX, top + 28, btnWidth, 21,
                        "§64.1 Реклама (30m)",
                        0xFF261C33, 0xFF3C2B52,
                        btn -> sendCommand("mute " + targetName + " 30m 4.1 Реклама")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 53, btnWidth, 21,
                        "§64.2 Розжиг / Оск. родных (30m)",
                        0xFF261C33, 0xFF3C2B52,
                        btn -> sendCommand("mute " + targetName + " 30m 4.2 Розжиг / оск. родных")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 78, btnWidth, 21,
                        "§64.4 Флуд / Спам (15m)",
                        0xFF261C33, 0xFF3C2B52,
                        btn -> sendCommand("mute " + targetName + " 15m 4.4 Флуд/спам")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 103, btnWidth, 21,
                        "§64.5 Оск. администрации (30m)",
                        0xFF261C33, 0xFF3C2B52,
                        btn -> sendCommand("mute " + targetName + " 30m 4.5 Оск. администрации/сервера")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 128, btnWidth, 21,
                        "§64.6 Войс-чат (15m)",
                        0xFF261C33, 0xFF3C2B52,
                        btn -> sendCommand("mute " + targetName + " 15m 4.6 Злоупотребление войс-чатом")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 166, btnWidth, 24,
                        "Назад в меню",
                        0xFF252530, 0xFF353545,
                        btn -> {
                            this.mode = 0;
                            this.rebuildPlayerButtons();
                        }
                ));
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
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            List<String> players = getFilteredPlayers();
            if (players.size() > 7) {
                if (scrollY < 0 && scrollOffset < players.size() - 7) {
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

            int totalWidth = 350;
            int totalHeight = 205;
            int left = (this.width - totalWidth) / 2;
            int top = (this.height - totalHeight) / 2;

            graphics.fill(left, top, left + totalWidth, top + totalHeight, 0xE6111118);
            graphics.fill(left, top, left + totalWidth, top + 2, 0xFF7C4DFF);
            graphics.renderOutline(left, top, totalWidth, totalHeight, 0xFF2D2D3D);
            graphics.fill(left + 115, top + 6, left + 116, top + totalHeight - 6, 0xFF262636);

            graphics.drawString(this.font, Component.literal("§7Игроки онлайн"), left + 10, top + 10, 0xFFAAAAAA, false);
            graphics.drawString(this.font, Component.literal("§7Цель: §f§l" + targetName), left + 122, top + 10, 0xFFFFFFFF, false);

            super.render(graphics, mouseX, mouseY, delta);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    public static class VisualButton extends Button {
        private final int baseColor;
        private final int hoverColor;

        public VisualButton(int x, int y, int width, int height, String text, int baseColor, int hoverColor, Consumer<VisualButton> onPress) {
            super(x, y, width, height, Component.literal(text), btn -> onPress.accept((VisualButton) btn), DEFAULT_NARRATION);
            this.baseColor = baseColor;
            this.hoverColor = hoverColor;
        }

        @Override
        protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            int color = this.isHoveredOrFocused() ? hoverColor : baseColor;
            int borderColor = this.isHoveredOrFocused() ? 0xFF7C4DFF : 0xFF2E2E3E;

            graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, color);
            graphics.renderOutline(this.getX(), this.getY(), this.width, this.height, borderColor);

            int textX = this.getX() + (this.width - Minecraft.getInstance().font.width(this.getMessage())) / 2;
            int textY = this.getY() + (this.height - 8) / 2;
            graphics.drawString(Minecraft.getInstance().font, this.getMessage(), textX, textY, 0xFFFFFFFF, false);
        }
    }
}
