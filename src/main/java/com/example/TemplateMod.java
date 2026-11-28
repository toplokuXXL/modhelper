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
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.function.Consumer;

public class TemplateMod implements ModInitializer {
    private static KeyMapping openMenuKey;
    public static boolean showHud = true;
    public static boolean showKeystrokes = true;
    public static boolean showTargetHud = true;
    public static int themeIndex = 0; // 0 = Violet/Cyan, 1 = Pink/Orange, 2 = Emerald/Blue
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    public static int hudX = 6, hudY = 6, hudW = 190, hudH = 18;
    public static int ksX = 6, ksY = 30;
    public static int thX = 6, thY = 86;

    private static int draggingWidget = 0;
    private static double dragOffsetX = 0, dragOffsetY = 0;

    private static final Map<UUID, Vec3> lastPositions = new HashMap<>();
    private static final Map<UUID, Long> lastMoveTime = new HashMap<>();
    public static String lastReportLog = "";

    private static final int[][] CUSTOM_SKIN_HEAD = {
            {0xFFFFFFFF, 0xFFF7F7FA, 0xFFFFFFFF, 0xFFF7F7FA, 0xFFFFFFFF, 0xFFF7F7FA, 0xFFFFFFFF, 0xFFF7F7FA},
            {0xFFFFFFFF, 0xFFF7F7FA, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFF7F7FA, 0xFFFFFFFF, 0xFFF7F7FA},
            {0xFFFFFFFF, 0xFFFFFFFF, 0xFFF2D6CE, 0xFFF7E2DC, 0xFFF7E2DC, 0xFFF2D6CE, 0xFFFFFFFF, 0xFFFFFFFF},
            {0xFFF7F7FA, 0xFFF2D6CE, 0xFFF7E2DC, 0xFFF7E2DC, 0xFFF7E2DC, 0xFFF7E2DC, 0xFFF2D6CE, 0xFFF7F7FA},
            {0xFFF2D6CE, 0xFF3A2828, 0xFF1E1414, 0xFFF7E2DC, 0xFFF7E2DC, 0xFF1E1414, 0xFF3A2828, 0xFFF2D6CE},
            {0xFFF2D6CE, 0xFFFFFFFF, 0xFF2B1D1D, 0xFFF7E2DC, 0xFFF7E2DC, 0xFF2B1D1D, 0xFFFFFFFF, 0xFFF2D6CE},
            {0xFFE8C4BA, 0xFFF2D6CE, 0xFFF7E2DC, 0xFFE5B8AE, 0xFFE5B8AE, 0xFFF7E2DC, 0xFFF2D6CE, 0xFFE8C4BA},
            {0xFFE0B8AE, 0xFFE8C4BA, 0xFFF2D6CE, 0xFFF2D6CE, 0xFFF2D6CE, 0xFFF2D6CE, 0xFFE8C4BA, 0xFFE0B8AE}
    };

