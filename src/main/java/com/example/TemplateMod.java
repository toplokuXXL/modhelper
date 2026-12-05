package com.example;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Consumer;

public class TemplateMod implements ModInitializer {
    public static final String MOD_TITLE = "ToplokuDLC";
    private static KeyMapping openMenuKey;
    public static boolean showHud = true;
    public static boolean showKeystrokes = true;
    public static boolean showTargetHud = true;
    public static boolean transparentMode = false;
    public static int themeIndex = 0;

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    public static int customTime = 0; // 0=Сервер, 1=День, 2=Закат, 3=Ночь

    public static int hudX = 6, hudY = 6, hudW = 190, hudH = 18;
    public static int ksX = 6, ksY = 30;
    public static int thX = 6, thY = 92;

    private static int draggingWidget = 0;
    private static double dragOffsetX = 0, dragOffsetY = 0;

    private static final List<Long> leftClicks = new ArrayList<>();
    private static final List<Long> rightClicks = new ArrayList<>();
    private static boolean prevLmbDown = false;
    private static boolean prevRmbDown = false;

    private static int ssAutoMsgTicks = -1;

    private static final Map<UUID, Vec3> lastPositions = new HashMap<>();
    private static final Map<UUID, Long> lastMoveTime = new HashMap<>();
    public static String lastMuteCmd = "";

    public record MuteLogEntry(String time, String target, String cmd) {}
    public static final List<MuteLogEntry> MUTE_HISTORY = new ArrayList<>();

    public static final int[] ACCENT_PALETTE = {
            0xFFFFFFFF,
            0xFF38BDF8,
            0xFF8B5CF6,
            0xFFF43F5E,
            0xFF10B981,
            0xFFF59E0B,
            0xFFEF4444
    };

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

    private static final int[][] CUSTOM_SKIN_HAT = {
            {0xFFFFFFFF, 0xFFFFFFFF, 0xFFF2F4F8, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFF2F4F8, 0xFFFFFFFF, 0xFFFFFFFF},
            {0xFFFFFFFF, 0xFFF2F4F8, 0xFFFFFFFF, 0xFFF2F4F8, 0xFFF2F4F8, 0xFFFFFFFF, 0xFFF2F4F8, 0xFFFFFFFF},
            {0xFFF2F4F8, 0xFFFFFFFF, 0x00000000, 0xFFF2F4F8, 0x00000000, 0x00000000, 0xFFFFFFFF, 0xFFF2F4F8},
            {0xFFFFFFFF, 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0xFFFFFFFF},
            {0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000},
            {0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000},
            {0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000},
            {0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000}
    };

