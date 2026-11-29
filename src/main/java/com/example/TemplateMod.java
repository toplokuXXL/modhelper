package com.example;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Consumer;

public class TemplateMod implements ModInitializer, ClientModInitializer {
    @Override
    public void onInitialize() {}

    public static final String MOD_TITLE = "ToplokuDLC";
    private static KeyMapping openMenuKey;
    public static boolean showHud = true;
    public static boolean showKeystrokes = true;
    public static boolean showTargetHud = true;
    public static boolean transparentMode = false;
    public static int themeIndex = 0;

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter LOG_FMT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    public static int customWeather = 0; // 0=Сервер, 1=Ясно, 2=Дождь, 3=Гроза, 4=Снег
    public static int customTime = 0;    // 0=Сервер, 1=День, 2=Закат, 3=Ночь
    public static boolean fpsBoost = false;

    public static int hudX = 6, hudY = 6, hudW = 190, hudH = 18;
    public static int ksX = 6, ksY = 30;
    public static int thX = 6, thY = 92;

    private static int draggingWidget = 0;
    private static double dragOffsetX = 0, dragOffsetY = 0;

    private static final List<Long> leftClicks = new ArrayList<>();
    private static final List<Long> rightClicks = new ArrayList<>();
    private static boolean prevLmbDown = false;
    private static boolean prevRmbDown = false;
    private static boolean prevShiftLmbDown = false;

    private static int ssAutoMsgTicks = -1;
    private static final Random weatherRng = new Random();

    private static final Map<UUID, Vec3> lastPositions = new HashMap<>();
    private static final Map<UUID, Long> lastMoveTime = new HashMap<>();
    public static String lastReportLog = "";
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