    public static void drawCustomHead(GuiGraphics g, int x, int y, int size) {
        int step = Math.max(1, size / 8);
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                g.fill(x + col * step, y + row * step, x + (col + 1) * step, y + (row + 1) * step, CUSTOM_SKIN_HEAD[row][col]);
            }
        }
        g.renderOutline(x - 1, y - 1, step * 8 + 2, step * 8 + 2, 0x88000000);
    }

    public static boolean isStaffMember(PlayerInfo info) {
        String tab = info.getTabListDisplayName() != null
                ? info.getTabListDisplayName().getString().toLowerCase(Locale.ROOT)
                : "";
        return tab.contains("helper") || tab.contains("moder") || tab.contains("staff")
                || tab.contains("admin") || tab.contains("кп") || tab.contains("модер")
                || tab.contains("хелпер") || tab.contains("куратор");
    }

    public static boolean isPlayerAfk(UUID uuid) {
        Long last = lastMoveTime.get(uuid);
        return last != null && (System.currentTimeMillis() - last) > 60_000L;
    }

    public static int getPulseColor1() {
        return switch (themeIndex) {
            case 1 -> 0xFFFF2A85;
            case 2 -> 0xFF00E676;
            default -> 0xFF8A2BE2;
        };
    }

    public static int getPulseColor2() {
        return switch (themeIndex) {
            case 1 -> 0xFFFF8C00;
            case 2 -> 0xFF00B0FF;
            default -> 0xFF00E5FF;
        };
    }

    public static int getAnimatedPulseColor(float speedOffset) {
        double wave = (Math.sin(System.currentTimeMillis() / 450.0 + speedOffset) + 1.0) * 0.5;
        int c1 = getPulseColor1();
        int c2 = getPulseColor2();
        int r = (int) (((c1 >> 16) & 0xFF) * (1 - wave) + ((c2 >> 16) & 0xFF) * wave);
        int g = (int) (((c1 >> 8) & 0xFF) * (1 - wave) + ((c2 >> 8) & 0xFF) * wave);
        int b = (int) ((c1 & 0xFF) * (1 - wave) + (c2 & 0xFF) * wave);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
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
                ksX = Integer.parseInt(props.getProperty("ksX", "6"));
                ksY = Integer.parseInt(props.getProperty("ksY", "30"));
                thX = Integer.parseInt(props.getProperty("thX", "6"));
                thY = Integer.parseInt(props.getProperty("thY", "86"));
                themeIndex = Integer.parseInt(props.getProperty("themeIndex", "0"));
                showHud = Boolean.parseBoolean(props.getProperty("showHud", "true"));
                showKeystrokes = Boolean.parseBoolean(props.getProperty("showKeystrokes", "true"));
                showTargetHud = Boolean.parseBoolean(props.getProperty("showTargetHud", "true"));
            }
        } catch (Exception ignored) {
        }
    }

    public static void saveConfig() {
        try {
            Properties props = new Properties();
            props.setProperty("hudX", String.valueOf(hudX));
            props.setProperty("hudY", String.valueOf(hudY));
            props.setProperty("ksX", String.valueOf(ksX));
            props.setProperty("ksY", String.valueOf(ksY));
            props.setProperty("thX", String.valueOf(thX));
            props.setProperty("thY", String.valueOf(thY));
            props.setProperty("themeIndex", String.valueOf(themeIndex));
            props.setProperty("showHud", String.valueOf(showHud));
            props.setProperty("showKeystrokes", String.valueOf(showKeystrokes));
            props.setProperty("showTargetHud", String.valueOf(showTargetHud));
            props.store(Files.newOutputStream(getConfigPath()), "Toploku Pulse Config");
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
            if (client.level != null) {
                long now = System.currentTimeMillis();
                for (Player p : client.level.players()) {
                    UUID id = p.getUUID();
                    Vec3 pos = p.position();
                    Vec3 prev = lastPositions.get(id);
                    if (prev == null || prev.distanceToSqr(pos) > 0.01) {
                        lastPositions.put(id, pos);
                        lastMoveTime.put(id, now);
                    }
                }
            }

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

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof ChatScreen)) return;

            ScreenMouseEvents.allowMouseClick(screen).register((scr, click) -> {
                if (click.button() == 0) {
                    double mx = click.x(), my = click.y();
                    if (showHud && mx >= hudX && mx <= hudX + hudW && my >= hudY && my <= hudY + hudH) {
                        draggingWidget = 1;
                        dragOffsetX = mx - hudX;
                        dragOffsetY = my - hudY;
                        return false;
                    }
                    if (showKeystrokes && mx >= ksX && mx <= ksX + 58 && my >= ksY && my <= ksY + 52) {
                        draggingWidget = 2;
                        dragOffsetX = mx - ksX;
                        dragOffsetY = my - ksY;
                        return false;
                    }
                    if (showTargetHud && mx >= thX && mx <= thX + 124 && my >= thY && my <= thY + 32) {
                        draggingWidget = 3;
                        dragOffsetX = mx - thX;
                        dragOffsetY = my - thY;
                        return false;
                    }
                }
                return true;
            });

            ScreenMouseEvents.afterMouseDrag(screen).register((scr, click, dragX, dragY, consumed) -> {
                if (draggingWidget != 0 && click.button() == 0) {
                    if (draggingWidget == 1) {
                        hudX = (int) Math.max(2.0, Math.min(scaledWidth - hudW - 2.0, click.x() - dragOffsetX));
                        hudY = (int) Math.max(2.0, Math.min(scaledHeight - hudH - 2.0, click.y() - dragOffsetY));
                    } else if (draggingWidget == 2) {
                        ksX = (int) Math.max(2.0, Math.min(scaledWidth - 60.0, click.x() - dragOffsetX));
                        ksY = (int) Math.max(2.0, Math.min(scaledHeight - 54.0, click.y() - dragOffsetY));
                    } else if (draggingWidget == 3) {
                        thX = (int) Math.max(2.0, Math.min(scaledWidth - 126.0, click.x() - dragOffsetX));
                        thY = (int) Math.max(2.0, Math.min(scaledHeight - 34.0, click.y() - dragOffsetY));
                    }
                    return true;
                }
                return consumed;
            });

            ScreenMouseEvents.afterMouseRelease(screen).register((scr, click, consumed) -> {
                if (draggingWidget != 0 && click.button() == 0) {
                    draggingWidget = 0;
                    saveConfig();
                    return true;
                }
                return consumed;
            });

            ScreenEvents.afterRender(screen).register((scr, graphics, mouseX, mouseY, delta) ->
                    renderAllPulseVisuals(graphics, true)
            );
        });

        HudRenderCallback.EVENT.register((graphics, tickCounter) -> renderAllPulseVisuals(graphics, false));
    }
    private static void renderAllPulseVisuals(GuiGraphics graphics, boolean inChat) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;

        int pulseMain = getAnimatedPulseColor(0.0f);
        int pulseAlt = getAnimatedPulseColor(1.5f);

        if (showHud) {
            String nick = mc.player.getName().getString();
            int fps = mc.getFps();
            int ping = 0;
            if (mc.getConnection() != null) {
                PlayerInfo selfInfo = mc.getConnection().getPlayerInfo(mc.player.getUUID());
                if (selfInfo != null) ping = selfInfo.getLatency();
            }
            String time = LocalTime.now().format(TIME_FMT);
            String fpsStr = fps + "fps", pingStr = ping + "ms";

            int nickW = mc.font.width(nick);
            int fpsW = mc.font.width(fpsStr);
            int pingW = mc.font.width(pingStr);
            int timeW = mc.font.width(time);

            hudW = 22 + nickW + 14 + 11 + fpsW + 14 + 10 + pingW + 14 + 10 + timeW + 8;
            hudH = 18;

            drawRoundedRect(graphics, hudX - 1, hudY - 1, hudW + 2, hudH + 2, 5, (0x33 << 24) | (pulseMain & 0x00FFFFFF));
            drawRoundedRect(graphics, hudX, hudY, hudW, hudH, 4, 0xEE0B0B10);
            drawRoundedOutline(graphics, hudX, hudY, hudW, hudH, 4, inChat ? pulseAlt : ((0xAA << 24) | (pulseMain & 0x00FFFFFF)));

            int cx = hudX + 6, cy = hudY + 5;
            drawCustomHead(graphics, cx, cy, 8);
            cx += 13;
            graphics.drawString(mc.font, Component.literal("•"), cx, cy, 0xFF4A4A5A, false);
            cx += 8;

            graphics.drawString(mc.font, Component.literal(nick), cx, cy, 0xFFFFFFFF, false);
            cx += nickW + 5;
            graphics.drawString(mc.font, Component.literal("•"), cx, cy, 0xFF4A4A5A, false);
            cx += 9;

            graphics.renderOutline(cx, cy + 1, 8, 6, pulseAlt);
            graphics.fill(cx + 3, cy + 7, cx + 5, cy + 8, pulseAlt);
            cx += 11;
            graphics.drawString(mc.font, Component.literal(fpsStr), cx, cy, 0xFFFFFFFF, false);
            cx += fpsW + 5;
            graphics.drawString(mc.font, Component.literal("•"), cx, cy, 0xFF4A4A5A, false);
            cx += 9;

            graphics.fill(cx, cy + 6, cx + 2, cy + 8, pulseMain);
            graphics.fill(cx + 3, cy + 4, cx + 5, cy + 8, pulseMain);
            graphics.fill(cx + 6, cy + 2, cx + 8, cy + 8, pulseMain);
            cx += 11;
            graphics.drawString(mc.font, Component.literal(pingStr), cx, cy, 0xFFFFFFFF, false);
            cx += pingW + 5;
            graphics.drawString(mc.font, Component.literal("•"), cx, cy, 0xFF4A4A5A, false);
            cx += 9;

            graphics.renderOutline(cx, cy + 1, 7, 7, pulseAlt);
            graphics.fill(cx + 3, cy + 2, cx + 4, cy + 5, pulseAlt);
            graphics.fill(cx + 3, cy + 4, cx + 6, cy + 5, pulseAlt);
            cx += 10;
            graphics.drawString(mc.font, Component.literal(time), cx, cy, 0xFFFFFFFF, false);
        }

        if (showKeystrokes) {
            drawKeyCap(graphics, mc, ksX + 20, ksY, 18, 16, "W", mc.options.keyUp.isDown(), pulseMain);
            drawKeyCap(graphics, mc, ksX, ksY + 18, 18, 16, "A", mc.options.keyLeft.isDown(), pulseMain);
            drawKeyCap(graphics, mc, ksX + 20, ksY + 18, 18, 16, "S", mc.options.keyDown.isDown(), pulseMain);
            drawKeyCap(graphics, mc, ksX + 40, ksY + 18, 18, 16, "D", mc.options.keyRight.isDown(), pulseMain);
            drawKeyCap(graphics, mc, ksX, ksY + 36, 28, 15, "LMB", mc.options.keyAttack.isDown(), pulseAlt);
            drawKeyCap(graphics, mc, ksX + 30, ksY + 36, 28, 15, "RMB", mc.options.keyUse.isDown(), pulseAlt);
        }

        if (showTargetHud) {
            Player target = null;
            if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof Player p) {
                target = p;
            } else if (inChat) {
                target = mc.player;
            }

            if (target != null) {
                int w = 124, h = 32;
                drawRoundedRect(graphics, thX - 1, thY - 1, w + 2, h + 2, 5, (0x28 << 24) | (pulseMain & 0x00FFFFFF));
                drawRoundedRect(graphics, thX, thY, w, h, 4, 0xEE0B0B10);
                drawRoundedOutline(graphics, thX, thY, w, h, 4, inChat ? pulseAlt : ((0x99 << 24) | (pulseMain & 0x00FFFFFF)));

                if (mc.getConnection() != null) {
                    PlayerInfo info = mc.getConnection().getPlayerInfo(target.getUUID());
                    if (info != null) {
                        PlayerFaceRenderer.draw(graphics, info.getSkin(), thX + 5, thY + 5, 22);
                    }
                }

                String tName = target.getName().getString();
                if (tName.length() > 11) tName = tName.substring(0, 10) + "..";
                float hp = target.getHealth();
                float maxHp = Math.max(1.0f, target.getMaxHealth());
                double dist = mc.player.distanceTo(target);

                graphics.drawString(mc.font, Component.literal("§f§l" + tName), thX + 31, thY + 5, 0xFFFFFFFF, false);
                graphics.drawString(mc.font, Component.literal(String.format(Locale.ROOT, "§7%.1f HP §8• §b%.1fm", hp, dist)), thX + 31, thY + 15, 0xFFCCCCCC, false);

                int barW = 86;
                int filledW = (int) (barW * Math.min(1.0f, hp / maxHp));
                graphics.fill(thX + 31, thY + 25, thX + 31 + barW, thY + 28, 0xFF1A1A24);
                if (filledW > 0) {
                    graphics.fillGradient(thX + 31, thY + 25, thX + 31 + filledW, thY + 28, pulseMain, pulseAlt);
                }
            }
        }
    }

    private static void drawKeyCap(GuiGraphics g, Minecraft mc, int x, int y, int w, int h, String label, boolean pressed, int accent) {
        int bg = pressed ? ((0xAA << 24) | (accent & 0x00FFFFFF)) : 0xDD0B0B10;
        int border = pressed ? accent : 0xFF222230;
        drawRoundedRect(g, x, y, w, h, 3, bg);
        drawRoundedOutline(g, x, y, w, h, 3, border);
        int tx = x + (w - mc.font.width(label)) / 2;
        int ty = y + (h - 8) / 2;
        g.drawString(mc.font, Component.literal(label), tx, ty, 0xFFFFFFFF, false);
    }
    public static class ModActionScreen extends Screen {
        private String targetName;
        private String searchQuery = "";
        private int mode = 0; // 0 = главное, 1 = правила игры, 2 = муты, 3 = Pulse Visuals
        private int sortMode = 0; // 0 = А-Я, 1 = Пинг ↓, 2 = Статус (КП/AFK)
        private boolean onlyStaff = false;
        private boolean copiedToast = false;
        private EditBox searchField;
        private int scrollOffset = 0;
        private final long openTime;

        public ModActionScreen(String initialTarget) {
            super(Component.literal("Toploku Pulse"));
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
                    if (onlyStaff && !isStaffMember(info)) continue;
                    if (query.isEmpty() || name.toLowerCase(Locale.ROOT).contains(query)) {
                        list.add(info);
                    }
                }
            }

            if (sortMode == 1) {
                list.sort((a, b) -> Integer.compare(b.getLatency(), a.getLatency()));
            } else if (sortMode == 2) {
                list.sort((a, b) -> {
                    int sA = isStaffMember(a) ? 0 : (isPlayerAfk(a.getProfile().id()) ? 2 : 1);
                    int sB = isStaffMember(b) ? 0 : (isPlayerAfk(b.getProfile().id()) ? 2 : 1);
                    if (sA != sB) return Integer.compare(sA, sB);
                    return a.getProfile().name().compareToIgnoreCase(b.getProfile().name());
                });
            } else {
                list.sort((a, b) -> a.getProfile().name().compareToIgnoreCase(b.getProfile().name()));
            }
            return list;
        }

        @Override
        protected void init() {
            this.clearWidgets();
            int totalWidth = 368;
            int totalHeight = 204;
            int left = (this.width - totalWidth) / 2;
            int top = (this.height - totalHeight) / 2;

            searchField = new EditBox(this.font, left + 8, top + 24, 72, 15, Component.literal("Поиск"));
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
            int totalWidth = 368;
            int totalHeight = 204;
            int left = (this.width - totalWidth) / 2;
            int top = (this.height - totalHeight) / 2;
            this.clearWidgets();
            this.addRenderableWidget(searchField);
            rebuildAllButtons(left, top);
        }

        private void rebuildAllButtons(int left, int top) {
            int pulseMain = getPulseColor1();
            int pulseAlt = getPulseColor2();

            String sortLabel = sortMode == 1 ? "§b⇅ms" : (sortMode == 2 ? "§e⇅Ст" : "§7⇅АЯ");
            this.addRenderableWidget(new VisualButton(
                    left + 83, top + 24, 24, 15,
                    sortLabel,
                    0xFF16161F, 0xFF222230, pulseAlt,
                    btn -> {
                        sortMode = (sortMode + 1) % 3;
                        scrollOffset = 0;
                        this.rebuildPlayerButtons();
                    }
            ));

            this.addRenderableWidget(new VisualButton(
                    left + 109, top + 24, 23, 15,
                    onlyStaff ? "§dКП" : "§7Все",
                    0xFF16161F, 0xFF222230, pulseMain,
                    btn -> {
                        onlyStaff = !onlyStaff;
                        scrollOffset = 0;
                        this.rebuildPlayerButtons();
                    }
            ));

            List<PlayerInfo> players = getFilteredPlayerInfos();
            int maxVisible = 7;
            if (scrollOffset > Math.max(0, players.size() - maxVisible)) {
                scrollOffset = Math.max(0, players.size() - maxVisible);
            }

            for (int i = 0; i < Math.min(maxVisible, players.size()); i++) {
                PlayerInfo info = players.get(i + scrollOffset);
                String playerName = info.getProfile().name();
                boolean isSelected = playerName.equalsIgnoreCase(targetName);
                int btnY = top + 43 + i * 21;

                this.addRenderableWidget(new PlayerRowButton(
                        left + 8, btnY, 122, 18,
                        info, isSelected,
                        btn -> {
                            this.targetName = playerName;
                            this.copiedToast = false;
                            this.rebuildPlayerButtons();
                        }
                ));
            }
            int rightX = left + 144;
            int btnWidth = 214;
            int halfW = 105;

            this.addRenderableWidget(new VisualButton(
                    rightX + 86, top + 9, 16, 18,
                    "§f📋",
                    0xFF16161F, 0xFF222230, pulseAlt,
                    btn -> {
                        Minecraft.getInstance().keyboardHandler.setClipboard(targetName);
                        this.copiedToast = true;
                        this.rebuildPlayerButtons();
                    }
            ));
            this.addRenderableWidget(new VisualButton(
                    rightX + 104, top + 9, 16, 18,
                    "§b⚡",
                    0xFF16161F, 0xFF222230, pulseAlt,
                    btn -> sendCommand("tp " + targetName)
            ));
            this.addRenderableWidget(new VisualButton(
                    rightX + 122, top + 9, 16, 18,
                    "§e📜",
                    0xFF16161F, 0xFF222230, pulseAlt,
                    btn -> sendCommand("history " + targetName)
            ));

            this.addRenderableWidget(new VisualButton(
                    rightX + 141, top + 9, 34, 18,
                    "§fТема",
                    0xFF16161F, 0xFF222230, pulseMain,
                    btn -> {
                        themeIndex = (themeIndex + 1) % 3;
                        saveConfig();
                        this.rebuildPlayerButtons();
                    }
            ));

            this.addRenderableWidget(new VisualButton(
                    rightX + 177, top + 9, 37, 18,
                    mode == 3 ? "§bМеню" : "§dPulse",
                    0xFF16161F, 0xFF222230, pulseAlt,
                    btn -> {
                        this.mode = (this.mode == 3) ? 0 : 3;
                        this.rebuildPlayerButtons();
                    }
            ));

            if (mode == 0) {
                this.addRenderableWidget(new VisualButton(
                        rightX, top + 34, btnWidth, 21,
                        "§c⚡ Вызвать на проверку (/ss)",
                        0xFF19151C, 0xFF281C26, 0xFFE53935,
                        btn -> sendCommand("ss " + targetName)
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 58, btnWidth, 21,
                        "§b👁 Следить (/spec)",
                        0xFF141820, 0xFF1B2430, pulseAlt,
                        btn -> sendCommand("spec " + targetName)
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 82, btnWidth, 21,
                        "§c⛔ Наказания игры (3.1–3.8)",
                        0xFF1A1518, 0xFF281D21, 0xFFE53935,
                        btn -> {
                            this.mode = 1;
                            this.rebuildPlayerButtons();
                        }
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 106, btnWidth, 21,
                        "§d🔇 Муты чата (4.1–4.6)",
                        0xFF171521, 0xFF221E33, pulseMain,
                        btn -> {
                            this.mode = 2;
                            this.rebuildPlayerButtons();
                        }
                ));

                String reportBtnText = copiedToast
                        ? "§a✔ Скопировано в буфер!"
                        : (lastReportLog.isEmpty() ? "§7📋 В отчёт (шаблон цели)" : "§e📋 В отчёт (последний лог)");
                this.addRenderableWidget(new VisualButton(
                        rightX, top + 136, btnWidth, 20,
                        reportBtnText,
                        0xFF161922, 0xFF202636, pulseAlt,
                        btn -> {
                            String toCopy = lastReportLog.isEmpty()
                                    ? "[" + LocalTime.now().format(TIME_FMT) + "] Проверка / действие: " + targetName
                                    : lastReportLog;
                            Minecraft.getInstance().keyboardHandler.setClipboard(toCopy);
                            this.copiedToast = true;
                            this.rebuildPlayerButtons();
                        }
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 168, btnWidth, 22,
                        "§7Режим наблюдателя (/spec)",
                        0xFF15151E, 0xFF1F1F2C, pulseAlt,
                        btn -> sendCommand("spec")
                ));
            }
            else if (mode == 1) {
                this.addRenderableWidget(new VisualButton(
                        rightX, top + 34, halfW, 18,
                        "§c3.1 Читы (30d)",
                        0xFF1A1518, 0xFF281D21, 0xFFE53935,
                        btn -> sendCommand("ban " + targetName + " 30d 3.1")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX + halfW + 4, top + 34, halfW, 18,
                        "§c3.1 Призн. (20d)",
                        0xFF1A1518, 0xFF281D21, 0xFFE53935,
                        btn -> sendCommand("ban " + targetName + " 20d 3.1")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 55, halfW, 18,
                        "§c3.2 Обход (60d)",
                        0xFF1A1518, 0xFF281D21, 0xFFE53935,
                        btn -> sendCommand("ban " + targetName + " 60d 3.2")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX + halfW + 4, top + 55, halfW, 18,
                        "§c3.8 Мобилка (30d)",
                        0xFF1A1518, 0xFF281D21, 0xFFE53935,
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
                        0xFF1A1518, 0xFF281D21, 0xFFE53935,
                        btn -> sendCommand("ban " + targetName + " 15m 3.6")
                ));
                this.addRenderableWidget(new VisualButton(
                        rightX + halfW + 4, top + 122, halfW, 18,
                        "§c3.6 Бан 30m (4)",
                        0xFF1A1518, 0xFF281D21, 0xFFE53935,
                        btn -> sendCommand("ban " + targetName + " 30m 3.6")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 168, btnWidth, 22,
                        "← Назад",
                        0xFF16161F, 0xFF222230, pulseMain,
                        btn -> {
                            this.mode = 0;
                            this.rebuildPlayerButtons();
                        }
                ));
            } else if (mode == 2) {
                this.addRenderableWidget(new VisualButton(
                        rightX, top + 34, btnWidth, 19,
                        "§f4.1 Реклама §8(30m)",
                        0xFF171521, 0xFF221E33, pulseMain,
                        btn -> sendCommand("mute " + targetName + " 30m 4.1")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 56, btnWidth, 19,
                        "§f4.2 Розжиг / Оск. родных §8(30m)",
                        0xFF171521, 0xFF221E33, pulseMain,
                        btn -> sendCommand("mute " + targetName + " 30m 4.2")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 78, btnWidth, 19,
                        "§f4.4 Флуд / Спам §8(15m)",
                        0xFF171521, 0xFF221E33, pulseMain,
                        btn -> sendCommand("mute " + targetName + " 15m 4.4")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 100, btnWidth, 19,
                        "§f4.5 Оск. администрации §8(30m)",
                        0xFF171521, 0xFF221E33, pulseMain,
                        btn -> sendCommand("mute " + targetName + " 30m 4.5")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 122, btnWidth, 19,
                        "§f4.6 Войс-чат §8(15m)",
                        0xFF171521, 0xFF221E33, pulseMain,
                        btn -> sendCommand("mute " + targetName + " 15m 4.6")
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 168, btnWidth, 22,
                        "← Назад",
                        0xFF16161F, 0xFF222230, pulseMain,
                        btn -> {
                            this.mode = 0;
                            this.rebuildPlayerButtons();
                        }
                ));
            } else if (mode == 3) {
                this.addRenderableWidget(new VisualButton(
                        rightX, top + 36, btnWidth, 23,
                        "Watermark HUD: " + (showHud ? "§aВКЛ" : "§cВЫКЛ"),
                        0xFF171521, 0xFF221E33, pulseMain,
                        btn -> {
                            showHud = !showHud;
                            saveConfig();
                            this.rebuildPlayerButtons();
                        }
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 64, btnWidth, 23,
                        "Keystrokes (WASD): " + (showKeystrokes ? "§aВКЛ" : "§cВЫКЛ"),
                        0xFF171521, 0xFF221E33, pulseAlt,
                        btn -> {
                            showKeystrokes = !showKeystrokes;
                            saveConfig();
                            this.rebuildPlayerButtons();
                        }
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 92, btnWidth, 23,
                        "Target HUD (Цель): " + (showTargetHud ? "§aВКЛ" : "§cВЫКЛ"),
                        0xFF171521, 0xFF221E33, pulseMain,
                        btn -> {
                            showTargetHud = !showTargetHud;
                            saveConfig();
                            this.rebuildPlayerButtons();
                        }
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 120, btnWidth, 22,
                        "§7Сбросить позиции виджетов",
                        0xFF16161F, 0xFF222230, pulseAlt,
                        btn -> {
                            hudX = 6; hudY = 6;
                            ksX = 6; ksY = 30;
                            thX = 6; thY = 86;
                            saveConfig();
                        }
                ));

                this.addRenderableWidget(new VisualButton(
                        rightX, top + 168, btnWidth, 22,
                        "← Назад",
                        0xFF16161F, 0xFF222230, pulseMain,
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
                if (!commandWithoutSlash.equals("spec") && !commandWithoutSlash.startsWith("tp ") && !commandWithoutSlash.startsWith("history ")) {
                    lastReportLog = "[" + LocalTime.now().format(TIME_FMT) + "] /" + commandWithoutSlash;
                }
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

            int totalWidth = 368;
            int totalHeight = 204;
            int left = (this.width - totalWidth) / 2;
            int top = (this.height - totalHeight) / 2;

            int pulseMain = getAnimatedPulseColor(0.0f);
            int pulseAlt = getAnimatedPulseColor(1.5f);

            drawRoundedRect(graphics, left - 2, top - 2, totalWidth + 4, totalHeight + 4, 6, (0x28 << 24) | (pulseMain & 0x00FFFFFF));
            drawRoundedRect(graphics, left, top, totalWidth, totalHeight, 5, 0xF20B0B10);
            drawRoundedOutline(graphics, left, top, totalWidth, totalHeight, 5, (0xAA << 24) | (pulseMain & 0x00FFFFFF));
            graphics.fillGradient(left + 6, top + 1, left + totalWidth - 6, top + 2, pulseMain, pulseAlt);

            drawRoundedRect(graphics, left + 5, top + 5, 132, totalHeight - 10, 4, 0xAA12121A);
            drawRoundedRect(graphics, left + 140, top + 5, totalWidth - 145, totalHeight - 10, 4, 0xAA12121A);

            int totalOnline = 0;
            int staffOnline = 0;
            if (Minecraft.getInstance().getConnection() != null) {
                for (PlayerInfo info : Minecraft.getInstance().getConnection().getOnlinePlayers()) {
                    totalOnline++;
                    if (isStaffMember(info)) staffOnline++;
                }
            }

            drawCustomHead(graphics, left + 10, top + 10, 8);
            graphics.drawString(this.font, Component.literal("§fToploku §8• §7" + totalOnline + " §8| §dКП: " + staffOnline), left + 22, top + 10, 0xFFFFFFFF, false);

            List<PlayerInfo> filtered = getFilteredPlayerInfos();
            if (filtered.size() > 7) {
                int trackH = 144;
                int thumbH = Math.max(16, (int) (trackH * (7.0f / filtered.size())));
                int maxScroll = filtered.size() - 7;
                int thumbY = top + 43 + (int) ((trackH - thumbH) * ((float) scrollOffset / maxScroll));
                graphics.fill(left + 133, top + 43, left + 135, top + 43 + trackH, 0xFF1B1B24);
                graphics.fill(left + 133, thumbY, left + 135, thumbY + thumbH, pulseMain);
            }

            drawRoundedRect(graphics, left + 144, top + 9, 83, 18, 4, 0xFF16161F);
            drawRoundedOutline(graphics, left + 144, top + 9, 83, 18, 4, 0xFF242434);
            PlayerInfo targetInfo = null;
            if (Minecraft.getInstance().getConnection() != null) {
                targetInfo = Minecraft.getInstance().getConnection().getPlayerInfo(targetName);
            }
            int textOffset = 148;
            if (targetInfo != null) {
                PlayerFaceRenderer.draw(graphics, targetInfo.getSkin(), left + 147, top + 11, 14);
                textOffset = 164;
            }
            String shortName = targetName.length() > 9 ? targetName.substring(0, 8) + ".." : targetName;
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
            double dy = r - i - 0.5;
            int dx = (int) Math.floor(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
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
            double dy = r - i - 0.5;
            int dx = (int) Math.floor(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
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
            int accent = TemplateMod.getAnimatedPulseColor(0.0f);
            int bg = selected ? ((0x88 << 24) | (accent & 0x00FFFFFF)) : (hovered ? 0xFF1D1D28 : 0xFF14141C);
            int border = selected ? accent : (hovered ? 0xFF2D2D3D : 0xFF1D1D28);

            drawRoundedRect(graphics, this.getX(), this.getY(), this.width, this.height, 3, bg);
            drawRoundedOutline(graphics, this.getX(), this.getY(), this.width, this.height, 3, border);

            PlayerFaceRenderer.draw(graphics, info.getSkin(), this.getX() + 3, this.getY() + 3, 12);

            String name = info.getProfile().name();
            if (name.length() > 10) name = name.substring(0, 9) + "..";
            graphics.drawString(Minecraft.getInstance().font, Component.literal(name), this.getX() + 18, this.getY() + 5, 0xFFFFFFFF, false);

            boolean staff = TemplateMod.isStaffMember(info);
            boolean afk = TemplateMod.isPlayerAfk(info.getProfile().id());
            int ping = info.getLatency();
            String pingColor = ping < 80 ? "§7" : (ping < 150 ? "§e" : "§c");
            String statusPrefix = staff ? "§dКП " : (afk ? "§eAFK " : "");
            String rightText = statusPrefix + pingColor + ping;
            int rightW = Minecraft.getInstance().font.width(rightText);
            graphics.drawString(Minecraft.getInstance().font, Component.literal(rightText), this.getX() + this.width - rightW - 4, this.getY() + 5, 0xFFFFFFFF, false);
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
            int borderColor = hovered ? accentColor : 0xFF222230;

            drawRoundedRect(graphics, this.getX(), this.getY(), this.width, this.height, 3, color);
            drawRoundedOutline(graphics, this.getX(), this.getY(), this.width, this.height, 3, borderColor);

            int textX = this.getX() + (this.width - Minecraft.getInstance().font.width(this.getMessage())) / 2;
            int textY = this.getY() + (this.height - 8) / 2;
            graphics.drawString(Minecraft.getInstance().font, this.getMessage(), textX, textY, 0xFFFFFFFF, false);
        }
    }
}
