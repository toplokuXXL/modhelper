package com.example;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.function.Consumer;

public class TemplateMod implements ModInitializer {
    private static KeyMapping openMenuKey;
    public static boolean showHud = true;
    public static int themeIndex = 0; // 0 = Royal Blue, 1 = Crimson, 2 = Emerald
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    // Координаты и размеры HUD-капсулы
    public static int hudX = 6;
    public static int hudY = 6;
    private static int hudW = 190;
    private static int hudH = 18;
    private static boolean draggingHud = false;
    private static double dragOffsetX = 0;
    private static double dragOffsetY = 0;

    public static int getAccentColor() {
        return switch (themeIndex) {
            case 1 -> 0xFFE53935;
            case 2 -> 0xFF00C853;
            default -> 0xFF2962FF;
        };
    }

    private static Path getConfigPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("toploku.properties");
    }

    public static void loadConfig() {
        try {
            Path path = getConfigPath();
            if (Files.exists(path)) {
                Properties props = new Properties();
                props.load(Files.newInputStream(path));
                hudX = Integer.parseInt(props.getProperty("hudX", "6"));
                hudY = Integer.parseInt(props.getProperty("hudY", "6"));
                themeIndex = Integer.parseInt(props.getProperty("themeIndex", "0"));
                showHud = Boolean.parseBoolean(props.getProperty("showHud", "true"));
            }
        } catch (Exception ignored) {
        }
    }

    public static void saveConfig() {
        try {
            Properties props = new Properties();
            props.setProperty("hudX", String.valueOf(hudX));
            props.setProperty("hudY", String.valueOf(hudY));
            props.setProperty("themeIndex", String.valueOf(themeIndex));
            props.setProperty("showHud", String.valueOf(showHud));
            props.store(Files.newOutputStream(getConfigPath()), "Toploku Staff Config");
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onInitialize() {
        if (FabricLoader.getInstance().getEnvironmentType() != EnvType.CLIENT) return;
        loadConfig();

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

        // Перетаскивание HUD мышкой при открытом чате
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof ChatScreen)) return;

            ScreenMouseEvents.allowMouseClick(screen).register((scr, click) -> {
                if (showHud && click.button() == 0) {
                    double mx = click.x();
                    double my = click.y();
                    if (mx >= hudX && mx <= hudX + hudW && my >= hudY && my <= hudY + hudH) {
                        draggingHud = true;
                        dragOffsetX = mx - hudX;
                        dragOffsetY = my - hudY;
                        return false;
                    }
                }
                return true;
            });

            ScreenMouseEvents.afterMouseDrag(screen).register((scr, click, dragX, dragY) -> {
                if (draggingHud && click.button() == 0) {
                    hudX = (int) Math.max(2, Math.min(scaledWidth - hudW - 2, click.x() - dragOffsetX));
                    hudY = (int) Math.max(2, Math.min(scaledHeight - hudH - 2, click.y() - dragOffsetY));
                }
            });

            ScreenMouseEvents.afterMouseRelease(screen).register((scr, click) -> {
                if (draggingHud && click.button() == 0) {
                    draggingHud = false;
                    saveConfig();
                }
            });
        });

        // Отрисовка HUD-капсулы (в обычной игре и поверх открытого чата)
        HudRenderCallback.EVENT.register((graphics, tickCounter) -> renderHudPill(graphics, false));
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof ChatScreen) {
                ScreenEvents.afterRender(screen).register((scr, graphics, mouseX, mouseY, delta) ->
                        renderHudPill(graphics, true)
                );
            }
        });
    }

    private static void renderHudPill(GuiGraphics graphics, boolean inChat) {
        if (!showHud) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;

        String nick = mc.player.getName().getString();
        int fps = mc.getFps();
        int ping = 0;
        if (mc.getConnection() != null) {
            PlayerInfo selfInfo = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            if (selfInfo != null) ping = selfInfo.getLatency();
        }
        String time = LocalTime.now().format(TIME_FMT);

        String text = "§8•  §f" + nick + "  §8•  §7🖥 §f" + fps + "fps  §8•  §7📶 §f" + ping + "ms  §8•  §7🕒 §f" + time;
        int textW = mc.font.width(text);
        hudW = textW + 26;
        hudH = 18;

        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();
        hudX = Math.max(2, Math.min(screenW - hudW - 2, hudX));
        hudY = Math.max(2, Math.min(screenH - hudH - 2, hudY));

        drawRoundedRect(graphics, hudX, hudY, hudW, hudH, 6, 0xE2111116);
        drawRoundedOutline(graphics, hudX, hudY, hudW, hudH, 6, inChat ? getAccentColor() : 0xFF1F1F28);
        graphics.drawString(mc.font, Component.literal("❖"), hudX + 6, hudY + 5, getAccentColor(), false);
        graphics.drawString(mc.font, Component.literal(text), hudX + 17, hudY + 5, 0xFFFFFFFF, false);
    }
    public static class ModActionScreen extends Screen {
        private String targetName;
        private String searchQuery = "";
        private int mode = 0;
        private EditBox searchField;
        private int scrollOffset = 0;
        private final long openTime;

        public ModActionScreen(String initialTarget) {
            super(Component.literal("Toploku"));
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
            int totalWidth = 330;
            int totalHeight = 192;
            int left = (this.width - totalWidth) / 2;
            int top = (this.height - totalHeight) / 2;

            searchField = new EditBox(this.font, left + 8, top + 24, 108, 15, Component.literal("Поиск"));
            searchField.setHint(Component.literal("§8Поиск..."));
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
            int totalWidth = 330;
            int totalHeight = 192;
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
                int btnY = top + 43 + i * 20;

                this.addRenderableWidget(new PlayerRowButton(
                        left + 8, btnY, 106, 17,
                        info, isSelected,
                        btn -> {
                            this.targetName = playerName;
                            this.rebuildPlayerButtons();
                        }
                ));
            }
            int rightX = left + 126;
            int btnWidth = 194;
            int halfW = 95;

            this.addRenderableWidget(new VisualButton(
                    rightX + 114, top + 9, 38, 18,
                    "§7Тема",
                    0xFF16161D, 0xFF20202A, getAccentColor(),
                    btn -> {
                        themeIndex = (themeIndex + 1) % 3;
                        saveConfig();
                        this.rebuildPlayerButtons();
                    }
            ));

            this.addRenderableWidget(new VisualButton(
                    rightX + 155, top + 9, 39, 18,
                    showHud ? "§fHUD" : "§8HUD",
                    0xFF16161D, 0xFF20202A, getAccentColor(),
                    btn -> {
                        showHud = !showHud;
                        saveConfig();
                        this.rebuildPlayerButtons();
                    }
            ));

            if (mode == 0) {
                this.addRenderableWidget(new VisualButton(
                        rightX, top + 35, btnWidth, 22,
                        "§c⚡ Вызвать на проверку (/ss)",
                        0xFF19151A, 0xFF261C24, 0xFFE53935,
                        btn -> sendCommand("ss " + targetName)
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 61, btnWidth, 22,
                        "§b👁 Следить (/spec)",
                        0xFF14181F, 0xFF1B232E, getAccentColor(),
                        btn -> sendCommand("spec " + targetName)
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 87, btnWidth, 22,
                        "§c⛔ Наказания игры (3.1–3.8)",
                        0xFF1A1517, 0xFF261D20, 0xFFE53935,
                        btn -> {
                            this.mode = 1;
                            this.rebuildPlayerButtons();
                        }
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 113, btnWidth, 22,
                        "§7🔇 Муты чата (4.1–4.6)",
                        0xFF16161E, 0xFF20202C, getAccentColor(),
                        btn -> {
                            this.mode = 2;
                            this.rebuildPlayerButtons();
                        }
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 158, btnWidth, 22,
                        "§7Режим наблюдателя (/spec)",
                        0xFF15151C, 0xFF1E1E28, getAccentColor(),
                        btn -> sendCommand("spec")
                ));
            } else if (mode == 1) {
                this.addRenderableWidget(new VisualButton(
                        rightX, top + 34, halfW, 18,
                        "§c3.1 Читы (30d)",
                        0xFF1A1517, 0xFF261D20, 0xFFE53935,
                        btn -> sendCommand("ban " + targetName + " 30d 3.1")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX + halfW + 4, top + 34, halfW, 18,
                        "§c3.1 Призн. (20d)",
                        0xFF1A1517, 0xFF261D20, 0xFFE53935,
                        btn -> sendCommand("ban " + targetName + " 20d 3.1")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 55, halfW, 18,
                        "§c3.2 Обход (60d)",
                        0xFF1A1517, 0xFF261D20, 0xFFE53935,
                        btn -> sendCommand("ban " + targetName + " 60d 3.2")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX + halfW + 4, top + 55, halfW, 18,
                        "§c3.8 Мобилка (30d)",
                        0xFF1A1517, 0xFF261D20, 0xFFE53935,
                        btn -> sendCommand("ban " + targetName + " 30d 3.8")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 76, halfW, 18,
                        "§e3.5 Накрут (1h)",
                        0xFF1A1814, 0xFF26231C, 0xFFFFB300,
                        btn -> sendCommand("ban " + targetName + " 1h 3.5")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX + halfW + 4, top + 76, halfW, 18,
                        "§e3.5 Накрут (1d)",
                        0xFF1A1814, 0xFF26231C, 0xFFFFB300,
                        btn -> sendCommand("ban " + targetName + " 1d 3.5")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX, top + 101, halfW, 18,
                        "§e3.6 Варн 1w (1)",
                        0xFF1A1814, 0xFF26231C, 0xFFFFB300,
                        btn -> sendCommand("warn " + targetName + " 1w 3.6")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX + halfW + 4, top + 101, halfW, 18,
                        "§e3.6 Кик (2)",
                        0xFF1A1814, 0xFF26231C, 0xFFFFB300,
                        btn -> sendCommand("kick " + targetName + " 3.6")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 122, halfW, 18,
                        "§c3.6 Бан 15m (3)",
                        0xFF1A1517, 0xFF261D20, 0xFFE53935,
                        btn -> sendCommand("ban " + targetName + " 15m 3.6")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX + halfW + 4, top + 122, halfW, 18,
                        "§c3.6 Бан 30m (4)",
                        0xFF1A1517, 0xFF261D20, 0xFFE53935,
                        btn -> sendCommand("ban " + targetName + " 30m 3.6")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 158, btnWidth, 22,
                        "← Назад",
                        0xFF16161D, 0xFF20202A, getAccentColor(),
                        btn -> {
                            this.mode = 0;
                            this.rebuildPlayerButtons();
                        }
                ));
            } else if (mode == 2) {
                this.addRenderableWidget(new VisualButton(
                        rightX, top + 34, btnWidth, 19,
                        "§f4.1 Реклама §8(30m)",
                        0xFF16161E, 0xFF20202C, getAccentColor(),
                        btn -> sendCommand("mute " + targetName + " 30m 4.1")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 56, btnWidth, 19,
                        "§f4.2 Розжиг / Оск. родных §8(30m)",
                        0xFF16161E, 0xFF20202C, getAccentColor(),
                        btn -> sendCommand("mute " + targetName + " 30m 4.2")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 78, btnWidth, 19,
                        "§f4.4 Флуд / Спам §8(15m)",
                        0xFF16161E, 0xFF20202C, getAccentColor(),
                        btn -> sendCommand("mute " + targetName + " 15m 4.4")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 100, btnWidth, 19,
                        "§f4.5 Оск. администрации §8(30m)",
                        0xFF16161E, 0xFF20202C, getAccentColor(),
                        btn -> sendCommand("mute " + targetName + " 30m 4.5")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 122, btnWidth, 19,
                        "§f4.6 Войс-чат §8(15m)",
                        0xFF16161E, 0xFF20202C, getAccentColor(),
                        btn -> sendCommand("mute " + targetName + " 15m 4.6")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 158, btnWidth, 22,
                        "← Назад",
                        0xFF16161D, 0xFF20202A, getAccentColor(),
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
            float progress = Math.min(1.0f, (System.currentTimeMillis() - openTime) / 130.0f);
            int bgAlpha = (int) (0x88 * progress);
            graphics.fill(0, 0, this.width, this.height, (bgAlpha << 24) | 0x050507);

            int totalWidth = 330;
            int totalHeight = 192;
            int left = (this.width - totalWidth) / 2;
            int top = (this.height - totalHeight) / 2;

            int accent = getAccentColor();

            drawRoundedRect(graphics, left, top, totalWidth, totalHeight, 7, 0xEE0F0F14);
            drawRoundedOutline(graphics, left, top, totalWidth, totalHeight, 7, 0xFF1F1F29);

            drawRoundedRect(graphics, left + 5, top + 5, 114, totalHeight - 10, 5, 0xAA13131A);
            drawRoundedRect(graphics, left + 122, top + 5, totalWidth - 127, totalHeight - 10, 5, 0xAA13131A);

            List<PlayerInfo> players = getFilteredPlayerInfos();
            graphics.drawString(this.font, Component.literal("❖"), left + 10, top + 11, accent, false);
            graphics.drawString(this.font, Component.literal("§fToploku §8• §7" + players.size()), left + 20, top + 11, 0xFFFFFFFF, false);

            if (players.size() > 7) {
                int trackH = 136;
                int thumbH = Math.max(16, (int) (trackH * (7.0f / players.size())));
                int maxScroll = players.size() - 7;
                int thumbY = top + 43 + (int) ((trackH - thumbH) * ((float) scrollOffset / maxScroll));
                graphics.fill(left + 116, top + 43, left + 117, top + 43 + trackH, 0xFF1B1B24);
                graphics.fill(left + 116, thumbY, left + 117, thumbY + thumbH, accent);
            }

            drawRoundedRect(graphics, left + 126, top + 9, 110, 18, 4, 0xFF16161E);
            drawRoundedOutline(graphics, left + 126, top + 9, 110, 18, 4, 0xFF22222E);
            PlayerInfo targetInfo = null;
            if (Minecraft.getInstance().getConnection() != null) {
                targetInfo = Minecraft.getInstance().getConnection().getPlayerInfo(targetName);
            }
            int textOffset = 131;
            if (targetInfo != null) {
                PlayerFaceRenderer.draw(graphics, targetInfo.getSkin(), left + 129, top + 11, 14);
                textOffset = 146;
            }
            String shortName = targetName.length() > 12 ? targetName.substring(0, 11) + ".." : targetName;
            graphics.drawString(this.font, Component.literal("§f" + shortName), left + textOffset, top + 14, 0xFFFFFFFF, false);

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
            int accent = TemplateMod.getAccentColor();
            int bg = selected ? ((0x88 << 24) | (accent & 0x00FFFFFF)) : (hovered ? 0xFF1D1D26 : 0xFF14141B);
            int border = selected ? accent : (hovered ? 0xFF2B2B38 : 0xFF1D1D26);

            drawRoundedRect(graphics, this.getX(), this.getY(), this.width, this.height, 4, bg);
            drawRoundedOutline(graphics, this.getX(), this.getY(), this.width, this.height, 4, border);

            PlayerFaceRenderer.draw(graphics, info.getSkin(), this.getX() + 3, this.getY() + 3, 11);

            String name = info.getProfile().name();
            if (name.length() > 10) name = name.substring(0, 9) + "..";
            graphics.drawString(Minecraft.getInstance().font, Component.literal(name), this.getX() + 17, this.getY() + 5, 0xFFFFFFFF, false);

            int ping = info.getLatency();
            String pingColor = ping < 80 ? "§7" : (ping < 150 ? "§e" : "§c");
            String pingText = pingColor + ping;
            int pingW = Minecraft.getInstance().font.width(pingText);
            graphics.drawString(Minecraft.getInstance().font, Component.literal(pingText), this.getX() + this.width - pingW - 4, this.getY() + 5, 0xFFFFFFFF, false);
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
            int borderColor = hovered ? accentColor : 0xFF20202B;

            drawRoundedRect(graphics, this.getX(), this.getY(), this.width, this.height, 4, color);
            drawRoundedOutline(graphics, this.getX(), this.getY(), this.width, this.height, 4, borderColor);

            int textX = this.getX() + (this.width - Minecraft.getInstance().font.width(this.getMessage())) / 2;
            int textY = this.getY() + (this.height - 8) / 2;
            graphics.drawString(Minecraft.getInstance().font, this.getMessage(), textX, textY, 0xFFFFFFFF, false);
        }
    }
}
