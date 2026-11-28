package com.example;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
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
    public static boolean showHud = true;
    public static int themeIndex = 0; // 0 = Violet/Cyan, 1 = Crimson/Gold, 2 = Emerald/Blue

    public static int getPrimaryColor() {
        return switch (themeIndex) {
            case 1 -> 0xFFFF3B5C;
            case 2 -> 0xFF00E676;
            default -> 0xFF7C4DFF;
        };
    }

    public static int getSecondaryColor() {
        return switch (themeIndex) {
            case 1 -> 0xFFFF9100;
            case 2 -> 0xFF00B0FF;
            default -> 0xFF00E5FF;
        };
    }

    @Override
    public void onInitialize() {
        if (FabricLoader.getInstance().getEnvironmentType() != EnvType.CLIENT) return;

        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "Открыть меню Toploku",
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

        HudRenderCallback.EVENT.register((graphics, tickCounter) -> {
            if (!showHud) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui) return;

            int fps = mc.getFps();
            int ping = 0;
            if (mc.getConnection() != null) {
                PlayerInfo selfInfo = mc.getConnection().getPlayerInfo(mc.player.getUUID());
                if (selfInfo != null) ping = selfInfo.getLatency();
            }

            String text = "§lToploku §7| §fStaff §7| §a" + fps + " FPS §7| §b" + ping + " ms";
            int textW = mc.font.width(text);
            int boxW = textW + 14;
            int boxH = 18;

            drawRoundedRect(graphics, 6, 6, boxW, boxH, 4, 0xCC0D0D14);
            drawRoundedOutline(graphics, 6, 6, boxW, boxH, 4, (0x66FFFFFF & getPrimaryColor()) | 0x55000000);
            graphics.fillGradient(9, 6, 6 + boxW - 3, 8, getPrimaryColor(), getSecondaryColor());
            graphics.drawString(mc.font, Component.literal(text), 13, 11, 0xFFFFFFFF, false);
        });
    }
    public static class ModActionScreen extends Screen {
        private String targetName;
        private String searchQuery = "";
        private int mode = 0; // 0 = главное, 1 = правила игры (3.1-3.8), 2 = правила чата (4.1-4.6)
        private EditBox searchField;
        private int scrollOffset = 0;
        private final long openTime;

        public ModActionScreen(String initialTarget) {
            super(Component.literal("Toploku Visuals"));
            this.targetName = initialTarget;
            this.openTime = System.currentTimeMillis();
        }

        private List<PlayerInfo> getFilteredPlayerInfos() {
            List<PlayerInfo> list = new ArrayList<>();
            Minecraft mc = Minecraft.getInstance();
            String query = searchQuery.toLowerCase(Locale.ROOT).trim();

            if (mc.getConnection() != null) {
                for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
                    String name = info.getProfile().name();
                    if (query.isEmpty() || name.toLowerCase(Locale.ROOT).contains(query)) {
                        list.add(info);
                    }
                }
            }
            list.sort((a, b) -> a.getProfile().name().compareToIgnoreCase(b.getProfile().name()));
            return list;
        }

        @Override
        protected void init() {
            this.clearWidgets();
            int totalWidth = 384;
            int totalHeight = 224;
            int left = (this.width - totalWidth) / 2;
            int top = (this.height - totalHeight) / 2;

            searchField = new EditBox(this.font, left + 10, top + 28, 122, 16, Component.literal("Поиск"));
            searchField.setHint(Component.literal("§8Поиск игрока..."));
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
            int totalWidth = 384;
            int totalHeight = 224;
            int left = (this.width - totalWidth) / 2;
            int top = (this.height - totalHeight) / 2;
            this.clearWidgets();
            this.addRenderableWidget(searchField);
            rebuildAllButtons(left, top);
        }

        private void rebuildAllButtons(int left, int top) {
            List<PlayerInfo> players = getFilteredPlayerInfos();
            int maxVisible = 7;
            if (scrollOffset > Math.max(0, players.size() - maxVisible)) {
                scrollOffset = Math.max(0, players.size() - maxVisible);
            }

            for (int i = 0; i < Math.min(maxVisible, players.size()); i++) {
                PlayerInfo info = players.get(i + scrollOffset);
                String playerName = info.getProfile().name();
                boolean isSelected = playerName.equalsIgnoreCase(targetName);
                int btnY = top + 50 + i * 22;

                this.addRenderableWidget(new PlayerRowButton(
                        left + 10, btnY, 118, 19,
                        info, isSelected,
                        btn -> {
                            this.targetName = playerName;
                            this.rebuildPlayerButtons();
                        }
                ));
            }
            int rightX = left + 146;
            int btnWidth = 226;
            int halfW = 111;

            this.addRenderableWidget(new VisualButton(
                    rightX + 124, top + 12, 48, 22,
                    "§f🎨 Тема",
                    0xFF191926, 0xFF26263A, getPrimaryColor(),
                    btn -> {
                        themeIndex = (themeIndex + 1) % 3;
                        this.rebuildPlayerButtons();
                    }
            ));

            this.addRenderableWidget(new VisualButton(
                    rightX + 176, top + 12, 50, 22,
                    showHud ? "§aHUD: ON" : "§cHUD: OFF",
                    0xFF191926, 0xFF26263A, getSecondaryColor(),
                    btn -> {
                        showHud = !showHud;
                        this.rebuildPlayerButtons();
                    }
            ));

            if (mode == 0) {
                this.addRenderableWidget(new VisualButton(
                        rightX, top + 42, btnWidth, 25,
                        "§c⚡ Вызвать на проверку (/ss)",
                        0xFF26141C, 0xFF3D1C2B, 0xFFE84393,
                        btn -> sendCommand("ss " + targetName)
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 73, btnWidth, 25,
                        "§b👁 Следить за игроком (/spec)",
                        0xFF132230, 0xFF1B344A, 0xFF00CEC9,
                        btn -> sendCommand("spec " + targetName)
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 104, btnWidth, 25,
                        "§4⛔ Наказания игры (3.1–3.8)",
                        0xFF2B1416, 0xFF451D20, 0xFFFF7675,
                        btn -> {
                            this.mode = 1;
                            this.rebuildPlayerButtons();
                        }
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 135, btnWidth, 25,
                        "§d🔇 Муты чата (4.1–4.6)",
                        0xFF21172E, 0xFF34234A, 0xFFA29BFE,
                        btn -> {
                            this.mode = 2;
                            this.rebuildPlayerButtons();
                        }
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 182, btnWidth, 24,
                        "§7Режим наблюдателя (/spec)",
                        0xFF181824, 0xFF242436, 0xFF636E72,
                        btn -> sendCommand("spec")
                ));
            } else if (mode == 1) {
                this.addRenderableWidget(new VisualButton(
                        rightX, top + 40, halfW, 20,
                        "§c3.1 Читы (30d)",
                        0xFF2B1416, 0xFF451D20, 0xFFFF7675,
                        btn -> sendCommand("ban " + targetName + " 30d 3.1 Стороннее ПО")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX + halfW + 4, top + 40, halfW, 20,
                        "§c3.1 Призн. (20d)",
                        0xFF2B1416, 0xFF451D20, 0xFFFF7675,
                        btn -> sendCommand("ban " + targetName + " 20d 3.1 Признание")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 64, halfW, 20,
                        "§c3.2 Обход (60d)",
                        0xFF2B1416, 0xFF451D20, 0xFFFF7675,
                        btn -> sendCommand("ban " + targetName + " 60d 3.2 Обход блокировки")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX + halfW + 4, top + 64, halfW, 20,
                        "§c3.8 Мобилка (30d)",
                        0xFF2B1416, 0xFF451D20, 0xFFFF7675,
                        btn -> sendCommand("ban " + targetName + " 30d 3.8 Игра с мобильного устройства")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 88, halfW, 20,
                        "§e3.5 Накрут (1h)",
                        0xFF292114, 0xFF42341D, 0xFFFDCB6E,
                        btn -> sendCommand("ban " + targetName + " 1h 3.5 Накрутка статистики")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX + halfW + 4, top + 88, halfW, 20,
                        "§e3.5 Накрут (1d)",
                        0xFF292114, 0xFF42341D, 0xFFFDCB6E,
                        btn -> sendCommand("ban " + targetName + " 1d 3.5 Накрутка статистики")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX, top + 116, halfW, 20,
                        "§e3.6 Варн (1 шаг)",
                        0xFF292114, 0xFF42341D, 0xFFFDCB6E,
                        btn -> sendCommand("warn " + targetName + " 3.6 Помеха PvP")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX + halfW + 4, top + 116, halfW, 20,
                        "§e3.6 Кик (2 шаг)",
                        0xFF292114, 0xFF42341D, 0xFFFDCB6E,
                        btn -> sendCommand("kick " + targetName + " 3.6 Помеха PvP")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 140, halfW, 20,
                        "§c3.6 Бан 15m (3)",
                        0xFF2B1416, 0xFF451D20, 0xFFFF7675,
                        btn -> sendCommand("ban " + targetName + " 15m 3.6 Помеха PvP")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX + halfW + 4, top + 140, halfW, 20,
                        "§c3.6 Бан 30m (4)",
                        0xFF2B1416, 0xFF451D20, 0xFFFF7675,
                        btn -> sendCommand("ban " + targetName + " 30m 3.6 Помеха PvP (повтор)")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 182, btnWidth, 24,
                        "← Назад в главное меню",
                        0xFF1D1D2B, 0xFF2B2B40, getPrimaryColor(),
                        btn -> {
                            this.mode = 0;
                            this.rebuildPlayerButtons();
                        }
                ));
            } else if (mode == 2) {
                this.addRenderableWidget(new VisualButton(
                        rightX, top + 40, btnWidth, 21,
                        "§d4.1 Реклама (30m)",
                        0xFF21172E, 0xFF34234A, 0xFFA29BFE,
                        btn -> sendCommand("mute " + targetName + " 30m 4.1 Реклама")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 65, btnWidth, 21,
                        "§d4.2 Розжиг / Оск. родных (30m)",
                        0xFF21172E, 0xFF34234A, 0xFFA29BFE,
                        btn -> sendCommand("mute " + targetName + " 30m 4.2 Розжиг / оск. родных")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 90, btnWidth, 21,
                        "§d4.4 Флуд / Спам (15m)",
                        0xFF21172E, 0xFF34234A, 0xFFA29BFE,
                        btn -> sendCommand("mute " + targetName + " 15m 4.4 Флуд/спам")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 115, btnWidth, 21,
                        "§d4.5 Оск. администрации (30m)",
                        0xFF21172E, 0xFF34234A, 0xFFA29BFE,
                        btn -> sendCommand("mute " + targetName + " 30m 4.5 Оск. администрации/сервера")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 140, btnWidth, 21,
                        "§d4.6 Войс-чат (15m)",
                        0xFF21172E, 0xFF34234A, 0xFFA29BFE,
                        btn -> sendCommand("mute " + targetName + " 15m 4.6 Злоупотребление войс-чатом")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 182, btnWidth, 24,
                        "← Назад в главное меню",
                        0xFF1D1D2B, 0xFF2B2B40, getPrimaryColor(),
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
            List<PlayerInfo> players = getFilteredPlayerInfos();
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
            float progress = Math.min(1.0f, (System.currentTimeMillis() - openTime) / 150.0f);
            int bgAlpha = (int) (0xAA * progress);
            graphics.fill(0, 0, this.width, this.height, (bgAlpha << 24) | 0x050508);

            int totalWidth = 384;
            int totalHeight = 224;
            int left = (this.width - totalWidth) / 2;
            int top = (this.height - totalHeight) / 2;

            int primary = getPrimaryColor();
            int secondary = getSecondaryColor();

            drawRoundedRect(graphics, left - 3, top - 3, totalWidth + 6, totalHeight + 6, 8, (0x22 << 24) | (primary & 0x00FFFFFF));
            drawRoundedRect(graphics, left - 1, top - 1, totalWidth + 2, totalHeight + 2, 7, (0x44 << 24) | (secondary & 0x00FFFFFF));
            drawRoundedRect(graphics, left, top, totalWidth, totalHeight, 6, 0xF20C0C14);
            drawRoundedOutline(graphics, left, top, totalWidth, totalHeight, 6, 0xFF33334D);
            graphics.fillGradient(left + 8, top + 1, left + totalWidth - 8, top + 3, primary, secondary);
            graphics.fillGradient(left + 8, top + totalHeight - 3, left + totalWidth - 8, top + totalHeight - 1, secondary, primary);

            drawRoundedRect(graphics, left + 6, top + 7, 130, totalHeight - 14, 5, 0xB012121D);
            drawRoundedRect(graphics, left + 140, top + 7, totalWidth - 146, totalHeight - 14, 5, 0xB012121D);

            List<PlayerInfo> players = getFilteredPlayerInfos();
            graphics.drawString(this.font, Component.literal("§7Онлайн: §f§l" + players.size()), left + 12, top + 13, 0xFFDDDDDD, false);

            if (players.size() > 7) {
                int trackH = 150;
                int thumbH = Math.max(18, (int) (trackH * (7.0f / players.size())));
                int maxScroll = players.size() - 7;
                int thumbY = top + 50 + (int) ((trackH - thumbH) * ((float) scrollOffset / maxScroll));
                graphics.fill(left + 131, top + 50, left + 133, top + 50 + trackH, 0xFF1D1D2E);
                graphics.fill(left + 131, thumbY, left + 133, thumbY + thumbH, primary);
            }

            drawRoundedRect(graphics, left + 146, top + 12, 120, 22, 4, 0xFF181826);
            drawRoundedOutline(graphics, left + 146, top + 12, 120, 22, 4, 0xFF2C2C42);
            PlayerInfo targetInfo = null;
            if (Minecraft.getInstance().getConnection() != null) {
                targetInfo = Minecraft.getInstance().getConnection().getPlayerInfo(targetName);
            }
            int textOffset = 152;
            if (targetInfo != null) {
                PlayerFaceRenderer.draw(graphics, targetInfo.getSkin(), left + 150, top + 15, 16);
                textOffset = 170;
            }
            String shortName = targetName.length() > 11 ? targetName.substring(0, 10) + ".." : targetName;
            graphics.drawString(this.font, Component.literal("§f§l" + shortName), left + textOffset, top + 19, 0xFFFFFFFF, false);

            super.render(graphics, mouseX, mouseY, delta);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    public static void drawRoundedRect(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        g.fill(x + r, y, x + w - r, y + h, color);
        g.fill(x, y + r, x + r, y + h - r, color);
        g.fill(x + w - r, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            int dx = (int) Math.round(r - Math.sqrt(r * r - (r - i) * (r - i)));
            g.fill(x + dx, y + i, x + w - dx, y + i + 1, color);
            g.fill(x + dx, y + h - 1 - i, x + w - dx, y + h - i, color);
        }
    }

    public static void drawRoundedOutline(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        g.fill(x + r, y, x + w - r, y + 1, color);
        g.fill(x + r, y + h - 1, x + w - r, y + h, color);
        g.fill(x, y + r, x + 1, y + h - r, color);
        g.fill(x + w - 1, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            int dx = (int) Math.round(r - Math.sqrt(r * r - (r - i) * (r - i)));
            g.fill(x + dx, y + i, x + dx + 1, y + i + 1, color);
            g.fill(x + w - 1 - dx, y + i, x + w - dx, y + i + 1, color);
            g.fill(x + dx, y + h - 1 - i, x + dx + 1, y + h - i, color);
            g.fill(x + w - 1 - dx, y + h - 1 - i, x + w - dx, y + h - i, color);
        }
    }

    public static class PlayerRowButton extends Button {
        private final PlayerInfo info;
        private final boolean selected;

        public PlayerRowButton(int x, int y, int width, int height, PlayerInfo info, boolean selected, Consumer<PlayerRowButton> onPress) {
            super(x, y, width, height, Component.literal(info.getProfile().name()), btn -> onPress.accept((PlayerRowButton) btn), DEFAULT_NARRATION);
            this.info = info;
            this.selected = selected;
        }

        @Override
        protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            boolean hovered = this.isHoveredOrFocused();
            int accent = TemplateMod.getPrimaryColor();
            int bg = selected ? ((0xAA << 24) | (accent & 0x00FFFFFF)) : (hovered ? 0xFF232334 : 0xFF161622);
            int border = selected ? accent : (hovered ? 0xFF3E3E59 : 0xFF232333);

            drawRoundedRect(graphics, this.getX(), this.getY(), this.width, this.height, 4, bg);
            drawRoundedOutline(graphics, this.getX(), this.getY(), this.width, this.height, 4, border);

            PlayerFaceRenderer.draw(graphics, info.getSkin(), this.getX() + 4, this.getY() + 3, 12);

            String name = info.getProfile().name();
            if (name.length() > 11) name = name.substring(0, 10) + "..";
            graphics.drawString(Minecraft.getInstance().font, Component.literal(name), this.getX() + 20, this.getY() + 6, 0xFFFFFFFF, false);

            int ping = info.getLatency();
            String pingColor = ping < 80 ? "§a" : (ping < 150 ? "§e" : "§c");
            String pingText = pingColor + ping;
            int pingW = Minecraft.getInstance().font.width(pingText);
            graphics.drawString(Minecraft.getInstance().font, Component.literal(pingText), this.getX() + this.width - pingW - 4, this.getY() + 6, 0xFFFFFFFF, false);
        }
    }

    public static class VisualButton extends Button {
        private final int baseColor;
        private final int hoverColor;
        private final int accentColor;

        public VisualButton(int x, int y, int width, int height, String text, int baseColor, int hoverColor, int accentColor, Consumer<VisualButton> onPress) {
            super(x, y, width, height, Component.literal(text), btn -> onPress.accept((VisualButton) btn), DEFAULT_NARRATION);
            this.baseColor = baseColor;
            this.hoverColor = hoverColor;
            this.accentColor = accentColor;
        }

        @Override
        protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            boolean hovered = this.isHoveredOrFocused();
            int color = hovered ? hoverColor : baseColor;
            int borderColor = hovered ? accentColor : 0xFF28283B;

            drawRoundedRect(graphics, this.getX(), this.getY(), this.width, this.height, 4, color);
            drawRoundedOutline(graphics, this.getX(), this.getY(), this.width, this.height, 4, borderColor);

            if (hovered) {
                graphics.fill(this.getX() + 1, this.getY() + 4, this.getX() + 3, this.getY() + this.height - 4, accentColor);
            }

            int textX = this.getX() + (this.width - Minecraft.getInstance().font.width(this.getMessage())) / 2;
            int textY = this.getY() + (this.height - 8) / 2;
            graphics.drawString(Minecraft.getInstance().font, this.getMessage(), textX, textY, 0xFFFFFFFF, false);
        }
    }
}
