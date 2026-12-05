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
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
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
    private static KeyMapping zoomKey;

    // ====== Настройки HUD ======
    public static boolean showHud = true;
    public static boolean showKeystrokes = true;
    public static boolean showTargetHud = true;
    public static boolean transparentMode = false;
    
    public static int customTime = 0; // 0=Сервер, 1=День, 2=Закат, 3=Ночь

    public static int hudX = 6, hudY = 6, hudW = 190, hudH = 18;
    public static int ksX = 6, ksY = 30;
    public static int thX = 6, thY = 92;

    // ====== Pulse Visuals (Основа) ======
    public static boolean pulseCrosshair = true;
    public static boolean pulseHitbox = false;
    public static boolean pulseTargetEsp = true;
    public static boolean pulseItemHighlighter = true;
    public static boolean pulseAutoEat = false;
    public static boolean pulseZoom = false;
    public static boolean pulseJumpCircle = false;

    public static int pulseCrosshairColor = 0xFFFFFFFF;
    public static int pulseHitboxColor = 0xFFEF4444;
    public static int pulseTargetEspColor = 0xFF38BDF8;
    public static int pulseJumpCircleColor = 0x80FFFFFF;

    // ====== Темы и Градиенты ======
    public static int themeIndex = 0;
    public static int gradientIndex = -1; // -1 = Обычный цвет
    public static final int[] ACCENT_PALETTE = {
            0xFFFFFFFF, 0xFF38BDF8, 0xFF8B5CF6, 0xFFF43F5E,
            0xFF10B981, 0xFFF59E0B, 0xFFEF4444
    };
    public static final int[][] GRADIENTS = {
            {0xFF8B5CF6, 0xFF38BDF8}, // Фиолетовый -> Голубой
            {0xFFF43F5E, 0xFFF59E0B}, // Розовый -> Оранжевый
            {0xFF10B981, 0xFF38BDF8}, // Зеленый -> Голубой
            {0xFFEF4444, 0xFF8B5CF6}, // Красный -> Фиолетовый
            {0xFFFFFFFF, 0xFFAAAAAA}, // Белый -> Серый
            {0xFF3B82F6, 0xFF8B5CF6}, // Синий -> Фиолетовый
            {0xFFF59E0B, 0xFFF43F5E}, // Желтый -> Розовый
            {0xFF00FFFF, 0xFF0000FF}  // Аква -> Синий
    };

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    // ====== Внутренние стейты ======
    private static int draggingWidget = 0;
    private static double dragOffsetX = 0, dragOffsetY = 0;
    private static final List<Long> leftClicks = new ArrayList<>();
    private static final List<Long> rightClicks = new ArrayList<>();
    private static boolean prevLmbDown = false, prevRmbDown = false;
    private static int ssAutoMsgTicks = -1;

    // AFK & Движение
    private static final Map<UUID, Vec3> lastPositions = new HashMap<>();
    private static final Map<UUID, Long> lastMoveTime = new HashMap<>();
    
    // Журнал мутов
    public static String lastMuteCmd = "";
    public record MuteLogEntry(String time, String target, String cmd) {}
    public static final List<MuteLogEntry> MUTE_HISTORY = new ArrayList<>();

    // Jump Circle
    private static boolean prevJumping = false;
    private static final List<Vec3> jumpCircles = new ArrayList<>();
    private static final List<Long> jumpCircleTimes = new ArrayList<>();

    // Скины (кастомная голова)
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

    // ====== Инициализация ======
    @Override
    public void onInitialize() {
        if (FabricLoader.getInstance().getEnvironmentType() != EnvType.CLIENT) return;

        loadConfig();
        
        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.toplokudlc.open_menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, KeyMapping.Category.MISC
        ));
        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.toplokudlc.zoom", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, KeyMapping.Category.MISC
        ));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.level == null) return;

            while (openMenuKey.consumeClick()) {
                String preTarget = (mc.crosshairPickEntity instanceof Player p) ? p.getGameProfile().name() : mc.player.getGameProfile().name();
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
                long ticks = switch (customTime) { case 1 -> 1000L; case 2 -> 13000L; default -> 18000L; };
                data.setDayTime(ticks);
            }

            if (zoomKey.isDown() && pulseZoom) {
                mc.options.fov().set(30);
            } else if (pulseZoom && mc.options.fov().get() == 30) {
                mc.options.fov().set(70);
            }

            boolean jumpingNow = mc.options.keyJump.isDown();
            if (jumpingNow && !prevJumping && pulseJumpCircle && mc.player.onGround()) {
                jumpCircles.add(mc.player.position());
                jumpCircleTimes.add(System.currentTimeMillis());
            }
            prevJumping = jumpingNow;
            long now = System.currentTimeMillis();
            for (int i = jumpCircles.size() - 1; i >= 0; i--) {
                if (now - jumpCircleTimes.get(i) > 800) {
                    jumpCircles.remove(i);
                    jumpCircleTimes.remove(i);
                }
            }

            if (pulseAutoEat && mc.player.getFoodData().getFoodLevel() < 18) {
                if (mc.player.getMainHandItem().has(DataComponents.FOOD)) {
                    mc.options.keyUse.setDown(true);
                } else {
                    for (int i = 0; i < 9; i++) {
                        if (mc.player.getInventory().getItem(i).has(DataComponents.FOOD)) {
                            mc.player.getInventory().setSelectedSlot(i);
                            mc.options.keyUse.setDown(true);
                            break;
                        }
                    }
                }
            } else if (pulseAutoEat) {
                mc.options.keyUse.setDown(false);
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
                    if (draggingWidget != 0) { draggingWidget = 0; saveConfig(); }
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

    // ====== Утилиты и Рендер ======
    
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
        String tab = info.getTabListDisplayName() != null ? info.getTabListDisplayName().getString().toLowerCase(Locale.ROOT) : "";
        return tab.contains("helper") || tab.contains("moder") || tab.contains("staff") || tab.contains("admin")
                || tab.contains("кп") || tab.contains("модер") || tab.contains("хелпер") || tab.contains("куратор");
    }

    public static boolean isPlayerAfk(UUID uuid) {
        Long last = lastMoveTime.get(uuid);
        return last != null && (System.currentTimeMillis() - last) > 60_000L;
    }

    public static int getPulseColor1() {
        if (gradientIndex >= 0 && gradientIndex < GRADIENTS.length) return GRADIENTS[gradientIndex][0];
        return ACCENT_PALETTE[Math.max(0, Math.min(ACCENT_PALETTE.length - 1, themeIndex))];
    }

    public static int getPulseColor2() {
        if (gradientIndex >= 0 && gradientIndex < GRADIENTS.length) return GRADIENTS[gradientIndex][1];
        return switch (themeIndex) {
            case 0 -> 0xFFB8E2FF; case 1 -> 0xFF818CF8; case 2 -> 0xFF38BDF8;
            case 3 -> 0xFFFB923C; case 4 -> 0xFF34D399; case 5 -> 0xFFFDE047;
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

    // ====== Система рендера HUD ======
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

        if (pulseCrosshair) drawPulseCrosshair(graphics, mc);
        if (pulseHitbox) drawPulseHitbox(graphics, mc);
        if (pulseTargetEsp) drawPulseTargetEsp(graphics, mc);
        if (pulseItemHighlighter) drawPulseItemHighlighter(graphics, mc);
        if (pulseJumpCircle) drawPulseJumpCircle(graphics, mc);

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

            int lCps = getLeftCps(), rCps = getRightCps();
            drawModernKey(graphics, mc, ksX, ksY + 38, 31, 19, "LMB", lCps + " CPS", lmbNow, pulseAlt, hudBg);
            drawModernKey(graphics, mc, ksX + 33, ksY + 38, 31, 19, "RMB", rCps + " CPS", rmbNow, pulseAlt, hudBg);
        }

        if (showTargetHud) {
            Player target = null;
            if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof Player p) target = p;
            else if (inChat) target = mc.player;

            if (target != null) {
                int w = 124, h = 32;
                drawCleanBox(graphics, thX, thY, w, h, hudBg, inChat ? 0xFFFFFFFF : 0xFF1F1F28);

                if (mc.getConnection() != null) {
                    PlayerInfo info = mc.getConnection().getPlayerInfo(target.getUUID());
                    if (info != null) PlayerFaceRenderer.draw(graphics, info.getSkin(), thX + 5, thY + 5, 22);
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
                if (filledW > 0) graphics.fillGradient(thX + 31, thY + 25, thX + 31 + filledW, thY + 28, pulseMain, pulseAlt);
            }
        }
    }

    private static void drawModernKey(GuiGraphics g, Minecraft mc, int x, int y, int w, int h, String label, String subLabel, boolean pressed, int accent, int baseBg) {
        int bg = pressed ? ((0xD0 << 24) | (accent & 0x00FFFFFF)) : baseBg;
        int border = pressed ? 0xFFFFFFFF : 0xFF1F1F28;
        int textColor = (pressed && (accent & 0x00FFFFFF) == 0x00FFFFFF) ? 0xFF0B0B10 : 0xFFFFFFFF;
        drawCleanBox(g, x, y, w, h, bg, border);
        if (pressed) g.fill(x + 2, y + h - 2, x + w - 2, y + h - 1, 0xFFFFFFFF);

        if (subLabel == null) {
            g.drawString(mc.font, Component.literal(label), x + (w - mc.font.width(label)) / 2, y + (h - 8) / 2, textColor, false);
        } else {
            g.drawString(mc.font, Component.literal(label), x + (w - mc.font.width(label)) / 2, y + 2, textColor, false);
            g.pose().pushMatrix();
            g.pose().translate(x + w / 2.0f, y + 11.5f);
            g.pose().scale(0.68f, 0.68f);
            int subW = mc.font.width(subLabel);
            g.drawString(mc.font, Component.literal(subLabel), -subW / 2, 0, pressed ? textColor : 0xFF9999AA, false);
            g.pose().popMatrix();
        }
    }

    // ====== Pulse Visuals Логика ======
    
    private static int[] projectToScreen(Vec3 world, Minecraft mc) {
        if (mc.player == null) return null;
        Vec3 camPos = mc.player.getEyePosition();
        float pitch = mc.player.getViewXRot(1.0f);
        float yaw = mc.player.getViewYRot(1.0f);
        Vec3 relative = world.subtract(camPos);

        double dx = relative.x * Math.cos(Math.toRadians(yaw)) - relative.z * Math.sin(Math.toRadians(yaw));
        double dz = relative.x * Math.sin(Math.toRadians(yaw)) + relative.z * Math.cos(Math.toRadians(yaw));
        double dy = relative.y * Math.cos(Math.toRadians(pitch)) - dz * Math.sin(Math.toRadians(pitch));
        dz = relative.y * Math.sin(Math.toRadians(pitch)) + dz * Math.cos(Math.toRadians(pitch));

        if (dz <= 0.1) return null; 

        double fov = mc.options.fov().get();
        double scale = mc.getWindow().getGuiScaledHeight() / (2.0 * Math.tan(Math.toRadians(fov / 2.0)));
        
        int screenX = (int) (mc.getWindow().getGuiScaledWidth() / 2.0 + (dx * scale) / dz);
        int screenY = (int) (mc.getWindow().getGuiScaledHeight() / 2.0 - (dy * scale) / dz);
        return new int[]{screenX, screenY};
    }

    private static void drawPulseCrosshair(GuiGraphics g, Minecraft mc) {
        int cx = mc.getWindow().getGuiScaledWidth() / 2;
        int cy = mc.getWindow().getGuiScaledHeight() / 2;
        int color = pulseCrosshairColor;
        int gap = 2, len = 4;

        g.fill(cx - gap - len, cy, cx - gap, cy + 1, color);
        g.fill(cx + gap, cy, cx + gap + len, cy + 1, color);
        g.fill(cx, cy - gap - len, cx + 1, cy - gap, color);
        g.fill(cx, cy + gap, cx + 1, cy + gap + len, color);
        g.fill(cx, cy, cx + 1, cy + 1, color);
    }

    private static void drawPulseHitbox(GuiGraphics g, Minecraft mc) {
        if (mc.level == null || mc.player == null) return;
        for (Player p : mc.level.players()) {
            if (p == mc.player || p.isSpectator()) continue;
            int[] pos = projectToScreen(p.position().add(0, p.getBbHeight() / 2f, 0), mc);
            if (pos != null) {
                int w = 16, h = 30;
                g.renderOutline(pos[0] - w / 2, pos[1] - h / 2, w, h, pulseHitboxColor);
            }
        }
    }

    private static void drawPulseTargetEsp(GuiGraphics g, Minecraft mc) {
        if (!(mc.hitResult instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Player target)) return;
        int[] pos = projectToScreen(target.position().add(0, target.getBbHeight() / 2f, 0), mc);
        if (pos != null) {
            int radius = 14 + (int) (Math.sin(System.currentTimeMillis() / 200.0) * 2);
            g.fill(pos[0] - radius, pos[1] - 1, pos[0] + radius, pos[1] + 1, pulseTargetEspColor);
            g.fill(pos[0] - 1, pos[1] - radius, pos[0] + 1, pos[1] + radius, pulseTargetEspColor);
            g.renderOutline(pos[0] - radius - 2, pos[1] - radius - 2, radius * 2 + 4, radius * 2 + 4, pulseTargetEspColor);
        }
    }

    private static void drawPulseItemHighlighter(GuiGraphics g, Minecraft mc) {
        if (mc.level == null) return;
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof ItemEntity item)) continue;
            int[] pos = projectToScreen(item.position(), mc);
            if (pos != null) {
                g.fill(pos[0] - 3, pos[1] - 3, pos[0] + 3, pos[1] + 3, 0x88FFFF00);
                g.renderOutline(pos[0] - 4, pos[1] - 4, 8, 8, 0xFFFFFF00);
            }
        }
    }

    private static void drawPulseJumpCircle(GuiGraphics g, Minecraft mc) {
        long now = System.currentTimeMillis();
        for (int i = 0; i < jumpCircles.size(); i++) {
            Vec3 pos = jumpCircles.get(i);
            long time = jumpCircleTimes.get(i);
            int[] screen = projectToScreen(pos, mc);
            if (screen == null) continue;

            float progress = (now - time) / 800f;
            int alpha = (int) ((1f - progress) * 0x80);
            if (alpha <= 0) continue;
            
            int radius = (int) (progress * 40);
            int color = (alpha << 24) | (pulseJumpCircleColor & 0x00FFFFFF);
            g.renderOutline(screen[0] - radius, screen[1] - radius, radius * 2, radius * 2, color);
        }
    }

    // ====== Конфиг ======
    private static Path getConfigPath() { return FabricLoader.getInstance().getConfigDir().resolve("toplokudlc.properties"); }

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
                gradientIndex = Integer.parseInt(props.getProperty("gradientIndex", "-1"));
                showHud = Boolean.parseBoolean(props.getProperty("showHud", "true"));
                showKeystrokes = Boolean.parseBoolean(props.getProperty("showKeystrokes", "true"));
                showTargetHud = Boolean.parseBoolean(props.getProperty("showTargetHud", "true"));
                transparentMode = Boolean.parseBoolean(props.getProperty("transparentMode", "false"));
                customTime = Integer.parseInt(props.getProperty("customTime", "0"));

                pulseCrosshair = Boolean.parseBoolean(props.getProperty("pulseCrosshair", "true"));
                pulseHitbox = Boolean.parseBoolean(props.getProperty("pulseHitbox", "false"));
                pulseTargetEsp = Boolean.parseBoolean(props.getProperty("pulseTargetEsp", "true"));
                pulseItemHighlighter = Boolean.parseBoolean(props.getProperty("pulseItemHighlighter", "true"));
                pulseAutoEat = Boolean.parseBoolean(props.getProperty("pulseAutoEat", "false"));
                pulseZoom = Boolean.parseBoolean(props.getProperty("pulseZoom", "false"));
                pulseJumpCircle = Boolean.parseBoolean(props.getProperty("pulseJumpCircle", "false"));
            }
        } catch (Exception ignored) {}
    }

    public static void saveConfig() {
        try {
            Properties props = new Properties();
            props.setProperty("hudX", String.valueOf(hudX)); props.setProperty("hudY", String.valueOf(hudY));
            props.setProperty("ksX", String.valueOf(ksX)); props.setProperty("ksY", String.valueOf(ksY));
            props.setProperty("thX", String.valueOf(thX)); props.setProperty("thY", String.valueOf(thY));
            props.setProperty("themeIndex", String.valueOf(themeIndex));
            props.setProperty("gradientIndex", String.valueOf(gradientIndex));
            props.setProperty("showHud", String.valueOf(showHud));
            props.setProperty("showKeystrokes", String.valueOf(showKeystrokes));
            props.setProperty("showTargetHud", String.valueOf(showTargetHud));
            props.setProperty("transparentMode", String.valueOf(transparentMode));
            props.setProperty("customTime", String.valueOf(customTime));

            props.setProperty("pulseCrosshair", String.valueOf(pulseCrosshair));
            props.setProperty("pulseHitbox", String.valueOf(pulseHitbox));
            props.setProperty("pulseTargetEsp", String.valueOf(pulseTargetEsp));
            props.setProperty("pulseItemHighlighter", String.valueOf(pulseItemHighlighter));
            props.setProperty("pulseAutoEat", String.valueOf(pulseAutoEat));
            props.setProperty("pulseZoom", String.valueOf(pulseZoom));
            props.setProperty("pulseJumpCircle", String.valueOf(pulseJumpCircle));
            props.store(Files.newOutputStream(getConfigPath()), MOD_TITLE);
        } catch (Exception ignored) {}
    }

    // ====== Отрисовка UI ======

    public static void drawCleanBox(GuiGraphics g, int x, int y, int w, int h, int bg, int border) {
        g.fill(x + 1, y, x + w - 1, y + h, bg);
        g.fill(x, y + 1, x + 1, y + h - 1, bg);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, bg);
        g.fill(x + 1, y, x + w - 1, y + 1, border);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, border);
        g.fill(x, y + 1, x + 1, y + h - 1, border);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, border);
    }

    private static void drawRoundedCard(GuiGraphics g, int x, int y, int w, int h, int bg, int border) {
        g.fill(x + 4, y, x + w - 4, y + h, bg);
        g.fill(x, y + 4, x + 4, y + h - 4, bg);
        g.fill(x + w - 4, y + 4, x + w, y + h - 4, bg);
        g.fill(x + 1, y + 1, x + 4, y + 4, bg);
        g.fill(x + w - 4, y + 1, x + w - 1, y + 4, bg);
        g.fill(x + 1, y + h - 4, x + 4, y + h - 1, bg);
        g.fill(x + w - 4, y + h - 4, x + w - 1, y + h - 1, bg);

        if (border != 0) {
            g.fill(x + 4, y, x + w - 4, y + 1, border);
            g.fill(x + 4, y + h - 1, x + w - 4, y + h, border);
            g.fill(x, y + 4, x + 1, y + h - 4, border);
            g.fill(x + w - 1, y + 4, x + w, y + h - 4, border);
        }
    }

    private static void drawSlider(GuiGraphics g, int x, int y, int w, float progress, int accent) {
        g.fill(x, y + 3, x + w, y + 5, 0xFF2A2A2A);
        int fillW = (int) (w * progress);
        g.fill(x, y + 3, x + fillW, y + 5, accent);
        g.fill(x + fillW - 3, y + 1, x + fillW + 3, y + 7, 0xFFFFFFFF);
    }

    // ====== Меню ======

    public static class ModActionScreen extends Screen {
        private String targetName, searchQuery = "";
        private int activeTab = 0, expandedGroup = 0, sortMode = 0;
        private boolean onlyStaff = false, copiedToast = false;
        private String pendingActionTemplate = "";
        private EditBox searchField;
        private int scrollOffset = 0;

        public ModActionScreen(String initialTarget) {
            super(Component.literal(MOD_TITLE));
            this.targetName = (initialTarget == null || initialTarget.isEmpty()) ? "Player" : initialTarget;
        }

        @Override
        protected void init() { rebuildAll(); }

        // Отключаем стандартный размытый/серый фон Minecraft
        @Override
        public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
        }

        private void rebuildAll() {
            this.clearWidgets();
            int w = 520, h = 300;
            int left = (this.width - w) / 2, top = (this.height - h) / 2;

            searchField = new EditBox(this.font, left + 180, top + 12, 150, 14, Component.literal(""));
            searchField.setValue(searchQuery);
            searchField.setHint(Component.literal("§8Search..."));
            searchField.setBordered(false);
            searchField.setTextColor(0xFFFFFF);
            searchField.setResponder(q -> { this.searchQuery = q; this.scrollOffset = 0; rebuildAll(); });
            this.addRenderableWidget(searchField);

            rebuildWidgetsLayout(left, top);
        }

        private void stagePreset(String template) {
            this.pendingActionTemplate = template;
            this.copiedToast = false;
            rebuildAll();
        }

        private String getResolvedPendingCommand() { return pendingActionTemplate.replace("{target}", targetName); }

        private void sendCommand(String cmd) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.player.connection == null) return;
            mc.player.connection.sendCommand(cmd);
            String low = cmd.toLowerCase(Locale.ROOT).trim();
            if (low.startsWith("ss ")) ssAutoMsgTicks = 120;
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
            int accent = 0xFF8B5CF6;
            int sbX = left + 10, sbY = top + 40;

            this.addRenderableWidget(new SidebarTabButton(sbX, sbY, 110, 20, "⚔  Combat", activeTab == 0, btn -> { activeTab = 0; rebuildAll(); }));
            this.addRenderableWidget(new SidebarTabButton(sbX, sbY + 24, 110, 20, "👤  Player", activeTab == 1, btn -> { activeTab = 1; rebuildAll(); }));
            this.addRenderableWidget(new SidebarTabButton(sbX, sbY + 48, 110, 20, "📜  Mutes", activeTab == 2, btn -> { activeTab = 2; rebuildAll(); }));
            this.addRenderableWidget(new SidebarTabButton(sbX, sbY + 72, 110, 20, "✦  Render", activeTab == 3, btn -> { activeTab = 3; rebuildAll(); }));
            this.addRenderableWidget(new SidebarTabButton(sbX, sbY + 96, 110, 20, "⚙  Client", activeTab == 4, btn -> { activeTab = 4; rebuildAll(); }));

            int c1X = left + 135, c2X = left + 265, c3X = left + 395;
            int cardW = 120, cardTop = top + 40;

            if (activeTab == 0) {
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 30, cardW - 12, 18, "§f⚡ Проверка (/ss)", 0xFFEF4444, btn -> sendCommand("ss " + targetName)));
                boolean inSpec = isSelfInSpectator();
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 52, cardW - 12, 18, inSpec ? "§a🚪 Выйти" : "§f👁 Следить", inSpec ? 0xFF10B981 : accent, btn -> {
                    if (inSpec) sendCommand("gm 0"); else sendCommand("spec " + targetName);
                }));

                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 30, cardW - 12, 18, "§c3.1 Читы", 0xFFEF4444, btn -> stagePreset("ban {target} 30d 3.1")));
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 52, cardW - 12, 18, "§e3.6 Помеха", 0xFFF59E0B, btn -> stagePreset("warn {target} 1w 3.6")));
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 74, cardW - 12, 18, "§c3.2 IPBan", 0xFFEF4444, btn -> stagePreset("ipban {target} 60d 3.2")));

                if (!pendingActionTemplate.isEmpty()) {
                    this.addRenderableWidget(new SystemButton(c3X + 6, cardTop + 60, cardW - 12, 18, "§a✔ Подтвердить", 0xFF10B981, btn -> { sendCommand(getResolvedPendingCommand()); pendingActionTemplate = ""; }));
                    this.addRenderableWidget(new SystemButton(c3X + 6, cardTop + 82, cardW - 12, 18, "§c✕ Отмена", 0xFFEF4444, btn -> { pendingActionTemplate = ""; rebuildAll(); }));
                }

                List<PlayerInfo> players = getFilteredPlayerInfos();
                for (int i = 0; i < Math.min(5, players.size()); i++) {
                    PlayerInfo info = players.get(i + scrollOffset);
                    String pName = info.getProfile().name();
                    this.addRenderableWidget(new PlayerRowButton(c1X + 6, cardTop + 90 + i * 22, cardW - 12, 20, info, pName.equalsIgnoreCase(targetName), btn -> { this.targetName = pName; this.copiedToast = false; rebuildAll(); }));
                }
            } else if (activeTab == 1) {
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 30, cardW - 12, 18, "§f📋 Копировать Ник", accent, btn -> { Minecraft.getInstance().keyboardHandler.setClipboard(targetName); copiedToast = true; rebuildAll(); }));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 52, cardW - 12, 18, "§f/tp " + targetName, accent, btn -> sendCommand("tp " + targetName)));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 74, cardW - 12, 18, "§7/history " + targetName, accent, btn -> sendCommand("history " + targetName)));
            } else if (activeTab == 2) {
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 30, cardW - 12, 18, "§f4.4 Флуд", accent, btn -> stagePreset("mute {target} 15m 4.4")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 52, cardW - 12, 18, "§f4.2 Розжиг", accent, btn -> stagePreset("mute {target} 30m 4.2")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 74, cardW - 12, 18, "§f4.5 Оск. Адм", accent, btn -> stagePreset("mute {target} 30m 4.5")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 96, cardW - 12, 18, "§f4.6 Войс", accent, btn -> stagePreset("mute {target} 15m 4.6")));

                if (!pendingActionTemplate.isEmpty()) {
                    this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 60, cardW - 12, 18, "§a✔ Выдать", 0xFF10B981, btn -> { sendCommand(getResolvedPendingCommand()); pendingActionTemplate = ""; }));
                    this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 82, cardW - 12, 18, "§c✕ Отмена", 0xFFEF4444, btn -> { pendingActionTemplate = ""; rebuildAll(); }));
                } else {
                    this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 60, cardW - 12, 18, "§f📋 Коп. шаблон", accent, btn -> { Minecraft.getInstance().keyboardHandler.setClipboard("/mute " + targetName + " 30m 4.5"); copiedToast = true; rebuildAll(); }));
                }
                
                for (int i = 0; i < Math.min(5, MUTE_HISTORY.size()); i++) {
                    MuteLogEntry entry = MUTE_HISTORY.get(i);
                    this.addRenderableWidget(new SystemButton(c3X + 6, cardTop + 30 + i * 22, cardW - 12, 20, "§7[" + entry.time() + "] §f" + entry.target(), accent, btn -> {
                        Minecraft.getInstance().keyboardHandler.setClipboard(entry.cmd()); copiedToast = true; rebuildAll();
                    }));
                }
            } else if (activeTab == 3) {
                this.addRenderableWidget(new SwitchRowButton(c1X + 6, cardTop + 30, cardW - 12, 18, "Watermark", showHud, accent, btn -> { showHud = !showHud; saveConfig(); rebuildAll(); }));
                this.addRenderableWidget(new SwitchRowButton(c1X + 6, cardTop + 52, cardW - 12, 18, "Keystrokes", showKeystrokes, accent, btn -> { showKeystrokes = !showKeystrokes; saveConfig(); rebuildAll(); }));
                this.addRenderableWidget(new SwitchRowButton(c1X + 6, cardTop + 74, cardW - 12, 18, "TargetHUD", showTargetHud, accent, btn -> { showTargetHud = !showTargetHud; saveConfig(); rebuildAll(); }));
                this.addRenderableWidget(new SwitchRowButton(c1X + 6, cardTop + 96, cardW - 12, 18, "Прозрачность", transparentMode, accent, btn -> { transparentMode = !transparentMode; saveConfig(); rebuildAll(); }));

                String[] tNames = {"Сервер", "День", "Закат", "Ночь"};
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 30, cardW - 12, 18, "§f☀ Время: " + tNames[customTime], accent, btn -> { customTime = (customTime + 1) % 4; saveConfig(); rebuildAll(); }));

                for (int i = 0; i < ACCENT_PALETTE.length; i++) {
                    final int idx = i;
                    int sx = c2X + 6 + (i % 4) * 28, sy = cardTop + 60 + (i / 4) * 22;
                    this.addRenderableWidget(new ColorSwatchButton(sx, sy, 24, 18, ACCENT_PALETTE[i], gradientIndex == -1 && themeIndex == i, btn -> { themeIndex = idx; gradientIndex = -1; saveConfig(); rebuildAll(); }));
                }

                for (int i = 0; i < GRADIENTS.length; i++) {
                    final int idx = i;
                    int sx = c3X + 6 + (i % 2) * 58, sy = cardTop + 30 + (i / 2) * 22;
                    this.addRenderableWidget(new GradientSwatchButton(sx, sy, 54, 18, GRADIENTS[i][0], GRADIENTS[i][1], gradientIndex == i, btn -> { gradientIndex = idx; saveConfig(); rebuildAll(); }));
                }
            } else if (activeTab == 4) {
                this.addRenderableWidget(new SwitchRowButton(c1X + 6, cardTop + 30, cardW - 12, 18, "Custom Crosshair", pulseCrosshair, accent, btn -> { pulseCrosshair = !pulseCrosshair; saveConfig(); rebuildAll(); }));
                this.addRenderableWidget(new SwitchRowButton(c1X + 6, cardTop + 52, cardW - 12, 18, "Player Hitbox", pulseHitbox, accent, btn -> { pulseHitbox = !pulseHitbox; saveConfig(); rebuildAll(); }));
                this.addRenderableWidget(new SwitchRowButton(c1X + 6, cardTop + 74, cardW - 12, 18, "Target ESP", pulseTargetEsp, accent, btn -> { pulseTargetEsp = !pulseTargetEsp; saveConfig(); rebuildAll(); }));
                this.addRenderableWidget(new SwitchRowButton(c1X + 6, cardTop + 96, cardW - 12, 18, "Item Highlighter", pulseItemHighlighter, accent, btn -> { pulseItemHighlighter = !pulseItemHighlighter; saveConfig(); rebuildAll(); }));

                this.addRenderableWidget(new SwitchRowButton(c2X + 6, cardTop + 30, cardW - 12, 18, "Auto Eat", pulseAutoEat, accent, btn -> { pulseAutoEat = !pulseAutoEat; saveConfig(); rebuildAll(); }));
                this.addRenderableWidget(new SwitchRowButton(c2X + 6, cardTop + 52, cardW - 12, 18, "Zoom (C)", pulseZoom, accent, btn -> { pulseZoom = !pulseZoom; saveConfig(); rebuildAll(); }));
                this.addRenderableWidget(new SwitchRowButton(c2X + 6, cardTop + 74, cardW - 12, 18, "Jump Circle", pulseJumpCircle, accent, btn -> { pulseJumpCircle = !pulseJumpCircle; saveConfig(); rebuildAll(); }));
            }
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            // 1. Сначала рисуем наш темный фон (перекрывает игру)
            g.fill(0, 0, this.width, this.height, 0xCC050508);
            
            int w = 520, h = 300;
            int left = (this.width - w) / 2, top = (this.height - h) / 2;
            int p1 = 0xFF8B5CF6;

            // 2. Рисуем кастомные панели и текст
            drawRoundedCard(g, left, top, w, h, 0xFF141414, 0xFF2A2A2A);
            g.fill(left + 4, top + 4, left + w - 4, top + 32, 0xFF181818);
            g.drawString(this.font, "§7System", left + 16, top + 14, 0xFFFFFF, false);
            g.drawString(this.font, "★  📌  ⚙", left + w - 60, top + 14, 0x888888, false);

            g.fill(left + 4, top + 32, left + 125, top + h - 4, 0xFF161616);
            g.drawString(this.font, "§8Client Categories", left + 14, top + 40, 0x888888, false);

            int c1X = left + 135, c2X = left + 265, c3X = left + 395;
            int cardTop = top + 40, cardH = h - 50;

            drawRoundedCard(g, c1X, cardTop, 120, cardH, 0xFF1A1A1A, 0xFF222222);
            drawRoundedCard(g, c2X, cardTop, 120, cardH, 0xFF1A1A1A, 0xFF222222);
            drawRoundedCard(g, c3X, cardTop, 120, cardH, 0xFF1A1A1A, 0xFF222222);

            if (activeTab == 0) {
                g.drawString(this.font, "§fCombat", c1X + 6, cardTop + 8, 0xFFFFFF, false);
                g.drawString(this.font, "§fTarget", c2X + 6, cardTop + 8, 0xFFFFFF, false);
                g.drawString(this.font, "§fElements", c3X + 6, cardTop + 8, 0xFFFFFF, false);
                g.drawString(this.font, "§7Дальность", c1X + 6, cardTop + 74, 0xAAAAAA, false);
                g.drawString(this.font, "§f3.0", c1X + 90, cardTop + 74, 0xFFFFFF, false);
                drawSlider(g, c1X + 6, cardTop + 84, 108, 0.6f, p1);
            } else if (activeTab == 1) {
                g.drawString(this.font, "§fPlayer Info", c1X + 6, cardTop + 8, 0xFFFFFF, false);
                g.drawString(this.font, "§fTarget: " + targetName, c1X + 6, cardTop + 20, 0xAAAAAA, false);
            } else if (activeTab == 2) {
                g.drawString(this.font, "§fMute Presets", c1X + 6, cardTop + 8, 0xFFFFFF, false);
                g.drawString(this.font, "§fAction", c2X + 6, cardTop + 8, 0xFFFFFF, false);
                g.drawString(this.font, "§fHistory", c3X + 6, cardTop + 8, 0xFFFFFF, false);
            } else if (activeTab == 3) {
                g.drawString(this.font, "§fHUD Settings", c1X + 6, cardTop + 8, 0xFFFFFF, false);
                g.drawString(this.font, "§fColors", c2X + 6, cardTop + 8, 0xFFFFFF, false);
                g.drawString(this.font, "§fGradients", c3X + 6, cardTop + 8, 0xFFFFFF, false);
            } else if (activeTab == 4) {
                g.drawString(this.font, "§fModules", c1X + 6, cardTop + 8, 0xFFFFFF, false);
                g.drawString(this.font, "§fUtility", c2X + 6, cardTop + 8, 0xFFFFFF, false);
            }

            // 3. Рисуем виджеты (кнопки) ПОВЕРХ панелей
            super.render(g, mx, my, delta);
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double hAmt, double vAmt) {
            if (activeTab == 0) {
                int maxScroll = Math.max(0, getFilteredPlayerInfos().size() - 5);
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
            list.sort(Comparator.comparing(info -> info.getProfile().name().toLowerCase(Locale.ROOT)));
            return list;
        }

        @Override
        public boolean isPauseScreen() { return false; }
    }

    // ====== Компоненты UI ======
    // ВАЖНО: Мы используем renderWidget вместо renderContents, чтобы отключить стандартные серые текстуры кнопок

    public static class SidebarTabButton extends Button {
        private final boolean active;
        public SidebarTabButton(int x, int y, int w, int h, String text, boolean active, Consumer<Button> onPress) {
            super(x, y, w, h, Component.literal(text), onPress::accept, DEFAULT_NARRATION);
            this.active = active;
        }
        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float delta) {
            if (active) drawRoundedCard(g, getX(), getY(), width, height, 0xFF2A2A2A, 0xFF8B5CF6);
            else if (this.isHovered()) drawRoundedCard(g, getX(), getY(), width, height, 0xFF1F1F1F, 0xFF333333);
            int color = active ? 0xFFFFFF : (this.isHovered() ? 0xDDDDDD : 0x888888);
            g.drawString(Minecraft.getInstance().font, getMessage(), getX() + 8, getY() + (height - 8) / 2, color, false);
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
        protected void renderWidget(GuiGraphics g, int mx, int my, float delta) {
            if (selected) drawRoundedCard(g, getX(), getY(), width, height, 0xFF2E2442, 0xFF8B5CF6);
            else if (this.isHovered()) drawRoundedCard(g, getX(), getY(), width, height, 0xFF222222, 0xFF333333);
            else drawRoundedCard(g, getX(), getY(), width, height, 0xFF1A1A1A, 0xFF1A1A1A);

            PlayerFaceRenderer.draw(g, info.getSkin(), getX() + 4, getY() + 3, 14);
            String name = info.getProfile().name();
            if (name.length() > 10) name = name.substring(0, 9) + "..";
            g.drawString(Minecraft.getInstance().font, "§f" + name, getX() + 22, getY() + 6, 0xFFFFFF, false);
        }
    }

    public static class SystemButton extends Button {
        private final int accentColor;
        public SystemButton(int x, int y, int w, int h, String text, int accentColor, Consumer<Button> onPress) {
            super(x, y, w, h, Component.literal(text), onPress::accept, DEFAULT_NARRATION);
            this.accentColor = accentColor;
        }
        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float delta) {
            int bg = this.isHovered() ? 0xFF262626 : 0xFF1A1A1A;
            int border = this.isHovered() ? accentColor : 0xFF262626;
            drawRoundedCard(g, getX(), getY(), width, height, bg, border);
            g.drawCenteredString(Minecraft.getInstance().font, getMessage(), getX() + width / 2, getY() + (height - 8) / 2, 0xFFFFFF);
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
        protected void renderWidget(GuiGraphics g, int mx, int my, float delta) {
            drawRoundedCard(g, getX(), getY(), width, height, this.isHovered() ? 0xFF222222 : 0xFF1A1A1A, 0xFF262626);
            g.drawString(Minecraft.getInstance().font, getMessage(), getX() + 8, getY() + (height - 8) / 2, 0xDDDDDD, false);

            int pillW = 20, pillH = 10;
            int px = getX() + width - pillW - 8;
            int py = getY() + (height - pillH) / 2;
            
            drawRoundedCard(g, px, py, pillW, pillH, enabledState ? accentColor : 0xFF333333, 0);
            int knobX = enabledState ? (px + pillW - 8) : (px + 2);
            g.fill(knobX, py + 2, knobX + 6, py + pillH - 2, 0xFFFFFFFF);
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
        protected void renderWidget(GuiGraphics g, int mx, int my, float delta) {
            drawRoundedCard(g, getX(), getY(), width, height, color, selected ? 0xFFFFFFFF : 0xFF262626);
            if (this.isHovered() && !selected) g.renderOutline(getX(), getY(), width, height, 0xFF888888);
        }
    }

    public static class GradientSwatchButton extends Button {
        private final int color1;
        private final int color2;
        private final boolean selected;

        public GradientSwatchButton(int x, int y, int w, int h, int color1, int color2, boolean selected, Consumer<Button> onPress) {
            super(x, y, w, h, Component.empty(), onPress::accept, DEFAULT_NARRATION);
            this.color1 = color1;
            this.color2 = color2;
            this.selected = selected;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float delta) {
            g.fillGradient(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, color1, color2);
            int border = selected ? 0xFFFFFFFF : (this.isHovered() ? 0xFFAAAAAA : 0xFF262626);
            drawCleanBox(g, getX(), getY(), width, height, 0x00000000, border);
            
            if (selected) g.renderOutline(getX() - 1, getY() - 1, width + 2, height + 2, 0xFFFFFFFF);
        }
    }
}
