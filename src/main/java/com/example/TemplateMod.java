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
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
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
    public static final String MOD_TITLE = "ToplokuDLC";
    private static KeyMapping openMenuKey;
    public static boolean showHud = true;
    public static boolean showKeystrokes = true;
    public static boolean showTargetHud = true;
    public static boolean transparentMode = false;
    public static int themeIndex = 0;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    public static int customWeather = 0;
    public static int customTime = 0;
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
            props.setProperty("transparentMode", String.valueOf(transparentMode));
            props.setProperty("customWeather", String.valueOf(customWeather));
            props.setProperty("customTime", String.valueOf(customTime));
            props.setProperty("fpsBoost", String.valueOf(fpsBoost));
            props.store(Files.newOutputStream(getConfigPath()), "ToplokuDLC System Config");
        } catch (Exception ignored) {
        }
    }

    public static void applyFpsBoost(Minecraft mc, boolean enable) {
        fpsBoost = enable;
        if (mc.options != null) {
            mc.options.particles().set(enable ? ParticleStatus.MINIMAL : ParticleStatus.ALL);
            mc.options.entityDistanceScaling().set(enable ? 0.65 : 1.0);
            mc.options.entityShadows().set(!enable);
        }
        saveConfig();
    }

    @Override
    public void onInitialize() {
        if (FabricLoader.getInstance().getEnvironmentType() != EnvType.CLIENT) return;
        loadConfig();

        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "Открыть меню " + MOD_TITLE,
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

                if (customWeather == 1) {
                    client.level.setRainLevel(0.0f);
                    client.level.setThunderLevel(0.0f);
                } else if (customWeather == 2) {
                    client.level.setRainLevel(1.0f);
                    client.level.setThunderLevel(0.0f);
                } else if (customWeather == 3) {
                    client.level.setRainLevel(1.0f);
                    client.level.setThunderLevel(1.0f);
                }

                if (customTime == 1) {
                    client.level.getLevelData().setDayTime(6000L);
                } else if (customTime == 2) {
                    client.level.getLevelData().setDayTime(12500L);
                } else if (customTime == 3) {
                    client.level.getLevelData().setDayTime(18000L);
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
                    if (showKeystrokes && mx >= ksX && mx <= ksX + 64 && my >= ksY && my <= ksY + 56) {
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
                        ksX = (int) Math.max(2.0, Math.min(scaledWidth - 66.0, click.x() - dragOffsetX));
                        ksY = (int) Math.max(2.0, Math.min(scaledHeight - 58.0, click.y() - dragOffsetY));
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
        private final long openTime;

        public ModActionScreen(String initialTarget) {
            super(Component.literal(MOD_TITLE));
            this.targetName = initialTarget;
            this.openTime = System.currentTimeMillis();
        }

        private String getResolvedPendingCommand() {
            if (pendingActionTemplate.isEmpty()) return "";
            return pendingActionTemplate.replace("{target}", targetName);
        }

        private boolean isSelfInSpectator() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.player.isSpectator()) return true;
            if (mc.getConnection() != null && mc.player != null) {
                PlayerInfo self = mc.getConnection().getPlayerInfo(mc.player.getUUID());
                if (self != null && self.getGameMode() == GameType.SPECTATOR) return true;
            }
            return false;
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
            int totalWidth = 452;
            int totalHeight = 236;
            int left = (this.width - totalWidth) / 2;
            int top = (this.height - totalHeight) / 2;

            int c1X = left + 92;
            int cardTop = top + 34;
            searchField = new EditBox(this.font, c1X + 6, cardTop + 21, 96, 14, Component.literal("Search"));
            searchField.setHint(Component.literal("§8Поиск игрока..."));
            searchField.setValue(searchQuery);
            searchField.setResponder(text -> {
                this.searchQuery = text;
                this.scrollOffset = 0;
                this.rebuildAll();
            });
            if (activeTab == 0) {
                this.addRenderableWidget(searchField);
            }
            rebuildWidgetsLayout(left, top);
        }

        private void rebuildAll() {
            int totalWidth = 452;
            int totalHeight = 236;
            int left = (this.width - totalWidth) / 2;
            int top = (this.height - totalHeight) / 2;
            this.clearWidgets();
            if (activeTab == 0) {
                this.addRenderableWidget(searchField);
            }
            rebuildWidgetsLayout(left, top);
        }

        private void stagePreset(String template) {
            this.pendingActionTemplate = template;
            this.rebuildAll();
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
            } else if (activeTab == 1) {
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 24, cardW - 12, 17, "§c# Читы (30d 3.1)", 0xFFEF4444, btn -> stagePreset("ban {target} 30d 3.1")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 44, cardW - 12, 17, "§c# Призн. (20d 3.1)", 0xFFEF4444, btn -> stagePreset("ban {target} 20d 3.1")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 64, cardW - 12, 17, "§c# Обход (60d 3.2)", 0xFFEF4444, btn -> stagePreset("ban {target} 60d 3.2")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 84, cardW - 12, 17, "§e# Помеха PvP (1w 3.6)", 0xFFF59E0B, btn -> stagePreset("warn {target} 1w 3.6")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 104, 46, 17, "§e# Кик 3.6", 0xFFF59E0B, btn -> stagePreset("kick {target} 3.6")));
                this.addRenderableWidget(new SystemButton(c1X + 55, cardTop + 104, 47, 17, "§c# 15m 3.6", 0xFFEF4444, btn -> stagePreset("ban {target} 15m 3.6")));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 124, 46, 17, "§e# Накр 1h", 0xFFF59E0B, btn -> stagePreset("ban {target} 1h 3.5")));
                this.addRenderableWidget(new SystemButton(c1X + 55, cardTop + 124, 47, 17, "§c# Моб 30d", 0xFFEF4444, btn -> stagePreset("ban {target} 30d 3.8")));

                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 24, 46, 17, "§f# Флуд", accent, btn -> stagePreset("mute {target} 15m 4.4")));
                this.addRenderableWidget(new SystemButton(c2X + 55, cardTop + 24, 47, 17, "§f# Оск", accent, btn -> stagePreset("mute {target} 30m 4.2")));
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 44, 46, 17, "§f# Реклама", accent, btn -> stagePreset("mute {target} 30m 4.1")));
                this.addRenderableWidget(new SystemButton(c2X + 55, cardTop + 44, 47, 17, "§f# Оск.Адм", accent, btn -> stagePreset("mute {target} 30m 4.5")));
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 64, cardW - 12, 17, "§f# Войс-чат (15m 4.6)", accent, btn -> stagePreset("mute {target} 15m 4.6")));

                boolean hasPending = !pendingActionTemplate.isEmpty();
                this.addRenderableWidget(new SystemButton(c2X + 6, cardTop + 145, 74, 20, hasPending ? "§a✔ Подтвердить" : "§8Выберите тег", hasPending ? 0xFF10B981 : 0xFF22222A, btn -> {
                    if (!pendingActionTemplate.isEmpty()) {
                        String cmd = getResolvedPendingCommand();
                        pendingActionTemplate = "";
                        sendCommand(cmd);
                    }
                }));
                this.addRenderableWidget(new SystemButton(c2X + 83, cardTop + 145, 19, 20, "§c✕", 0xFFEF4444, btn -> {
                    pendingActionTemplate = "";
                    rebuildAll();
                }));
            }
            else if (activeTab == 2) {
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 26, 46, 17, customWeather == 0 ? "§fСервер" : "§7Сервер", accent, btn -> {
                    customWeather = 0; saveConfig(); rebuildAll();
                }));
                this.addRenderableWidget(new SystemButton(c1X + 55, cardTop + 26, 47, 17, customWeather == 1 ? "§eЯсно" : "§7Ясно", accent, btn -> {
                    customWeather = 1; saveConfig(); rebuildAll();
                }));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 46, 46, 17, customWeather == 2 ? "§bДождь/Снег" : "§7Дождь", accent, btn -> {
                    customWeather = 2; saveConfig(); rebuildAll();
                }));
                this.addRenderableWidget(new SystemButton(c1X + 55, cardTop + 46, 47, 17, customWeather == 3 ? "§dГроза" : "§7Гроза", accent, btn -> {
                    customWeather = 3; saveConfig(); rebuildAll();
                }));

                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 86, 46, 17, customTime == 0 ? "§fСервер" : "§7Сервер", accent, btn -> {
                    customTime = 0; saveConfig(); rebuildAll();
                }));
                this.addRenderableWidget(new SystemButton(c1X + 55, cardTop + 86, 47, 17, customTime == 1 ? "§eДень" : "§7День", accent, btn -> {
                    customTime = 1; saveConfig(); rebuildAll();
                }));
                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 106, 46, 17, customTime == 2 ? "§6Закат" : "§7Закат", accent, btn -> {
                    customTime = 2; saveConfig(); rebuildAll();
                }));
                this.addRenderableWidget(new SystemButton(c1X + 55, cardTop + 106, 47, 17, customTime == 3 ? "§9Ночь" : "§7Ночь", accent, btn -> {
                    customTime = 3; saveConfig(); rebuildAll();
                }));

                this.addRenderableWidget(new SystemButton(c1X + 6, cardTop + 162, cardW - 12, 20, "§f↻ Сброс позиций", accent, btn -> {
                    hudX = 6; hudY = 6;
                    ksX = 6; ksY = 30;
                    thX = 6; thY = 92;
                    saveConfig();
                }));

                this.addRenderableWidget(new SwitchRowButton(c2X + 6, cardTop + 26, cardW - 12, 18, "FPS Boost", fpsBoost, btn -> {
                    applyFpsBoost(Minecraft.getInstance(), !fpsBoost);
                    rebuildAll();
                }));
                this.addRenderableWidget(new SwitchRowButton(c2X + 6, cardTop + 48, cardW - 12, 18, "Прозрачность", transparentMode, btn -> {
                    transparentMode = !transparentMode;
                    saveConfig();
                    rebuildAll();
                }));
            }

            this.addRenderableWidget(new SwitchRowButton(c3X + 6, cardTop + 26, rightCardW - 12, 18, "Watermark", showHud, btn -> {
                showHud = !showHud;
                saveConfig();
                rebuildAll();
            }));
            this.addRenderableWidget(new SwitchRowButton(c3X + 6, cardTop + 47, rightCardW - 12, 18, "Keystrokes", showKeystrokes, btn -> {
                showKeystrokes = !showKeystrokes;
                saveConfig();
                rebuildAll();
            }));
            this.addRenderableWidget(new SwitchRowButton(c3X + 6, cardTop + 68, rightCardW - 12, 18, "Target HUD", showTargetHud, btn -> {
                showTargetHud = !showTargetHud;
                saveConfig();
                rebuildAll();
            }));

            for (int i = 0; i < ACCENT_PALETTE.length; i++) {
                int idx = i;
                int swatchX = c3X + 10 + i * 15;
                this.addRenderableWidget(new ColorSwatchButton(swatchX, cardTop + 126, 12, 12, ACCENT_PALETTE[i], themeIndex == i, btn -> {
                    themeIndex = idx;
                    saveConfig();
                    rebuildAll();
                }));
            }

            String worldBtnText = activeTab == 2 ? "§f← Назад в Обзор" : "§f⚙ Мир и Оптимизация";
            this.addRenderableWidget(new SystemButton(c3X + 6, cardTop + 162, rightCardW - 12, 20, worldBtnText, accent, btn -> {
                activeTab = (activeTab == 2) ? 0 : 2;
                rebuildAll();
            }));
        }
        private void sendCommand(String commandWithoutSlash) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getConnection() != null) {
                mc.getConnection().sendCommand(commandWithoutSlash);
                if (!commandWithoutSlash.equals("spec") && !commandWithoutSlash.equals("gm 0") && !commandWithoutSlash.startsWith("tp ") && !commandWithoutSlash.startsWith("history ")) {
                    lastReportLog = "[" + LocalTime.now().format(TIME_FMT) + "] [" + MOD_TITLE + "] /" + commandWithoutSlash;
                }
            }
            this.onClose();
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            List<PlayerInfo> players = getFilteredPlayerInfos();
            if (activeTab == 0 && players.size() > 6) {
                if (scrollY < 0 && scrollOffset < players.size() - 6) {
                    scrollOffset++;
                    rebuildAll();
                } else if (scrollY > 0 && scrollOffset > 0) {
                    scrollOffset--;
                    rebuildAll();
                }
            }
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            float progress = Math.min(1.0f, (System.currentTimeMillis() - openTime) / 120.0f);
            int bgAlpha = (int) (0x90 * progress);
            graphics.fill(0, 0, this.width, this.height, (bgAlpha << 24) | 0x050507);

            int totalWidth = 452;
            int totalHeight = 236;
            int left = (this.width - totalWidth) / 2;
            int top = (this.height - totalHeight) / 2;

            int pulseMain = getAnimatedPulseColor(0.0f);
            int pulseAlt = getAnimatedPulseColor(1.5f);
            int mainBg = transparentMode ? 0xD20B0B0E : 0xF50B0B0E;
            int cardBg = transparentMode ? 0xAA101014 : 0xFF101014;

            drawCleanBox(graphics, left, top, totalWidth, totalHeight, mainBg, 0xFF1C1C23);

            graphics.fill(left + 86, top + 1, left + 87, top + totalHeight - 1, 0xFF1A1A21);
            graphics.fill(left + 87, top + 27, left + totalWidth - 1, top + 28, 0xFF1A1A21);

            drawCustomHead(graphics, left + 8, top + 10, 8);
            graphics.drawString(this.font, Component.literal("§f§l" + MOD_TITLE), left + 20, top + 10, 0xFFFFFFFF, false);
            graphics.drawString(this.font, Component.literal("§8" + MOD_TITLE + " Menu"), left + 8, top + 28, 0xFF666677, false);

            int totalOnline = 0, staffOnline = 0;
            if (Minecraft.getInstance().getConnection() != null) {
                for (PlayerInfo info : Minecraft.getInstance().getConnection().getOnlinePlayers()) {
                    totalOnline++;
                    if (isStaffMember(info)) staffOnline++;
                }
            }
            graphics.fill(left + 6, top + totalHeight - 32, left + 80, top + totalHeight - 31, 0xFF1A1A21);
            drawCustomHead(graphics, left + 8, top + totalHeight - 23, 8);
            String selfName = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getName().getString() : "Staff";
            if (selfName.length() > 9) selfName = selfName.substring(0, 8) + "..";
            graphics.drawString(this.font, Component.literal("§f" + selfName), left + 20, top + totalHeight - 25, 0xFFFFFFFF, false);
            graphics.drawString(this.font, Component.literal("§7Онл: " + totalOnline + " §8| §fКП:" + staffOnline), left + 8, top + totalHeight - 12, 0xFF888899, false);

            String tabTitle = activeTab == 0 ? "Обзор" : (activeTab == 1 ? "Правила" : "Мир & HUD");
            graphics.drawString(this.font, Component.literal("§f§l" + tabTitle), left + 95, top + 11, 0xFFFFFFFF, false);
            int titleWidth = this.font.width(tabTitle);
            graphics.drawString(this.font, Component.literal("§8• §f" + targetName), left + 102 + titleWidth, top + 11, 0xFFFFFFFF, false);

            int c1X = left + 92, c2X = left + 206, c3X = left + 320;
            int cardW = 108, rightCardW = 126, cardH = 194, cardTop = top + 34;

            drawCleanBox(graphics, c1X, cardTop, cardW, cardH, cardBg, 0xFF1B1B22);
            drawCleanBox(graphics, c2X, cardTop, cardW, cardH, cardBg, 0xFF1B1B22);
            drawCleanBox(graphics, c3X, cardTop, rightCardW, cardH, cardBg, 0xFF1B1B22);
            if (activeTab == 0) {
                graphics.drawString(this.font, Component.literal("§f§lИгроки §7(" + totalOnline + ")"), c1X + 7, cardTop + 8, 0xFFFFFFFF, false);
                graphics.drawString(this.font, Component.literal("§f§lДействия"), c2X + 7, cardTop + 8, 0xFFFFFFFF, false);

                if (!pendingActionTemplate.isEmpty()) {
                    String preview = "/" + getResolvedPendingCommand();
                    if (preview.length() > 17) preview = preview.substring(0, 16) + "..";
                    drawCleanBox(graphics, c2X + 6, cardTop + 146, cardW - 12, 16, 0xFF0C0C10, 0xFF10B981);
                    graphics.drawString(this.font, Component.literal("§e" + preview), c2X + 9, cardTop + 150, 0xFFFFFFFF, false);
                }
            } else if (activeTab == 1) {
                graphics.drawString(this.font, Component.literal("§f§lНаказания игры"), c1X + 7, cardTop + 8, 0xFFFFFFFF, false);
                graphics.drawString(this.font, Component.literal("§f§lМуты чата"), c2X + 7, cardTop + 8, 0xFFFFFFFF, false);

                graphics.fill(c2X + 6, cardTop + 88, c2X + cardW - 6, cardTop + 89, 0xFF1B1B22);
                graphics.drawString(this.font, Component.literal("§7Команда к выдаче:"), c2X + 7, cardTop + 95, 0xFF888899, false);
                drawCleanBox(graphics, c2X + 6, cardTop + 108, cardW - 12, 26, 0xFF0C0C10, pendingActionTemplate.isEmpty() ? 0xFF1F1F28 : 0xFF10B981);

                if (pendingActionTemplate.isEmpty()) {
                    graphics.drawString(this.font, Component.literal("§8Нажмите на тег..."), c2X + 10, cardTop + 117, 0xFF555566, false);
                } else {
                    String preview = "/" + getResolvedPendingCommand();
                    if (preview.length() > 17) {
                        graphics.drawString(this.font, Component.literal("§e" + preview.substring(0, 17)), c2X + 9, cardTop + 111, 0xFFFFFFFF, false);
                        graphics.drawString(this.font, Component.literal("§e" + preview.substring(17)), c2X + 9, cardTop + 121, 0xFFFFFFFF, false);
                    } else {
                        graphics.drawString(this.font, Component.literal("§e" + preview), c2X + 9, cardTop + 117, 0xFFFFFFFF, false);
                    }
                }
            } else {
                graphics.drawString(this.font, Component.literal("§f§lКастом Погода"), c1X + 7, cardTop + 8, 0xFFFFFFFF, false);
                graphics.drawString(this.font, Component.literal("§f§lКастом Время"), c1X + 7, cardTop + 72, 0xFFFFFFFF, false);
                graphics.drawString(this.font, Component.literal("§f§lОптимизация"), c2X + 7, cardTop + 8, 0xFFFFFFFF, false);
                graphics.drawString(this.font, Component.literal("§8Отключает лишние"), c2X + 7, cardTop + 74, 0xFF777788, false);
                graphics.drawString(this.font, Component.literal("§8частицы и тени"), c2X + 7, cardTop + 84, 0xFF777788, false);
                graphics.fillGradient(c2X + 8, cardTop + 102, c2X + cardW - 8, cardTop + 106, pulseMain, pulseAlt);
            }

            int enabledCount = (showHud ? 1 : 0) + (showKeystrokes ? 1 : 0) + (showTargetHud ? 1 : 0);
            graphics.drawString(this.font, Component.literal("§f§l" + MOD_TITLE), c3X + 7, cardTop + 8, 0xFFFFFFFF, false);
            graphics.drawString(this.font, Component.literal("§7" + enabledCount + "/3"), c3X + rightCardW - 22, cardTop + 8, 0xFF888899, false);

            graphics.fill(c3X + 6, cardTop + 94, c3X + rightCardW - 6, cardTop + 95, 0xFF1B1B22);
            graphics.drawString(this.font, Component.literal("§f§lАкцентный цвет"), c3X + 7, cardTop + 102, 0xFFFFFFFF, false);
            String hex = String.format("#%06X", (0xFFFFFF & getPulseColor1()));
            graphics.drawString(this.font, Component.literal("§7" + hex), c3X + 7, cardTop + 113, 0xFF888899, false);

            super.render(graphics, mouseX, mouseY, delta);

            for (var widget : this.children()) {
                if (widget instanceof PlayerRowButton row && row.isHoveredOrFocused()) {
                    PlayerInfo info = row.getInfo();
                    String fullName = info.getProfile().name();
                    int ping = info.getLatency();
                    String pingCol = ping < 80 ? "§a" : (ping < 150 ? "§e" : "§c");
                    String status = isStaffMember(info) ? "§dПерсонал КП" : (isPlayerAfk(info.getProfile().id()) ? "§eAFK (>60с)" : "§7Игрок");

                    String line1 = "§f§l" + fullName;
                    String line2 = status + " §8• " + pingCol + ping + " ms";
                    int boxW = Math.max(this.font.width(line1), this.font.width(line2)) + 12;
                    int boxH = 26;
                    int tipX = Math.min(this.width - boxW - 4, mouseX + 8);
                    int tipY = Math.max(4, mouseY - boxH - 4);

                    drawCleanBox(graphics, tipX, tipY, boxW, boxH, 0xF809090D, getPulseColor1());
                    graphics.drawString(this.font, Component.literal(line1), tipX + 6, tipY + 4, 0xFFFFFFFF, false);
                    graphics.drawString(this.font, Component.literal(line2), tipX + 6, tipY + 14, 0xFFFFFFFF, false);
                    break;
                }
            }
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    public static void drawCleanBox(GuiGraphics g, int x, int y, int w, int h, int bgColor, int borderColor) {
        g.fill(x, y, x + w, y + h, bgColor);
        g.renderOutline(x, y, w, h, borderColor);
    }
    public static class SidebarTabButton extends Button {
        private final boolean active;

        public SidebarTabButton(int x, int y, int width, int height, String text, boolean active, Consumer<SidebarTabButton> onPress) {
            super(x, y, width, height, Component.literal(text), btn -> onPress.accept((SidebarTabButton) btn), DEFAULT_NARRATION);
            this.active = active;
        }

        @Override
        protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
            boolean hovered = this.isHoveredOrFocused();
            int accent = TemplateMod.getPulseColor1();
            if (active || hovered) {
                g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, active ? 0xFF1C1C26 : 0xFF14141A);
            }
            if (active) {
                g.fill(this.getX(), this.getY() + 2, this.getX() + 3, this.getY() + this.height - 2, accent);
                g.renderOutline(this.getX(), this.getY(), this.width, this.height, (0x55 << 24) | (accent & 0x00FFFFFF));
            }
            int color = active ? 0xFFFFFFFF : (hovered ? 0xFFCCCCCC : 0xFF888898);
            g.drawString(Minecraft.getInstance().font, this.getMessage(), this.getX() + 8, this.getY() + 5, color, false);
        }
    }

    public static class SwitchRowButton extends Button {
        private final boolean state;

        public SwitchRowButton(int x, int y, int width, int height, String text, boolean state, Consumer<SwitchRowButton> onPress) {
            super(x, y, width, height, Component.literal(text), btn -> onPress.accept((SwitchRowButton) btn), DEFAULT_NARRATION);
            this.state = state;
        }

        @Override
        protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
            boolean hovered = this.isHoveredOrFocused();
            drawCleanBox(g, this.getX(), this.getY(), this.width, this.height, hovered ? 0xFF1A1A22 : 0xFF14141A, 0xFF1F1F28);

            g.drawString(Minecraft.getInstance().font, this.getMessage(), this.getX() + 6, this.getY() + 5, state ? 0xFFFFFFFF : 0xFF888899, false);

            int swW = 18, swH = 9;
            int swX = this.getX() + this.width - swW - 5;
            int swY = this.getY() + (this.height - swH) / 2;
            int accent = TemplateMod.getPulseColor1();
            g.fill(swX, swY, swX + swW, swY + swH, state ? accent : 0xFF252530);
            int knobX = state ? (swX + swW - 8) : (swX + 2);
            int knobColor = (state && (accent & 0x00FFFFFF) == 0x00FFFFFF) ? 0xFF0B0B10 : 0xFFFFFFFF;
            g.fill(knobX, swY + 2, knobX + 6, swY + 7, knobColor);
        }
    }

    public static class ColorSwatchButton extends Button {
        private final int swatchColor;
        private final boolean selected;

        public ColorSwatchButton(int x, int y, int width, int height, int swatchColor, boolean selected, Consumer<ColorSwatchButton> onPress) {
            super(x, y, width, height, Component.empty(), btn -> onPress.accept((ColorSwatchButton) btn), DEFAULT_NARRATION);
            this.swatchColor = swatchColor;
            this.selected = selected;
        }

        @Override
        protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
            g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, swatchColor);
            if (selected || this.isHoveredOrFocused()) {
                g.renderOutline(this.getX() - 1, this.getY() - 1, this.width + 2, this.height + 2, 0xFFFFFFFF);
            }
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

        public PlayerInfo getInfo() {
            return info;
        }

        @Override
        protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
            boolean hovered = this.isHoveredOrFocused();
            int accent = TemplateMod.getPulseColor1();
            int bg = selected ? 0xFF1F1F29 : (hovered ? 0xFF181820 : 0xFF131318);
            int border = selected ? accent : 0xFF1D1D26;

            drawCleanBox(g, this.getX(), this.getY(), this.width, this.height, bg, border);
            PlayerFaceRenderer.draw(g, info.getSkin(), this.getX() + 3, this.getY() + 3, 12);

            int ping = info.getLatency();
            String pingColor = ping < 80 ? "§7" : (ping < 150 ? "§e" : "§c");
            boolean staff = TemplateMod.isStaffMember(info);
            boolean afk = TemplateMod.isPlayerAfk(info.getProfile().id());
            String status = staff ? "§fКП " : (afk ? "§eAFK " : "");
            String rightText = status + pingColor + ping;
            int rightW = Minecraft.getInstance().font.width(rightText);
            g.drawString(Minecraft.getInstance().font, Component.literal(rightText), this.getX() + this.width - rightW - 3, this.getY() + 5, 0xFFFFFFFF, false);

            String name = info.getProfile().name();
            int maxNameWidth = this.width - 22 - rightW;
            if (Minecraft.getInstance().font.width(name) > maxNameWidth) {
                while (name.length() > 1 && Minecraft.getInstance().font.width(name + "..") > maxNameWidth) {
                    name = name.substring(0, name.length() - 1);
                }
                name = name + "..";
            }
            g.drawString(Minecraft.getInstance().font, Component.literal(name), this.getX() + 18, this.getY() + 5, 0xFFFFFFFF, false);
        }
    }

    public static class SystemButton extends Button {
        private final int accentColor;

        public SystemButton(int x, int y, int width, int height, String text, int accentColor, Consumer<SystemButton> onPress) {
            super(x, y, width, height, Component.literal(text), btn -> onPress.accept((SystemButton) btn), DEFAULT_NARRATION);
            this.accentColor = accentColor;
        }

        @Override
        protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
            boolean hovered = this.isHoveredOrFocused();
            drawCleanBox(g, this.getX(), this.getY(), this.width, this.height, hovered ? 0xFF1E1E27 : 0xFF15151C, hovered ? accentColor : 0xFF20202A);

            int textX = this.getX() + (this.width - Minecraft.getInstance().font.width(this.getMessage())) / 2;
            int textY = this.getY() + (this.height - 8) / 2;
            g.drawString(Minecraft.getInstance().font, this.getMessage(), textX, textY, 0xFFFFFFFF, false);
        }
    }
}