    public static void drawCustomHead(GuiGraphics g, int x, int y, int size) {
        int step = Math.max(1, size / 8);
        int fullSize = step * 8;

        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                int px = x + col * step;
                int py = y + row * step;
                g.fill(px, py, px + step, py + step, CUSTOM_SKIN_HEAD[row][col]);
            }
        }

        int voxOffset = Math.max(1, step / 2);
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                int hatColor = CUSTOM_SKIN_HAT[row][col];
                if (hatColor != 0) {
                    int px = x + col * step;
                    int py = y + row * step;
                    g.fill(px + 1, py + step, px + step + 1, py + step + Math.max(1, voxOffset), 0x55000000);
                    int vx1 = px - (col == 0 ? 1 : 0);
                    int vy1 = py - (row == 0 ? 1 : 0);
                    int vx2 = px + step + (col == 7 ? 1 : 0);
                    int vy2 = py + step;
                    g.fill(vx1, vy1, vx2, vy2, hatColor);
                    g.fill(vx1, vy2 - 1, vx2, vy2, 0xFFD6DCE8);
                }
            }
        }

        g.renderOutline(x - 1, y - 1, fullSize + 2, fullSize + 2, 0xAA000000);
    }

    public static int getLeftCps() {
        long now = System.currentTimeMillis();
        leftClicks.removeIf(t -> now - t > 1000L);
        return leftClicks.size();
    }

    public static int getRightCps() {
        long now = System.currentTimeMillis();
        rightClicks.removeIf(t -> now - t > 1000L);
        return rightClicks.size();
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
        return ACCENT_PALETTE[Math.max(0, Math.min(ACCENT_PALETTE.length - 1, themeIndex))];
    }

    public static int getPulseColor2() {
        return switch (themeIndex) {
            case 0 -> 0xFFB8E2FF;
            case 1 -> 0xFF818CF8;
            case 2 -> 0xFF38BDF8;
            case 3 -> 0xFFFB923C;
            case 4 -> 0xFF34D399;
            case 5 -> 0xFFFDE047;
            default -> 0xFFFB7185;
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
        return FabricLoader.getInstance().getConfigDir().resolve("toplokudlc.properties");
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
                thY = Integer.parseInt(props.getProperty("thY", "92"));
                themeIndex = Integer.parseInt(props.getProperty("themeIndex", "0"));
                showHud = Boolean.parseBoolean(props.getProperty("showHud", "true"));
                showKeystrokes = Boolean.parseBoolean(props.getProperty("showKeystrokes", "true"));
                showTargetHud = Boolean.parseBoolean(props.getProperty("showTargetHud", "true"));
                transparentMode = Boolean.parseBoolean(props.getProperty("transparentMode", "false"));
                customTime = Integer.parseInt(props.getProperty("customTime", "0"));
            }
        } catch (Exception ignored) {}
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
            props.setProperty("transparentMode", String.valueOf(transparentMode));
            props.setProperty("customTime", String.valueOf(customTime));
            props.store(Files.newOutputStream(getConfigPath()), MOD_TITLE);
        } catch (Exception ignored) {}
    }

    @Override
    public void onInitialize() {
        if (FabricLoader.getInstance().getEnvironmentType() != EnvType.CLIENT) return;

        loadConfig();
        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.toplokudlc.open_menu",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                KeyMapping.Category.MISC
        ));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.level == null) return;

            while (openMenuKey.consumeClick()) {
                String preTarget = (mc.crosshairPickEntity instanceof Player p)
                        ? p.getGameProfile().name()
                        : mc.player.getGameProfile().name();
                mc.setScreen(new ModActionScreen(preTarget));
            }

            if (ssAutoMsgTicks > 0 && --ssAutoMsgTicks == 0) {
                mc.player.connection.sendChat("Привет! Ты вызван на проверку, у тебя есть 5 минут отправить мне айди одной из программ: AnyDesk/RuDesktop/Rustdesk. Проверки через дискорд мы не проводим. Неадекватное поведение/Игнорирование влечет за собой бан.");
                ssAutoMsgTicks = -1;
            }

            for (Player p : mc.level.players()) {
                UUID id = p.getUUID();
                Vec3 pos = p.position();
                Vec3 prev = lastPositions.get(id);
                if (prev == null || prev.distanceToSqr(pos) > 0.0025) {
                    lastPositions.put(id, pos);
                    lastMoveTime.put(id, System.currentTimeMillis());
                }
            }

            if (customTime > 0 && mc.level.getLevelData() instanceof ClientLevel.ClientLevelData data) {
                long ticks = switch (customTime) {
                    case 1 -> 1000L;
                    case 2 -> 13000L;
                    default -> 18000L;
                };
                data.setDayTime(ticks);
            }
        });

        HudRenderCallback.EVENT.register((graphics, tickCounter) -> {
            Minecraft mc = Minecraft.getInstance();
            renderAllPulseVisuals(graphics, mc.screen instanceof ChatScreen);
        });

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof ChatScreen) {
                ScreenMouseEvents.afterMouseClick(screen).register((scr, event, consumed) -> {
                    double mx = event.x(), my = event.y();
                    if (showHud && mx >= hudX && mx <= hudX + hudW && my >= hudY && my <= hudY + hudH) {
                        draggingWidget = 1; dragOffsetX = mx - hudX; dragOffsetY = my - hudY;
                    } else if (showKeystrokes && mx >= ksX && mx <= ksX + 64 && my >= ksY && my <= ksY + 57) {
                        draggingWidget = 2; dragOffsetX = mx - ksX; dragOffsetY = my - ksY;
                    } else if (showTargetHud && mx >= thX && mx <= thX + 124 && my >= thY && my <= thY + 32) {
                        draggingWidget = 3; dragOffsetX = mx - thX; dragOffsetY = my - thY;
                    }
                    return consumed;
                });
                ScreenMouseEvents.afterMouseRelease(screen).register((scr, event, consumed) -> {
                    if (draggingWidget != 0) {
                        draggingWidget = 0;
                        saveConfig();
                    }
                    return consumed;
                });
                ScreenMouseEvents.afterMouseDrag(screen).register((scr, event, dx, dy, consumed) -> {
                    if (draggingWidget == 1) { hudX = (int) (event.x() - dragOffsetX); hudY = (int) (event.y() - dragOffsetY); }
                    else if (draggingWidget == 2) { ksX = (int) (event.x() - dragOffsetX); ksY = (int) (event.y() - dragOffsetY); }
                    else if (draggingWidget == 3) { thX = (int) (event.x() - dragOffsetX); thY = (int) (event.y() - dragOffsetY); }
                    return consumed;
                });
            }
        });
    }

    // ====== Обновлённые визуальные хелперы ======

    public static void drawCleanBox(GuiGraphics g, int x, int y, int w, int h, int bg, int border) {
        g.fill(x + 1, y, x + w - 1, y + h, bg);
        g.fill(x, y + 1, x + 1, y + h - 1, bg);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, bg);

        g.fill(x + 1, y, x + w - 1, y + 1, border);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, border);
        g.fill(x, y + 1, x + 1, y + h - 1, border);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, border);
    }

    private static void drawCard(GuiGraphics g, int x, int y, int w, int h) {
        drawCleanBox(g, x, y, w, h, 0xFF0E0E14, 0xFF1C1C24);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, 0x14FFFFFF);
    }

    private static void drawGlow(GuiGraphics g, int x, int y, int w, int h, int color) {
        int rgb = color & 0x00FFFFFF;
        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, rgb | 0x12000000);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, rgb | 0x24000000);
    }

    // ====== HUD рендер ======

    private static void renderAllPulseVisuals(GuiGraphics graphics, boolean inChat) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;

        long now = System.currentTimeMillis();
        boolean lmbNow = mc.options.keyAttack.isDown();
        boolean rmbNow = mc.options.keyUse.isDown();
        if (lmbNow && !prevLmbDown) leftClicks.add(now);
        if (rmbNow && !prevRmbDown) rightClicks.add(now);
        prevLmbDown = lmbNow;
        prevRmbDown = rmbNow;

        int pulseMain = getAnimatedPulseColor(0.0f);
        int pulseAlt = getAnimatedPulseColor(1.5f);
        int hudBg = transparentMode ? 0xB80B0B0E : 0xF00B0B0E;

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

            int titleW = mc.font.width(MOD_TITLE);
            int nickW = mc.font.width(nick);
            int fpsW = mc.font.width(fpsStr);
            int pingW = mc.font.width(pingStr);
            int timeW = mc.font.width(time);

            hudW = 20 + titleW + 13 + nickW + 13 + 11 + fpsW + 13 + 10 + pingW + 13 + 10 + timeW + 7;
            hudH = 18;

            drawCleanBox(graphics, hudX, hudY, hudW, hudH, hudBg, inChat ? 0xFFFFFFFF : 0xFF1F1F28);
            graphics.fillGradient(hudX + 1, hudY + hudH - 2, hudX + hudW - 1, hudY + hudH - 1, pulseMain, pulseAlt);

            int cx = hudX + 6, cy = hudY + 5;
            drawCustomHead(graphics, cx, cy, 8);
            cx += 12;
            graphics.drawString(mc.font, Component.literal("•"), cx, cy, 0xFF555566, false);
            cx += 8;

            graphics.drawString(mc.font, Component.literal("§f§l" + MOD_TITLE), cx, cy, 0xFFFFFFFF, false);
            cx += titleW + 5;
            graphics.drawString(mc.font, Component.literal("•"), cx, cy, 0xFF555566, false);
            cx += 8;

            graphics.drawString(mc.font, Component.literal("§7" + nick), cx, cy, 0xFFFFFFFF, false);
            cx += nickW + 5;
            graphics.drawString(mc.font, Component.literal("•"), cx, cy, 0xFF555566, false);
            cx += 8;

            graphics.renderOutline(cx, cy + 1, 8, 6, pulseAlt);
            graphics.fill(cx + 3, cy + 7, cx + 5, cy + 8, pulseAlt);
            cx += 11;
            graphics.drawString(mc.font, Component.literal(fpsStr), cx, cy, 0xFFFFFFFF, false);
            cx += fpsW + 5;
            graphics.drawString(mc.font, Component.literal("•"), cx, cy, 0xFF555566, false);
            cx += 8;

            graphics.fill(cx, cy + 6, cx + 2, cy + 8, pulseMain);
            graphics.fill(cx + 3, cy + 4, cx + 5, cy + 8, pulseMain);
            graphics.fill(cx + 6, cy + 2, cx + 8, cy + 8, pulseMain);
            cx += 11;
            graphics.drawString(mc.font, Component.literal(pingStr), cx, cy, 0xFFFFFFFF, false);
            cx += pingW + 5;
            graphics.drawString(mc.font, Component.literal("•"), cx, cy, 0xFF555566, false);
            cx += 8;

            graphics.renderOutline(cx, cy + 1, 7, 7, pulseAlt);
            graphics.fill(cx + 3, cy + 2, cx + 4, cy + 5, pulseAlt);
            graphics.fill(cx + 3, cy + 4, cx + 6, cy + 5, pulseAlt);
            cx += 10;
            graphics.drawString(mc.font, Component.literal(time), cx, cy, 0xFFFFFFFF, false);
        }

        if (showKeystrokes) {
            drawModernKey(graphics, mc, ksX + 22, ksY, 20, 17, "W", null, mc.options.keyUp.isDown(), pulseMain, hudBg);
            drawModernKey(graphics, mc, ksX, ksY + 19, 20, 17, "A", null, mc.options.keyLeft.isDown(), pulseMain, hudBg);
            drawModernKey(graphics, mc, ksX + 22, ksY + 19, 20, 17, "S", null, mc.options.keyDown.isDown(), pulseMain, hudBg);
            drawModernKey(graphics, mc, ksX + 44, ksY + 19, 20, 17, "D", null, mc.options.keyRight.isDown(), pulseMain, hudBg);

            int lCps = getLeftCps();
            int rCps = getRightCps();
            drawModernKey(graphics, mc, ksX, ksY + 38, 31, 19, "LMB", lCps + " CPS", lmbNow, pulseAlt, hudBg);
            drawModernKey(graphics, mc, ksX + 33, ksY + 38, 31, 19, "RMB", rCps + " CPS", rmbNow, pulseAlt, hudBg);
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
                drawCleanBox(graphics, thX, thY, w, h, hudBg, inChat ? 0xFFFFFFFF : 0xFF1F1F28);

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

                graphics.drawString(mc.font, Component.literal("§f" + tName), thX + 31, thY + 5, 0xFFFFFFFF, false);
                graphics.drawString(mc.font, Component.literal(String.format(Locale.ROOT, "§7%.1f HP §8• §f%.1fm", hp, dist)), thX + 31, thY + 15, 0xFFFFFFFF, false);

                int barW = 86;
                int filledW = (int) (barW * Math.min(1.0f, hp / maxHp));
                graphics.fill(thX + 31, thY + 25, thX + 31 + barW, thY + 28, 0xFF191920);
                if (filledW > 0) {
                    graphics.fillGradient(thX + 31, thY + 25, thX + 31 + filledW, thY + 28, pulseMain, pulseAlt);
                }
            }
        }
    }

    private static void drawModernKey(GuiGraphics g, Minecraft mc, int x, int y, int w, int h, String label, String subLabel, boolean pressed, int accent, int baseBg) {
        int bg = pressed ? ((0xD0 << 24) | (accent & 0x00FFFFFF)) : baseBg;
        int border = pressed ? 0xFFFFFFFF : 0xFF1F1F28;
        int textColor = (pressed && (accent & 0x00FFFFFF) == 0x00FFFFFF) ? 0xFF0B0B10 : 0xFFFFFFFF;
        drawCleanBox(g, x, y, w, h, bg, border);
        if (pressed) {
            g.fill(x + 2, y + h - 2, x + w - 2, y + h - 1, 0xFFFFFFFF);
        }

        if (subLabel == null) {
            int tx = x + (w - mc.font.width(label)) / 2;
            int ty = y + (h - 8) / 2;
            g.drawString(mc.font, Component.literal(label), tx, ty, textColor, false);
        } else {
            int tx = x + (w - mc.font.width(label)) / 2;
            g.drawString(mc.font, Component.literal(label), tx, y + 2, textColor, false);
            g.pose().pushMatrix();
            g.pose().translate(x + w / 2.0f, y + 11.5f);
            g.pose().scale(0.68f, 0.68f);
            int subW = mc.font.width(subLabel);
            g.drawString(mc.font, Component.literal(subLabel), -subW / 2, 0, pressed ? textColor : 0xFF9999AA, false);
            g.pose().popMatrix();
        }
    }

    // ====== Меню модерации ======

    public static class ModActionScreen extends Screen {
        private String targetName;
        private String searchQuery = "";
        private int activeTab = 0; // 0=Обзор, 1=Правила, 2=Муты, 3=Мир & HUD
        private int expandedGroup = 0;
        private int sortMode = 0;
        private boolean onlyStaff = false;
        private boolean copiedToast = false;
        private String pendingActionTemplate = "";
        private EditBox searchField;
        private int scrollOffset = 0;
        private int muteScrollOffset = 0;

        public ModActionScreen(String initialTarget) {
            super(Component.literal(MOD_TITLE));
            this.targetName = (initialTarget == null || initialTarget.isEmpty()) ? "Player" : initialTarget;
        }

        @Override
        protected void init() {
            rebuildAll();
        }

        private void rebuildAll() {
            this.clearWidgets();
            int w = 456, h = 236;
            int left = (this.width - w) / 2;
            int top = (this.height - h) / 2;

            if (activeTab == 0) {
                searchField = new EditBox(this.font, left + 98, top + 52, 96, 15, Component.literal(""));
                searchField.setValue(searchQuery);
                searchField.setHint(Component.literal("§7Поиск..."));
                searchField.setResponder(q -> {
                    this.searchQuery = q;
                    this.scrollOffset = 0;
                    rebuildAll();
                });
                this.addRenderableWidget(searchField);
            }
            rebuildWidgetsLayout(left, top);
        }

        private void stagePreset(String template) {
            this.pendingActionTemplate = template;
            this.copiedToast = false;
            rebuildAll();
        }

        private String getResolvedPendingCommand() {
            return pendingActionTemplate.replace("{target}", targetName);
        }

        private void sendCommand(String cmd) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.player.connection == null) return;
            mc.player.connection.sendCommand(cmd);

            String low = cmd.toLowerCase(Locale.ROOT).trim();

            if (low.startsWith("ss ")) {
                ssAutoMsgTicks = 120;
            }

            if (low.startsWith("mute") || low.startsWith("tempmute") || low.startsWith("ipmute")) {
                String shortTime = LocalTime.now().format(TIME_FMT);
                lastMuteCmd = "/" + cmd;
                MUTE_HISTORY.add(0, new MuteLogEntry(shortTime, targetName, lastMuteCmd));
                if (MUTE_HISTORY.size() > 50) MUTE_HISTORY.remove(MUTE_HISTORY.size() - 1);
                mc.keyboardHandler.setClipboard(lastMuteCmd);
                copiedToast = true;
                mc.player.displayClientMessage(Component.literal("§a[ToplokuDLC] Скопировано: §f" + lastMuteCmd), false);
            }

            this.onClose();
        }

        private boolean isSelfInSpectator() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getConnection() != null && mc.player != null) {
                PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
                return info != null && info.getGameMode() == GameType.SPECTATOR;
            }
            return false;
        }

        private void rebuildWidgetsLayout(int left, int top) {
            int accent = getPulseColor1();

            this.addRenderableWidget(new SidebarTabButton(left + 6, top + 40, 76, 17, "❖  Обзор", activeTab == 0, btn -> {
                activeTab = 0;
                rebuildAll();
            }));
            this.addRenderableWidget(new SidebarTabButton(left + 6, top + 60, 76, 17, "⚔  Правила", activeTab == 1, btn -> {
                activeTab = 1;
                rebuildAll();
            }));
            this.addRenderableWidget(new SidebarTabButton(left + 6, top + 80, 76, 17, "📜  Муты", activeTab == 2, btn -> {
                activeTab = 2;
                copiedToast = false;
                rebuildAll();
            }));
            this.addRenderableWidget(new SidebarTabButton(left + 6, top + 100, 76, 17, "✦  Мир & HUD", activeTab == 3, btn -> {
                activeTab = 3;
                rebuildAll();
            }));

            this.addRenderableWidget(new SystemButton(left + 336, top + 8, 42, 15, "§f📋 Ник", accent, btn -> {
                Minecraft.getInstance().keyboardHandler.setClipboard(targetName);
                copiedToast = true;
                rebuildAll();
            }));
            this.addRenderableWidget(new SystemButton(left + 381, top + 8, 32, 15, "§f/tp", accent, btn -> sendCommand("tp " + targetName)));
            this.addRenderableWidget(new SystemButton(left + 416, top + 8, 30, 15, "§7Hist", accent, btn -> sendCommand("history " + targetName)));

            int c1X = left + 92;
            int c2X = left + 206;
            int c3X = left + 320;
            int cardW = 108;
            int rightCardW = 126;
            int cardTop = top + 34;

            if (activeTab == 0) {
                String sortLabel = sortMode == 1 ? "§f⇅ms" : (sortMode == 2 ? "§e⇅Ст" : "§7⇅АЯ");
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 38, 46, 14, sortLabel, accent, btn -> {
                    sortMode = (sortMode + 1) % 3;
                    scrollOffset = 0;
                    rebuildAll();
                }));
                this.addRenderableWidget(new SystemButton(c1X + 55, cardTop + 38, 47, 14, onlyStaff ? "§fКП: Да" : "§7Все", accent, btn -> {
                    onlyStaff = !onlyStaff;
                    scrollOffset = 0;
                    rebuildAll();
                }));

                List<PlayerInfo> players = getFilteredPlayerInfos();
                int maxVisible = 6;
                if (scrollOffset > Math.max(0, players.size() - maxVisible)) {
                    scrollOffset = Math.max(0, players.size() - maxVisible);
                }
                for (int i = 0; i < Math.min(maxVisible, players.size()); i++) {
                    PlayerInfo info = players.get(i + scrollOffset);
                    String pName = info.getProfile().name();
                    this.addRenderableWidget(new PlayerRowButton(c1X + 6, cardTop + 56 + i * 21, cardW - 12, 19, info, pName.equalsIgnoreCase(targetName), btn -> {
                        this.targetName = pName;
                        this.copiedToast = false;
                        rebuildAll();
                    }));
                }

                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 22, cardW - 12, 17, "§c⚡ Проверка (/ss)", 0xFFEF4444, btn -> sendCommand("ss " + targetName)));

                boolean inSpec = isSelfInSpectator();
                String specLabel = inSpec ? "§a🚪 Выйти (/gm 0)" : "§f👁 Следить (/spec)";
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 42, cardW - 12, 17, specLabel, inSpec ? 0xFF10B981 : accent, btn -> {
                    if (inSpec) sendCommand("gm 0");
                    else sendCommand("spec " + targetName);
                }));

                String gameArrow = expandedGroup == 1 ? "§c▾ Наказания (3.x)" : "§c▸ Наказания (3.x)";
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 63, cardW - 12, 17, gameArrow, 0xFFEF4444, btn -> {
                    expandedGroup = (expandedGroup == 1) ? 0 : 1;
                    rebuildAll();
                }));
                int curY = cardTop + 83;
                if (expandedGroup == 1) {
                    this.addRenderableWidget(new SystemButton(c2X + 6, curY, 46, 15, "§c3.1 Читы", 0xFFEF4444, btn -> stagePreset("ban {target} 30d 3.1")));
                    this.addRenderableWidget(new SystemButton(c2X + 55, curY, 47, 15, "§e3.6 Помеха", 0xFFF59E0B, btn -> stagePreset("warn {target} 1w 3.6")));
                    curY += 17;
                    this.addRenderableWidget(new SystemButton(c2X + 6, curY, 46, 15, "§e3.6 Кик", 0xFFF59E0B, btn -> stagePreset("kick {target} 3.6")));
                    this.addRenderableWidget(new SystemButton(c2X + 55, curY, 47, 15, "§c3.2 IPBan", 0xFFEF4444, btn -> stagePreset("ipban {target} 60d 3.2")));
                    curY += 18;
                }

                String muteArrow = expandedGroup == 2 ? "§f▾ Муты (4.x)" : "§f▸ Муты (4.x)";
                this.addRenderableWidget(new SystemButton(c2X + 6, curY, cardW - 12, 17, muteArrow, accent, btn -> {
                    expandedGroup = (expandedGroup == 2) ? 0 : 2;
                    rebuildAll();
                }));
                curY += 20;

                if (expandedGroup == 2) {
                    this.addRenderableWidget(new SystemButton(c2X + 6, curY, 46, 15, "§f4.4 Флуд", accent, btn -> stagePreset("mute {target} 15m 4.4")));
                    this.addRenderableWidget(new SystemButton(c2X + 55, curY, 47, 15, "§f4.2 Розжиг", accent, btn -> stagePreset("mute {target} 30m 4.2")));
                    curY += 17;
                    this.addRenderableWidget(new SystemButton(c2X + 6, curY, 46, 15, "§f4.5 Адм.", accent, btn -> stagePreset("mute {target} 30m 4.5")));
                    this.addRenderableWidget(new SystemButton(c2X + 55, curY, 47, 15, "§f4.6 Войс", accent, btn -> stagePreset("mute {target} 15m 4.6")));
                    curY += 18;
                }

                if (!pendingActionTemplate.isEmpty()) {
                    this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 165, 74, 19, "§a✔ Выдать", 0xFF10B981, btn -> {
                        String cmd = getResolvedPendingCommand();
                        pendingActionTemplate = "";
                        sendCommand(cmd);
                    }));
                    this.addRenderableWidget(new SystemButton(c2X + 83, cardTop + 165, 19, 19, "§c✕", 0xFFEF4444, btn -> {
                        pendingActionTemplate = "";
                        rebuildAll();
                    }));
                } else {
                    String repLabel = copiedToast ? "§a✔ Скопировано!" : "§f📋 Коп. мут";
                    this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 165, cardW - 12, 19, repLabel, accent, btn -> {
                        String toCopy = lastMuteCmd.isEmpty() ? "/mute " + targetName + " 30m 4.5" : lastMuteCmd;
                        Minecraft.getInstance().keyboardHandler.setClipboard(toCopy);
                        copiedToast = true;
                        rebuildAll();
                    }));
                }
            } else if (activeTab == 1) {
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 24, cardW - 12, 17, "§c# Читы (30d 3.1)", 0xFFEF4444, btn -> stagePreset("ban {target} 30d 3.1")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 44, cardW - 12, 17, "§c# Призн. (20d 3.1)", 0xFFEF4444, btn -> stagePreset("ban {target} 20d 3.1")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 64, cardW - 12, 17, "§c# Обход (ipban 60d)", 0xFFEF4444, btn -> stagePreset("ipban {target} 60d 3.2")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 84, cardW - 12, 17, "§e# Помеха PvP (1w 3.6)", 0xFFF59E0B, btn -> stagePreset("warn {target} 1w 3.6")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 104, 46, 17, "§e# Кик 3.6", 0xFFF59E0B, btn -> stagePreset("kick {target} 3.6")));
                this.addRenderableWidget(new SystemButton(c1X + 55, cardTop + 104, 47, 17, "§c# 15m 3.6", 0xFFEF4444, btn -> stagePreset("ban {target} 15m 3.6")));

                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 24, cardW - 12, 17, "§f# Реклама (30m 4.1)", accent, btn -> stagePreset("mute {target} 30m 4.1")));
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 44, cardW - 12, 17, "§f# Розжиг/Род (30m 4.2)", accent, btn -> stagePreset("mute {target} 30m 4.2")));
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 64, cardW - 12, 17, "§f# Слив инфы (1d 4.3)", accent, btn -> stagePreset("mute {target} 1d 4.3")));
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 84, cardW - 12, 17, "§f# Флуд/Спам (15m 4.4)", accent, btn -> stagePreset("mute {target} 15m 4.4")));
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 104, cardW - 12, 17, "§f# Оск. Адм (30m 4.5)", accent, btn -> stagePreset("mute {target} 30m 4.5")));
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 124, cardW - 12, 17, "§f# Войс-чат (15m 4.6)", accent, btn -> stagePreset("mute {target} 15m 4.6")));

                if (!pendingActionTemplate.isEmpty()) {
                    this.addRenderableWidget(new SystemButton(c3X + 8, cardTop + 72, rightCardW - 16, 19, "§a✔ Выдать наказание", 0xFF10B981, btn -> {
                        String cmd = getResolvedPendingCommand();
                        pendingActionTemplate = "";
                        sendCommand(cmd);
                    }));
                    this.addRenderableWidget(new SystemButton(c3X + 8, cardTop + 95, rightCardW - 16, 17, "§c✕ Отмена", 0xFFEF4444, btn -> {
                        pendingActionTemplate = "";
                        rebuildAll();
                    }));
                }
            } else if (activeTab == 2) {
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 22, cardW - 12, 16, "§f4.1 Реклама (30m)", accent, btn -> stagePreset("mute {target} 30m 4.1")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 40, cardW - 12, 16, "§f4.2 Розжиг (30m)", accent, btn -> stagePreset("mute {target} 30m 4.2")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 58, cardW - 12, 16, "§f4.3 Слив (1d)", accent, btn -> stagePreset("mute {target} 1d 4.3")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 76, cardW - 12, 16, "§f4.4 Флуд (15m)", accent, btn -> stagePreset("mute {target} 15m 4.4")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 94, cardW - 12, 16, "§f4.5 Оск. Адм (30m)", accent, btn -> stagePreset("mute {target} 30m 4.5")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 112, cardW - 12, 16, "§f4.6 Войс (15m)", accent, btn -> stagePreset("mute {target} 15m 4.6")));

                if (!pendingActionTemplate.isEmpty()) {
                    this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 146, 74, 18, "§a✔ Выдать", 0xFF10B981, btn -> {
                        String cmd = getResolvedPendingCommand();
                        pendingActionTemplate = "";
                        sendCommand(cmd);
                    }));
                    this.addRenderableWidget(new SystemButton(c1X + 83, cardTop + 146, 19, 18, "§c✕", 0xFFEF4444, btn -> {
                        pendingActionTemplate = "";
                        rebuildAll();
                    }));
                } else {
                    this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 146, cardW - 12, 18, "§f📋 Коп. шаблон", accent, btn -> {
                        Minecraft.getInstance().keyboardHandler.setClipboard("/mute " + targetName + " 30m 4.5");
                        copiedToast = true;
                        rebuildAll();
                    }));
                }

                int maxMutes = 7;
                if (muteScrollOffset > Math.max(0, MUTE_HISTORY.size() - maxMutes)) {
                    muteScrollOffset = Math.max(0, MUTE_HISTORY.size() - maxMutes);
                }
                for (int i = 0; i < Math.min(maxMutes, MUTE_HISTORY.size()); i++) {
                    MuteLogEntry entry = MUTE_HISTORY.get(i + muteScrollOffset);
                    String btnText = "§7[" + entry.time() + "] §f" + entry.target();
                    this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 22 + i * 22, cardW - 12, 20, btnText, accent, btn -> {
                        Minecraft.getInstance().keyboardHandler.setClipboard(entry.cmd());
                        copiedToast = true;
                        rebuildAll();
                    }));
                }

                this.addRenderableWidget(new SystemButton(c3X + 8, cardTop + 24, rightCardW - 16, 18, "§f📋 Посл. команда", accent, btn -> {
                    String txt = lastMuteCmd.isEmpty() ? "/mute " + targetName + " 30m 4.5" : lastMuteCmd;
                    Minecraft.getInstance().keyboardHandler.setClipboard(txt);
                    copiedToast = true;
                    rebuildAll();
                }));
                this.addRenderableWidget(new SystemButton(c3X + 8, cardTop + 46, rightCardW - 16, 18, "§b📚 Все команды (" + MUTE_HISTORY.size() + ")", accent, btn -> {
                    if (!MUTE_HISTORY.isEmpty()) {
                        StringBuilder sb = new StringBuilder();
                        for (MuteLogEntry e : MUTE_HISTORY) {
                            if (!sb.isEmpty()) sb.append("\n");
                            sb.append(e.cmd());
                        }
                        Minecraft.getInstance().keyboardHandler.setClipboard(sb.toString());
                        copiedToast = true;
                        rebuildAll();
                    }
                }));
                this.addRenderableWidget(new SystemButton(c3X + 8, cardTop + 68, rightCardW - 16, 18, "§c🗑 Очистить лог", 0xFFEF4444, btn -> {
                    MUTE_HISTORY.clear();
                    muteScrollOffset = 0;
                    copiedToast = false;
                    rebuildAll();
                }));
            } else if (activeTab == 3) {
                this.addRenderableWidget(new SwitchRowButton(c1X + 6, cardTop + 24, cardW - 12, 18, "Watermark", showHud, accent, btn -> {
                    showHud = !showHud; saveConfig(); rebuildAll();
                }));
                this.addRenderableWidget(new SwitchRowButton(c1X + 6, cardTop + 45, cardW - 12, 18, "Keystrokes", showKeystrokes, accent, btn -> {
                    showKeystrokes = !showKeystrokes; saveConfig(); rebuildAll();
                }));
                this.addRenderableWidget(new SwitchRowButton(c1X + 6, cardTop + 66, cardW - 12, 18, "TargetHUD", showTargetHud, accent, btn -> {
                    showTargetHud = !showTargetHud; saveConfig(); rebuildAll();
                }));
                this.addRenderableWidget(new SwitchRowButton(c1X + 6, cardTop + 87, cardW - 12, 18, "Прозрачность", transparentMode, accent, btn -> {
                    transparentMode = !transparentMode; saveConfig(); rebuildAll();
                }));

                String[] tNames = {"Сервер", "День", "Закат", "Ночь"};
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 24, cardW - 12, 18, "§f☀ Время: " + tNames[customTime], accent, btn -> {
                    customTime = (customTime + 1) % 4; saveConfig(); rebuildAll();
                }));

                for (int i = 0; i < ACCENT_PALETTE.length; i++) {
                    final int idx = i;
                    int sx = c3X + 8 + (i % 4) * 28;
                    int sy = cardTop + 28 + (i / 4) * 22;
                    this.addRenderableWidget(new ColorSwatchButton(sx, sy, 24, 18, ACCENT_PALETTE[i], themeIndex == i, btn -> {
                        themeIndex = idx; saveConfig(); rebuildAll();
                    }));
                }
            }
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            g.fill(0, 0, this.width, this.height, 0x99000000);
            g.fillGradient(0, 0, this.width, this.height, 0x33000000, 0x77000000);

            int w = 456, h = 236;
            int left = (this.width - w) / 2;
            int top = (this.height - h) / 2;
            int p1 = getAnimatedPulseColor(0.0f);
            int p2 = getAnimatedPulseColor(1.5f);

            g.fill(left - 3, top + 4, left + w + 3, top + h + 4, 0x33000000);
            g.fill(left - 1, top + 2, left + w + 1, top + h + 2, 0x55000000);

            drawCleanBox(g, left, top, w, h, 0xFA0A0A0F, 0xFF20202A);

            g.fillGradient(left + 1, top + 1, left + w - 1, top + 3, p1, p2);
            g.fill(left + 1, top + 3, left + w - 1, top + 4, 0x18FFFFFF);

            drawCustomHead(g, left + 10, top + 8, 16);
            g.drawString(this.font, Component.literal("§f§l" + MOD_TITLE + " §8| §7Цель: §f" + targetName), left + 32, top + 12, -1, false);

            drawCleanBox(g, left + 4, top + 34, 80, h - 40, 0xFF0B0B10, 0xFF1A1A22);

            int c1X = left + 92, c2X = left + 206, c3X = left + 320;
            int cardW = 108, rightCardW = 126, cardTop = top + 34, cardH = h - 40;

            drawCard(g, c1X, cardTop, cardW, cardH);
            drawCard(g, c2X, cardTop, cardW, cardH);
            drawCard(g, c3X, cardTop, rightCardW, cardH);

            if (activeTab == 0) {
                g.drawString(this.font, Component.literal("§fИгроки (" + getFilteredPlayerInfos().size() + ")"), c1X + 6, cardTop + 6, -1, false);
                g.drawString(this.font, Component.literal("§fДействия"), c2X + 6, cardTop + 6, -1, false);
                g.drawString(this.font, Component.literal("§fИнфо / Мут"), c3X + 8, cardTop + 6, -1, false);

                g.drawString(this.font, Component.literal("§7Ник: §f" + targetName), c3X + 8, cardTop + 24, -1, false);
                if (!pendingActionTemplate.isEmpty()) {
                    g.drawString(this.font, Component.literal("§eПредпросмотр:"), c3X + 8, cardTop + 44, -1, false);
                    String prev = "/" + getResolvedPendingCommand();
                    g.drawString(this.font, Component.literal("§f" + (prev.length() > 19 ? prev.substring(0, 18) + ".." : prev)), c3X + 8, cardTop + 56, -1, false);
                }
                if (!lastMuteCmd.isEmpty()) {
                    g.drawString(this.font, Component.literal("§aПоследний мут:"), c3X + 8, cardTop + 80, -1, false);
                    String shortCmd = lastMuteCmd.length() > 19 ? lastMuteCmd.substring(0, 18) + ".." : lastMuteCmd;
                    g.drawString(this.font, Component.literal("§7" + shortCmd), c3X + 8, cardTop + 92, -1, false);
                }
            } else if (activeTab == 1) {
                g.drawString(this.font, Component.literal("§cНаказания (3.x)"), c1X + 6, cardTop + 6, -1, false);
                g.drawString(this.font, Component.literal("§bМуты (4.x)"), c2X + 6, cardTop + 6, -1, false);
                g.drawString(this.font, Component.literal("§fПодтверждение"), c3X + 8, cardTop + 6, -1, false);
                if (!pendingActionTemplate.isEmpty()) {
                    g.drawString(this.font, Component.literal("§7Команда:"), c3X + 8, cardTop + 26, -1, false);
                    String prev = "/" + getResolvedPendingCommand();
                    g.drawString(this.font, Component.literal("§e" + (prev.length() > 19 ? prev.substring(0, 18) + ".." : prev)), c3X + 8, cardTop + 38, -1, false);
                } else {
                    g.drawString(this.font, Component.literal("§7Выберите пункт"), c3X + 8, cardTop + 26, -1, false);
                }
            } else if (activeTab == 2) {
                g.drawString(this.font, Component.literal("§bВыдать мут (4.x)"), c1X + 6, cardTop + 6, -1, false);
                g.drawString(this.font, Component.literal("§fЖурнал (" + MUTE_HISTORY.size() + ")"), c2X + 6, cardTop + 6, -1, false);
                g.drawString(this.font, Component.literal("§fКопирование"), c3X + 8, cardTop + 6, -1, false);

                if (!pendingActionTemplate.isEmpty()) {
                    String prev = "/" + getResolvedPendingCommand();
                    g.drawString(this.font, Component.literal("§e" + (prev.length() > 17 ? prev.substring(0, 16) + ".." : prev)), c1X + 6, cardTop + 134, -1, false);
                }
                if (MUTE_HISTORY.isEmpty()) {
                    g.drawString(this.font, Component.literal("§7Пока пусто"), c2X + 20, cardTop + 85, -1, false);
                }
                if (copiedToast) {
                    g.drawString(this.font, Component.literal("§a✔ В буфере обмена!"), c3X + 8, cardTop + 100, -1, false);
                }
                if (!lastMuteCmd.isEmpty()) {
                    g.drawString(this.font, Component.literal("§7Посл: §f" + (lastMuteCmd.length() > 15 ? lastMuteCmd.substring(0, 14) + ".." : lastMuteCmd)), c3X + 8, cardTop + 116, -1, false);
                }
            } else {
                g.drawString(this.font, Component.literal("§fЭлементы HUD"), c1X + 6, cardTop + 6, -1, false);
                g.drawString(this.font, Component.literal("§fВремя суток"), c2X + 6, cardTop + 6, -1, false);
                g.drawString(this.font, Component.literal("§fАкцент темы"), c3X + 8, cardTop + 6, -1, false);
                g.drawString(this.font, Component.literal("§7Чат (T) -> тащи HUD"), c3X + 8, cardTop + 85, -1, false);
            }

            super.render(g, mx, my, delta);
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double hAmt, double vAmt) {
            if (activeTab == 0) {
                int maxScroll = Math.max(0, getFilteredPlayerInfos().size() - 6);
                scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) vAmt));
                rebuildAll();
                return true;
            } else if (activeTab == 2) {
                int maxScroll = Math.max(0, MUTE_HISTORY.size() - 7);
                muteScrollOffset = Math.max(0, Math.min(maxScroll, muteScrollOffset - (int) vAmt));
                rebuildAll();
                return true;
            }
            return super.mouseScrolled(mx, my, hAmt, vAmt);
        }

        private List<PlayerInfo> getFilteredPlayerInfos() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getConnection() == null) return List.of();
            String q = searchQuery.toLowerCase(Locale.ROOT);
            List<PlayerInfo> list = new ArrayList<>(mc.getConnection().getOnlinePlayers());
            list.removeIf(info -> !info.getProfile().name().toLowerCase(Locale.ROOT).contains(q));
            if (onlyStaff) list.removeIf(info -> !isStaffMember(info));

            if (sortMode == 1) {
                list.sort(Comparator.comparingInt(PlayerInfo::getLatency));
            } else if (sortMode == 2) {
                list.sort((a, b) -> Boolean.compare(isStaffMember(b), isStaffMember(a)));
            } else {
                list.sort(Comparator.comparing(info -> info.getProfile().name().toLowerCase(Locale.ROOT)));
            }
            return list;
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    // ====== Кнопки ======

    public static class SidebarTabButton extends Button {
        private final boolean active;

        public SidebarTabButton(int x, int y, int w, int h, String text, boolean active, Consumer<Button> onPress) {
            super(x, y, w, h, Component.literal(text), onPress::accept, DEFAULT_NARRATION);
            this.active = active;
        }

        @Override
        protected void renderContents(GuiGraphics g, int mx, int my, float delta) {
            int accent = getPulseColor1();

            if (active) {
                g.fillGradient(getX(), getY(), getX() + width, getY() + height, 0xFF1F1F2B, 0xFF14141B);
                g.fill(getX(), getY() + 2, getX() + 2, getY() + height - 2, accent);
                g.fill(getX() + 2, getY(), getX() + width, getY() + 1, 0x20FFFFFF);
            } else if (this.isHovered()) {
                g.fill(getX(), getY(), getX() + width, getY() + height, 0xFF14141C);
                g.fill(getX(), getY() + 2, getX() + 2, getY() + height - 2, (accent & 0x00FFFFFF) | 0x80000000);
            }

            g.drawString(Minecraft.getInstance().font, getMessage(),
                    getX() + 7, getY() + (height - 8) / 2,
                    active ? 0xFFFFFFFF : (this.isHovered() ? 0xFFCCCCDD : 0xFF9999AA), false);
        }
    }

    public static class PlayerRowButton extends Button {
        private final PlayerInfo info;
        private final boolean selected;

        public PlayerRowButton(int x, int y, int w, int h, PlayerInfo info, boolean selected, Consumer<Button> onPress) {
            super(x, y, w, h, Component.literal(info.getProfile().name()), onPress::accept, DEFAULT_NARRATION);
            this.info = info;
            this.selected = selected;
        }

        @Override
        protected void renderContents(GuiGraphics g, int mx, int my, float delta) {
            int accent = getPulseColor1();

            if (selected) {
                g.fill(getX() - 1, getY() - 1, getX() + width + 1, getY() + height + 1, (accent & 0x00FFFFFF) | 0x33000000);
                drawCleanBox(g, getX(), getY(), width, height, (accent & 0x00FFFFFF) | 0x44000000, accent);
            } else {
                int bg = this.isHovered() ? 0xFF1A1A22 : 0xFF12121A;
                int br = this.isHovered() ? 0xFF2A2A36 : 0xFF1E1E28;
                drawCleanBox(g, getX(), getY(), width, height, bg, br);
            }

            PlayerFaceRenderer.draw(g, info.getSkin(), getX() + 3, getY() + 3, 13);

            String name = info.getProfile().name();
            if (name.length() > 10) name = name.substring(0, 9) + "..";
            String prefix = isStaffMember(info) ? "§e★ " : (isPlayerAfk(info.getProfile().id()) ? "§7[AFK] " : "§f");
            g.drawString(Minecraft.getInstance().font, Component.literal(prefix + name), getX() + 19, getY() + 6, -1, false);

            if (this.isHovered()) {
                g.setComponentTooltipForNextFrame(Minecraft.getInstance().font, List.of(
                        Component.literal("Ник: " + info.getProfile().name()),
                        Component.literal("Пинг: " + info.getLatency() + " ms").withStyle(ChatFormatting.AQUA)
                ), mx, my);
            }
        }
    }

    public static class SystemButton extends Button {
        private final int accentColor;

        public SystemButton(int x, int y, int w, int h, String text, int accentColor, Consumer<Button> onPress) {
            super(x, y, w, h, Component.literal(text), onPress::accept, DEFAULT_NARRATION);
            this.accentColor = accentColor;
        }

        @Override
        protected void renderContents(GuiGraphics g, int mx, int my, float delta) {
            if (this.isHovered()) drawGlow(g, getX(), getY(), width, height, accentColor);

            int bgTop = this.isHovered() ? 0xFF262633 : 0xFF1A1A24;
            int bgBot = this.isHovered() ? 0xFF1A1A24 : 0xFF13131C;
            int border = this.isHovered() ? accentColor : 0xFF23232E;

            g.fillGradient(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, bgTop, bgBot);

            g.fill(getX() + 1, getY(), getX() + width - 1, getY() + 1, border);
            g.fill(getX() + 1, getY() + height - 1, getX() + width - 1, getY() + height, border);
            g.fill(getX(), getY() + 1, getX() + 1, getY() + height - 1, border);
            g.fill(getX() + width - 1, getY() + 1, getX() + width, getY() + height - 1, border);

            g.drawCenteredString(Minecraft.getInstance().font, getMessage(), getX() + width / 2, getY() + (height - 8) / 2, -1);
        }
    }

    public static class SwitchRowButton extends Button {
        private final boolean enabledState;
        private final int accentColor;

        public SwitchRowButton(int x, int y, int w, int h, String label, boolean enabledState, int accentColor, Consumer<Button> onPress) {
            super(x, y, w, h, Component.literal(label), onPress::accept, DEFAULT_NARRATION);
            this.enabledState = enabledState;
            this.accentColor = accentColor;
        }

        @Override
        protected void renderContents(GuiGraphics g, int mx, int my, float delta) {
            int bg = this.isHovered() ? 0xFF1C1C26 : 0xFF13131B;
            int br = this.isHovered() ? ((accentColor & 0x00FFFFFF) | 0x66000000) : 0xFF20202C;
            drawCleanBox(g, getX(), getY(), width, height, bg, br);
            g.drawString(Minecraft.getInstance().font, getMessage(), getX() + 7, getY() + (height - 8) / 2, 0xFFDDDDDD, false);

            int pillW = 22, pillH = 11;
            int px = getX() + width - pillW - 6;
            int py = getY() + (height - pillH) / 2;

            if (enabledState) {
                g.fill(px - 1, py - 1, px + pillW + 1, py + pillH + 1, (accentColor & 0x00FFFFFF) | 0x30000000);
            }

            g.fill(px, py, px + pillW, py + pillH, enabledState ? accentColor : 0xFF2A2A35);

            int knobX = enabledState ? (px + pillW - 9) : (px + 2);
            int knobColor = (enabledState && (accentColor & 0x00FFFFFF) == 0x00FFFFFF) ? 0xFF0B0B10 : 0xFFFFFFFF;
            g.fill(knobX, py + 2, knobX + 7, py + pillH - 2, knobColor);
        }
    }

    public static class ColorSwatchButton extends Button {
        private final int color;
        private final boolean selected;

        public ColorSwatchButton(int x, int y, int w, int h, int color, boolean selected, Consumer<Button> onPress) {
            super(x, y, w, h, Component.empty(), onPress::accept, DEFAULT_NARRATION);
            this.color = color;
            this.selected = selected;
        }

        @Override
        protected void renderContents(GuiGraphics g, int mx, int my, float delta) {
            if (selected) {
                g.fill(getX() - 2, getY() - 2, getX() + width + 2, getY() + height + 2, (color & 0x00FFFFFF) | 0x40000000);
            }
            int br = selected ? 0xFFFFFFFF : (this.isHovered() ? 0xFFAAAAAA : 0xFF1F1F28);
            drawCleanBox(g, getX(), getY(), width, height, color, br);
            if (selected) {
                g.renderOutline(getX() - 1, getY() - 1, width + 2, height + 2, (color & 0x00FFFFFF) | 0x80000000);
            }
        }
    }
}