    public static void drawCustomHead(GuiGraphics g, int x, int y, int size) {
        int step = Math.max(1, size / 8);
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                g.fill(x + col * step, y + row * step, x + (col + 1) * step, y + (row + 1) * step, CUSTOM_SKIN_HEAD[row][col]);
            }
        }
        g.renderOutline(x - 1, y - 1, step * 8 + 2, step * 8 + 2, 0x88000000);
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
                customWeather = Integer.parseInt(props.getProperty("customWeather", "0"));
                customTime = Integer.parseInt(props.getProperty("customTime", "0"));
                fpsBoost = Boolean.parseBoolean(props.getProperty("fpsBoost", "false"));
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
            props.setProperty("customWeather", String.valueOf(customWeather));
            props.setProperty("customTime", String.valueOf(customTime));
            props.setProperty("fpsBoost", String.valueOf(fpsBoost));
            props.store(Files.newOutputStream(getConfigPath()), MOD_TITLE);
        } catch (Exception ignored) {}
    }

    public static void applyFpsBoost(Minecraft mc, boolean enable) {
        fpsBoost = enable;
        if (mc == null || mc.options == null) return;
        mc.options.particles().set(enable ? ParticleStatus.MINIMAL : ParticleStatus.ALL);
        mc.options.cloudStatus().set(enable ? CloudStatus.OFF : CloudStatus.FANCY);
        mc.options.entityShadows().set(!enable);
        mc.options.bobView().set(!enable);
        if (enable && mc.options.renderDistance().get() > 8) {
            mc.options.renderDistance().set(8);
        }
    }
    @Override
    public void onInitializeClient() {
        loadConfig();
        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.toplokudlc.open_menu",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                KeyMapping.Category.MISC
        ));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.level == null) return;

            // Открытие меню на R (или fallback по GLFW_KEY_R, если бинд не сработал)
            while (openMenuKey.consumeClick()) {
                String preTarget = (mc.crosshairPickEntity instanceof Player p)
                        ? p.getGameProfile().name()
                        : mc.player.getGameProfile().name();
                mc.setScreen(new ModActionScreen(preTarget));
            }

            // Надёжный Shift + ЛКМ по игроку (работает в любом режиме, включая /spec)
            long win = GLFW.glfwGetCurrentContext();
            if (mc.screen == null && win != 0) {
                boolean lDown = GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
                boolean shiftDown = GLFW.glfwGetKey(win, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                        || GLFW.glfwGetKey(win, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
                if (lDown && shiftDown && !prevShiftLmbDown && mc.crosshairPickEntity instanceof Player p) {
                    mc.setScreen(new ModActionScreen(p.getGameProfile().name()));
                }
                prevShiftLmbDown = lDown;
            } else {
                prevShiftLmbDown = false;
            }

            // Авто-сообщение после /ss через 6 секунд (120 тиков)
            if (ssAutoMsgTicks > 0 && --ssAutoMsgTicks == 0) {
                mc.player.connection.sendChat("Привет! Ты вызван на проверку, у тебя есть 5 минут отправить мне айди одной из программ: AnyDesk/RuDesktop/Rustdesk. Проверки через дискорд мы не проводим. Неадекватное поведение/Игнорирование влечет за собой бан.");
                ssAutoMsgTicks = -1;
            }

            // Трекинг AFK игроков
            for (Player p : mc.level.players()) {
                UUID id = p.getUUID();
                Vec3 pos = p.position();
                Vec3 prev = lastPositions.get(id);
                if (prev == null || prev.distanceToSqr(pos) > 0.0025) {
                    lastPositions.put(id, pos);
                    lastMoveTime.put(id, System.currentTimeMillis());
                }
            }

            // Рабочая кастомная погода (0=Сервер, 1=Ясно, 2=Дождь, 3=Гроза, 4=Снег)
            if (customWeather > 0) {
                mc.level.setRainLevel(customWeather == 1 ? 0.0f : 1.0f);
                mc.level.setThunderLevel(customWeather == 3 ? 1.0f : 0.0f);
                if (customWeather == 4) {
                    BlockPos bp = mc.player.blockPosition();
                    int count = fpsBoost ? 8 : 20;
                    for (int i = 0; i < count; i++) {
                        mc.level.addParticle(ParticleTypes.SNOWFLAKE,
                                bp.getX() + weatherRng.nextInt(24) - 12,
                                bp.getY() + weatherRng.nextInt(12) + 2,
                                bp.getZ() + weatherRng.nextInt(24) - 12,
                                0.0, -0.07, 0.0);
                    }
                }
            }

            // Рабочее кастомное время суток (0=Сервер, 1=День, 2=Закат, 3=Ночь)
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
                ScreenMouseEvents.afterMouseClick(screen).register((scr, event) -> {
                    double mx = event.x(), my = event.y();
                    if (showHud && mx >= hudX && mx <= hudX + hudW && my >= hudY && my <= hudY + hudH) {
                        draggingWidget = 1; dragOffsetX = mx - hudX; dragOffsetY = my - hudY;
                    } else if (showKeystrokes && mx >= ksX && mx <= ksX + 64 && my >= ksY && my <= ksY + 57) {
                        draggingWidget = 2; dragOffsetX = mx - ksX; dragOffsetY = my - ksY;
                    } else if (showTargetHud && mx >= thX && mx <= thX + 124 && my >= thY && my <= thY + 32) {
                        draggingWidget = 3; dragOffsetX = mx - thX; dragOffsetY = my - thY;
                    }
                });
                ScreenMouseEvents.afterMouseRelease(screen).register((scr, event) -> {
                    if (draggingWidget != 0) {
                        draggingWidget = 0;
                        saveConfig();
                    }
                });
                ScreenMouseEvents.afterMouseDrag(screen).register((scr, event, dx, dy) -> {
                    if (draggingWidget == 1) { hudX = (int) (event.x() - dragOffsetX); hudY = (int) (event.y() - dragOffsetY); }
                    else if (draggingWidget == 2) { ksX = (int) (event.x() - dragOffsetX); ksY = (int) (event.y() - dragOffsetY); }
                    else if (draggingWidget == 3) { thX = (int) (event.x() - dragOffsetX); thY = (int) (event.y() - dragOffsetY); }
                });
            }
        });
    }

    public static void drawCleanBox(GuiGraphics g, int x, int y, int w, int h, int bg, int border) {
        g.fill(x, y, x + w, y + h, bg);
        g.renderOutline(x, y, w, h, border);
    }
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
    public static class ModActionScreen extends Screen {
        private String targetName;
        private String searchQuery = "";
        private int activeTab = 0;
        private int expandedGroup = 0;
        private int sortMode = 0;
        private boolean onlyStaff = false;
        private boolean copiedToast = false;
        private String pendingActionTemplate = "";
        private EditBox searchField;
        private int scrollOffset = 0;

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

            // Авто-запуск сообщения через 6 сек при вызове на /ss
            if (cmd.toLowerCase(Locale.ROOT).startsWith("ss ")) {
                ssAutoMsgTicks = 120;
            }

            // Авто-копирование команды мута и лога в буфер обмена
            String low = cmd.toLowerCase(Locale.ROOT);
            if (low.startsWith("mute ") || low.startsWith("tempmute ")) {
                String modName = mc.player.getGameProfile().name();
                String time = LocalDateTime.now().format(LOG_FMT);
                lastReportLog = "/" + cmd + " | [" + time + "] [" + MOD_TITLE + "] Модер: " + modName + " -> Нарушитель: " + targetName;
                mc.keyboardHandler.setClipboard(lastReportLog);
                copiedToast = true;
                mc.player.displayClientMessage(Component.literal("§a[ToplokuDLC] Мут выдан! Команда и лог скопированы в буфер."), false);
            }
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
            this.addRenderableWidget(new SidebarTabButton(left + 6, top + 80, 76, 17, "✦  Мир & HUD", activeTab == 2, btn -> {
                activeTab = 2;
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

                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 22, cardW - 12, 17, "§c⚡ Проверка (/ss)", 0xFFEF4444, btn -> {
                    sendCommand("ss " + targetName);
                    onClose();
                }));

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
                    this.addRenderableWidget(new SystemButton(c2X + 55, curY, 47, 15, "§c3.2 Обход", 0xFFEF4444, btn -> stagePreset("ban {target} 60d 3.2")));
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
                    this.addRenderableWidget(new SystemButton(c2X + 55, curY, 47, 15, "§f4.2 Оск", accent, btn -> stagePreset("mute {target} 30m 4.2")));
                    curY += 17;
                    this.addRenderableWidget(new SystemButton(c2X + 6, curY, 46, 15, "§f4.1 Рекл.", accent, btn -> stagePreset("mute {target} 30m 4.1")));
                    this.addRenderableWidget(new SystemButton(c2X + 55, curY, 47, 15, "§f4.6 Войс", accent, btn -> stagePreset("mute {target} 15m 4.6")));
                    curY += 18;
                }

                if (!pendingActionTemplate.isEmpty()) {
                    this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 165, 74, 19, "§a✔ Выдать", 0xFF10B981, btn -> {
                        String cmd = getResolvedPendingCommand();
                        pendingActionTemplate = "";
                        sendCommand(cmd);
                        rebuildAll();
                    }));
                    this.addRenderableWidget(new SystemButton(c2X + 83, cardTop + 165, 19, 19, "§c✕", 0xFFEF4444, btn -> {
                        pendingActionTemplate = "";
                        rebuildAll();
                    }));
                } else {
                    String repLabel = copiedToast ? "§a✔ Скопировано!" : "§f📋 В отчёт (лог)";
                    this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 165, cardW - 12, 19, repLabel, accent, btn -> {
                        String toCopy = lastReportLog.isEmpty()
                                ? "[" + LocalTime.now().format(TIME_FMT) + "] [" + MOD_TITLE + "] Проверка: " + targetName
                                : lastReportLog;
                        Minecraft.getInstance().keyboardHandler.setClipboard(toCopy);
                        copiedToast = true;
                        rebuildAll();
                    }));
                }
            }
            else if (activeTab == 1) {
                // Колонка 1: Баны / Варны (3.x)
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 24, cardW - 12, 17, "§c# Читы (30d 3.1)", 0xFFEF4444, btn -> stagePreset("ban {target} 30d 3.1")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 44, cardW - 12, 17, "§c# Призн. (20d 3.1)", 0xFFEF4444, btn -> stagePreset("ban {target} 20d 3.1")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 64, cardW - 12, 17, "§c# Обход (60d 3.2)", 0xFFEF4444, btn -> stagePreset("ban {target} 60d 3.2")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 84, cardW - 12, 17, "§e# Помеха PvP (1w 3.6)", 0xFFF59E0B, btn -> stagePreset("warn {target} 1w 3.6")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 104, 46, 17, "§e# Кик 3.6", 0xFFF59E0B, btn -> stagePreset("kick {target} 3.6")));
                this.addRenderableWidget(new SystemButton(c1X + 55, cardTop + 104, 47, 17, "§c# 15m 3.6", 0xFFEF4444, btn -> stagePreset("ban {target} 15m 3.6")));

                // Колонка 2: Муты (4.x)
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 24, cardW - 12, 17, "§f# Флуд (15m 4.4)", accent, btn -> stagePreset("mute {target} 15m 4.4")));
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 44, cardW - 12, 17, "§f# Оск. (30m 4.2)", accent, btn -> stagePreset("mute {target} 30m 4.2")));
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 64, cardW - 12, 17, "§f# Реклама (30m 4.1)", accent, btn -> stagePreset("mute {target} 30m 4.1")));
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 84, cardW - 12, 17, "§f# Войс (15m 4.6)", accent, btn -> stagePreset("mute {target} 15m 4.6")));

                // Колонка 3: Подтверждение выбранного тега
                if (!pendingActionTemplate.isEmpty()) {
                    this.addRenderableWidget(new SystemButton(c3X + 8, cardTop + 72, rightCardW - 16, 19, "§a✔ Выдать наказание", 0xFF10B981, btn -> {
                        String cmd = getResolvedPendingCommand();
                        pendingActionTemplate = "";
                        sendCommand(cmd);
                        rebuildAll();
                    }));
                    this.addRenderableWidget(new SystemButton(c3X + 8, cardTop + 95, rightCardW - 16, 17, "§c✕ Отмена", 0xFFEF4444, btn -> {
                        pendingActionTemplate = "";
                        rebuildAll();
                    }));
                }
            } else if (activeTab == 2) {
                // Колонка 1: HUD переключатели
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

                // Колонка 2: Мир и FPS Boost
                String[] wNames = {"Сервер", "Ясно", "Дождь", "Гроза", "Снег"};
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 24, cardW - 12, 18, "§f☁ Погода: " + wNames[customWeather], accent, btn -> {
                    customWeather = (customWeather + 1) % 5; saveConfig(); rebuildAll();
                }));
                String[] tNames = {"Сервер", "День", "Закат", "Ночь"};
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 45, cardW - 12, 18, "§f☀ Время: " + tNames[customTime], accent, btn -> {
                    customTime = (customTime + 1) % 4; saveConfig(); rebuildAll();
                }));
                this.addRenderableWidget(new SwitchRowButton(c2X + 6, cardTop + 66, cardW - 12, 18, "FPS Boost", fpsBoost, 0xFF10B981, btn -> {
                    applyFpsBoost(Minecraft.getInstance(), !fpsBoost); saveConfig(); rebuildAll();
                }));

                // Колонка 3: Выбор акцентного цвета (ColorSwatchButton)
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
            g.fill(0, 0, this.width, this.height, 0x88050508);
            int w = 456, h = 236;
            int left = (this.width - w) / 2;
            int top = (this.height - h) / 2;
            int p1 = getAnimatedPulseColor(0.0f);
            int p2 = getAnimatedPulseColor(1.5f);

            // Главное окно и верхняя шапка
            drawCleanBox(g, left, top, w, h, 0xF50B0B0F, 0xFF1F1F28);
            g.fillGradient(left + 1, top + 1, left + w - 1, top + 3, p1, p2);
            drawCustomHead(g, left + 10, top + 8, 16);
            g.drawString(this.font, Component.literal("§f§l" + MOD_TITLE + " §8| §7Цель: §f" + targetName), left + 32, top + 12, -1, false);

            // Боковая панель
            drawCleanBox(g, left + 4, top + 34, 80, h - 40, 0xFF0E0E14, 0xFF1A1A22);

            int c1X = left + 92, c2X = left + 206, c3X = left + 320;
            int cardW = 108, rightCardW = 126, cardTop = top + 34, cardH = h - 40;

            drawCleanBox(g, c1X, cardTop, cardW, cardH, 0xFF0E0E14, 0xFF1A1A22);
            drawCleanBox(g, c2X, cardTop, cardW, cardH, 0xFF0E0E14, 0xFF1A1A22);
            drawCleanBox(g, c3X, cardTop, rightCardW, cardH, 0xFF0E0E14, 0xFF1A1A22);

            if (activeTab == 0) {
                g.drawString(this.font, Component.literal("§fИгроки (" + getFilteredPlayerInfos().size() + ")"), c1X + 6, cardTop + 6, -1, false);
                g.drawString(this.font, Component.literal("§fДействия"), c2X + 6, cardTop + 6, -1, false);
                g.drawString(this.font, Component.literal("§fИнфо / Лог"), c3X + 8, cardTop + 6, -1, false);

                g.drawString(this.font, Component.literal("§7Ник: §f" + targetName), c3X + 8, cardTop + 24, -1, false);
                if (!pendingActionTemplate.isEmpty()) {
                    g.drawString(this.font, Component.literal("§eПредпросмотр:"), c3X + 8, cardTop + 44, -1, false);
                    String prev = "/" + getResolvedPendingCommand();
                    g.drawString(this.font, Component.literal("§f" + (prev.length() > 19 ? prev.substring(0, 18) + ".." : prev)), c3X + 8, cardTop + 56, -1, false);
                }
                if (!lastReportLog.isEmpty()) {
                    g.drawString(this.font, Component.literal("§aПоследний лог:"), c3X + 8, cardTop + 80, -1, false);
                    String shortLog = lastReportLog.length() > 19 ? lastReportLog.substring(0, 18) + ".." : lastReportLog;
                    g.drawString(this.font, Component.literal("§7" + shortLog), c3X + 8, cardTop + 92, -1, false);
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
            } else {
                g.drawString(this.font, Component.literal("§fЭлементы HUD"), c1X + 6, cardTop + 6, -1, false);
                g.drawString(this.font, Component.literal("§fМир и FPS"), c2X + 6, cardTop + 6, -1, false);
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
    public static class SidebarTabButton extends Button {
        private final boolean active;

        public SidebarTabButton(int x, int y, int w, int h, String text, boolean active, Consumer<Button> onPress) {
            super(x, y, w, h, Component.literal(text), onPress::accept, DEFAULT_NARRATION);
            this.active = active;
        }

        @Override
        protected void renderContents(GuiGraphics g, int mx, int my, float delta) {
            int accent = getPulseColor1();
            int bg = active ? 0xFF1A1A24 : (this.isHovered() ? 0xFF14141C : 0x00000000);
            if (bg != 0) g.fill(getX(), getY(), getX() + width, getY() + height, bg);
            if (active) g.fill(getX(), getY() + 2, getX() + 2, getY() + height - 2, accent);
            g.drawString(Minecraft.getInstance().font, getMessage(), getX() + 6, getY() + (height - 8) / 2, active ? 0xFFFFFFFF : 0xFF9999AA, false);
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
            int bg = selected ? ((0x44 << 24) | (accent & 0x00FFFFFF)) : (this.isHovered() ? 0xFF181822 : 0xFF12121A);
            drawCleanBox(g, getX(), getY(), width, height, bg, selected ? accent : 0xFF1E1E28);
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
            int bg = this.isHovered() ? 0xFF1E1E2A : 0xFF14141D;
            int border = this.isHovered() ? accentColor : 0xFF22222E;
            drawCleanBox(g, getX(), getY(), width, height, bg, border);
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
            drawCleanBox(g, getX(), getY(), width, height, this.isHovered() ? 0xFF1C1C26 : 0xFF13131B, 0xFF20202C);
            g.drawString(Minecraft.getInstance().font, getMessage(), getX() + 6, getY() + (height - 8) / 2, 0xFFDDDDDD, false);

            int pillW = 20, pillH = 10;
            int px = getX() + width - pillW - 5;
            int py = getY() + (height - pillH) / 2;
            g.fill(px, py, px + pillW, py + pillH, enabledState ? accentColor : 0xFF2A2A35);
            int knobX = enabledState ? (px + pillW - 8) : (px + 2);
            g.fill(knobX, py + 2, knobX + 6, py + pillH - 2, enabledState && (accentColor & 0x00FFFFFF) == 0x00FFFFFF ? 0xFF0B0B10 : 0xFFFFFFFF);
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
            drawCleanBox(g, getX(), getY(), width, height, color, selected ? 0xFFFFFFFF : (this.isHovered() ? 0xFFAAAAAA : 0xFF1F1F28));
            if (selected) {
                g.renderOutline(getX() - 1, getY() - 1, width + 2, height + 2, 0xFFFFFFFF);
            }
        }
    }
}
