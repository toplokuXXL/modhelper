package com.example;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;
import net.fabricmc.api.ModInitializer;
import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
public class TemplateMod implements ModInitializer, ClientModInitializer {
    @Override
    public void onInitialize() {}
public class TemplateMod implements ClientModInitializer {
    private static final File CFG = FabricLoader.getInstance().getConfigDir().resolve("toplokudlc.properties").toFile();
    private static KeyMapping menuKey;

    public static int wmX = 10, wmY = 10, ksX = 10, ksY = 40, thX = 150, thY = 150;
    public static boolean showWm = true, showKs = true, showTh = true, fpsBoost = false, isSpec = false;
    public static int weatherMode = 0, customTime = -1; // 0=Сервер, 1=Ясно, 2=Дождь, 3=Гроза, 4=Снег

    private static int dragId = 0, dragOX = 0, dragOY = 0, ssTicks = -1;
    private static boolean wasMouseDown = false, prevLmb = false, prevRmb = false, prevShiftLmb = false;
    private static String ssTarget = "";
    private static final Deque<Long> lmb = new ArrayDeque<>(), rmb = new ArrayDeque<>();
    private static LivingEntity target = null;
    private static long targetTime = 0;

    public record Rule(String code, String name, String time, String cmd, boolean mute) {}
    public static final List<Rule> RULES = List.of(
        new Rule("3.1", "Читы / ПО", "30d", "ban %p% 30d 3.1 (Читы)", false),
        new Rule("3.2", "Хранение читов", "14d", "ban %p% 14d 3.2 (Хранение ПО)", false),
        new Rule("3.3", "Отказ / Лив", "30d", "ban %p% 30d 3.3 (Отказ/Лив с проверки)", false),
        new Rule("3.4", "Багоюз / Дюп", "14d", "ban %p% 14d 3.4 (Багоюз)", false),
        new Rule("3.5", "Тим с читером", "14d", "ban %p% 14d 3.5 (Тим с читером)", false),
        new Rule("3.6", "Помеха работе", "3d", "ban %p% 3d 3.6 (Помеха модерации)", false),
        new Rule("4.1", "Флуд / Капс", "30m", "mute %p% 30m 4.1 (Флуд/Спам)", true),
        new Rule("4.2", "Оск. игроков", "2h", "mute %p% 2h 4.2 (Оскорбления)", true),
        new Rule("4.3", "Оск. родных", "1d", "mute %p% 1d 4.3 (Оск. родных)", true),
        new Rule("4.4", "Реклама", "7d", "mute %p% 7d 4.4 (Реклама)", true),
        new Rule("4.5", "Провокация", "6h", "mute %p% 6h 4.5 (Провокация)", true),
        new Rule("4.6", "Дезинформация", "1h", "mute %p% 1h 4.6 (Дезинформация)", true)
    );
    @Override
    public void onInitializeClient() {
        loadCfg();
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.toplokudlc.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, KeyMapping.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.level == null) return;
            while (menuKey.consumeClick()) mc.setScreen(new ModMenu(null));

            long win = GLFW.glfwGetCurrentContext();
            if (mc.screen == null && win != 0) {
                boolean lDown = GLFW.glfwGetMouseButton(win, 0) == 1;
                boolean shiftDown = GLFW.glfwGetKey(win, GLFW.GLFW_KEY_LEFT_SHIFT) == 1 || GLFW.glfwGetKey(win, GLFW.GLFW_KEY_RIGHT_SHIFT) == 1;
                if (lDown && shiftDown && !prevShiftLmb && mc.crosshairPickEntity instanceof Player p) {
                    mc.setScreen(new ModMenu(p.getGameProfile().name()));
                }
                prevShiftLmb = lDown;
            } else {
                prevShiftLmb = false;
            }

            if (ssTicks > 0 && --ssTicks == 0) {
                mc.player.connection.sendChat(ssTarget + ", вы вызваны на проверку читов! У вас 3 мин. скинуть AnyDesk/Discord. Выход = бан.");
                ssTicks = -1;
            }

            if (weatherMode > 0) {
                mc.level.setRainLevel(weatherMode == 1 ? 0f : 1f);
                mc.level.setThunderLevel(weatherMode == 3 ? 1f : 0f);
                if (weatherMode == 4) {
                    BlockPos pos = mc.player.blockPosition();
                    Random r = new Random();
                    for (int i = 0; i < (fpsBoost ? 8 : 18); i++) {
                        mc.level.addParticle(ParticleTypes.SNOWFLAKE,
                            pos.getX() + r.nextInt(24) - 12, pos.getY() + r.nextInt(12) + 2, pos.getZ() + r.nextInt(24) - 12,
                            0, -0.08, 0);
                    }
                }
            }

            if (customTime >= 0 && mc.level.getLevelData() instanceof ClientLevel.ClientLevelData data) {
                data.setDayTime((long) customTime);
            }
            if (target != null && (System.currentTimeMillis() - targetTime > 3500 || !target.isAlive())) target = null;
        });

        HudRenderCallback.EVENT.register((gui, tick) -> renderHud(gui));
    }

    private static void applyFpsBoost(Minecraft mc, boolean enable) {
        if (mc == null || mc.options == null) return;
        mc.options.particles().set(enable ? ParticleStatus.MINIMAL : ParticleStatus.ALL);
        mc.options.cloudStatus().set(enable ? CloudStatus.OFF : CloudStatus.FANCY);
        mc.options.entityShadows().set(!enable);
        mc.options.bobView().set(!enable);
        if (enable && mc.options.renderDistance().get() > 8) mc.options.renderDistance().set(8);
    }
    private static void renderHud(GuiGraphics gui) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;

        long win = GLFW.glfwGetCurrentContext(), now = System.currentTimeMillis();
        boolean lDown = win != 0 && GLFW.glfwGetMouseButton(win, 0) == 1;
        boolean rDown = win != 0 && GLFW.glfwGetMouseButton(win, 1) == 1;
        if (lDown && !prevLmb) lmb.addLast(now);
        if (rDown && !prevRmb) rmb.addLast(now);
        prevLmb = lDown; prevRmb = rDown;
        while (!lmb.isEmpty() && now - lmb.peekFirst() > 1000) lmb.removeFirst();
        while (!rmb.isEmpty() && now - rmb.peekFirst() > 1000) rmb.removeFirst();

        if (mc.crosshairPickEntity instanceof LivingEntity le) { target = le; targetTime = now; }
        Font tr = mc.font;
        boolean inChat = mc.screen instanceof ChatScreen;

        int wmW = 140, wmH = 18, ksW = 78, ksH = 74, thW = 132, thH = 34;

        if (showWm) {
            String txt = "ToplokuDLC | " + mc.getFps() + " FPS";
            wmW = tr.width(txt) + 12;
            gui.fill(wmX, wmY, wmX + wmW, wmY + wmH, 0xCC121218);
            gui.fill(wmX, wmY, wmX + wmW, wmY + 2, 0xFF7C4DFF);
            gui.drawString(tr, txt, wmX + 6, wmY + 5, -1, true);
        }

        if (showKs && win != 0) {
            keyBox(gui, tr, ksX + 27, ksY, 24, 22, "W", GLFW.glfwGetKey(win, GLFW.GLFW_KEY_W) == 1);
            keyBox(gui, tr, ksX, ksY + 25, 24, 22, "A", GLFW.glfwGetKey(win, GLFW.GLFW_KEY_A) == 1);
            keyBox(gui, tr, ksX + 27, ksY + 25, 24, 22, "S", GLFW.glfwGetKey(win, GLFW.GLFW_KEY_S) == 1);
            keyBox(gui, tr, ksX + 54, ksY + 25, 24, 22, "D", GLFW.glfwGetKey(win, GLFW.GLFW_KEY_D) == 1);
            keyBox(gui, tr, ksX, ksY + 50, 38, 22, lmb.size() + " LMB", lDown);
            keyBox(gui, tr, ksX + 40, ksY + 50, 38, 22, rmb.size() + " RMB", rDown);
        }

        LivingEntity disp = (inChat && target == null) ? mc.player : target;
        if (showTh && disp != null) {
            gui.fill(thX, thY, thX + thW, thY + thH, 0xCC121218);
            gui.fill(thX, thY, thX + 2, thY + thH, 0xFF7C4DFF);
            float hp = disp.getHealth(), pct = Math.min(1f, hp / Math.max(1f, disp.getMaxHealth()));
            gui.drawString(tr, disp.getName().getString(), thX + 6, thY + 4, -1, true);
            gui.drawString(tr, String.format("%.1f HP", hp), thX + 6, thY + 15, 0xFFB0BEC5, true);
            gui.fill(thX + 6, thY + 26, thX + thW - 6, thY + 30, 0xFF2A2A35);
            gui.fill(thX + 6, thY + 26, thX + 6 + (int) ((thW - 12) * pct), thY + 30, 0xFF7C4DFF);
        }

        if (inChat) {
            int mx = (int) (mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth());
            int my = (int) (mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight());
            if (lDown && !wasMouseDown) {
                if (showWm && hit(mx, my, wmX, wmY, wmW, wmH)) { dragId = 1; dragOX = mx - wmX; dragOY = my - wmY; }
                else if (showKs && hit(mx, my, ksX, ksY, ksW, ksH)) { dragId = 2; dragOX = mx - ksX; dragOY = my - ksY; }
                else if (showTh && hit(mx, my, thX, thY, thW, thH)) { dragId = 3; dragOX = mx - thX; dragOY = my - thY; }
            } else if (lDown && dragId != 0) {
                if (dragId == 1) { wmX = mx - dragOX; wmY = my - dragOY; }
                if (dragId == 2) { ksX = mx - dragOX; ksY = my - dragOY; }
                if (dragId == 3) { thX = mx - dragOX; thY = my - dragOY; }
            } else if (!lDown && wasMouseDown && dragId != 0) { dragId = 0; saveCfg(); }
            wasMouseDown = lDown;
        } else if (dragId != 0) { dragId = 0; saveCfg(); }
    }
    private static void keyBox(GuiGraphics gui, Font tr, int x, int y, int w, int h, String s, boolean on) {
        gui.fill(x, y, x + w, y + h, on ? 0xDD7C4DFF : 0xBB121218);
        gui.drawString(tr, s, x + (w - tr.width(s)) / 2, y + (h - 8) / 2, -1, true);
    }

    private static boolean hit(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    public static void punish(Rule r, String p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.connection == null) return;
        String cmd = r.cmd().replace("%p%", p);
        mc.player.connection.sendCommand(cmd);
        if (r.mute()) {
            String t = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"));
            mc.keyboardHandler.setClipboard("/" + cmd + " | [" + t + "] Модер: " + mc.player.getGameProfile().name() + " -> " + p + " (" + r.code() + ")");
            mc.player.displayClientMessage(Component.literal("[ToplokuDLC] Мут выдан, команда и лог скопированы!").withStyle(ChatFormatting.GREEN), false);
        }
    }

    public static void saveCfg() {
        try (FileOutputStream out = new FileOutputStream(CFG)) {
            Properties p = new Properties();
            p.setProperty("pos", wmX + "," + wmY + "," + ksX + "," + ksY + "," + thX + "," + thY);
            p.setProperty("flags", showWm + "," + showKs + "," + showTh + "," + fpsBoost + "," + weatherMode + "," + customTime);
            p.store(out, "ToplokuDLC");
        } catch (Exception ignored) {}
    }

    public static void loadCfg() {
        if (!CFG.exists()) return;
        try (FileInputStream in = new FileInputStream(CFG)) {
            Properties p = new Properties();
            p.load(in);
            List<String> pos = Arrays.asList(p.getProperty("pos", "10,10,10,40,150,150").split(","));
            if (pos.size() >= 6) {
                wmX = Integer.parseInt(pos.get(0)); wmY = Integer.parseInt(pos.get(1));
                ksX = Integer.parseInt(pos.get(2)); ksY = Integer.parseInt(pos.get(3));
                thX = Integer.parseInt(pos.get(4)); thY = Integer.parseInt(pos.get(5));
            }
            List<String> fl = Arrays.asList(p.getProperty("flags", "true,true,true,false,0,-1").split(","));
            if (fl.size() >= 6) {
                showWm = Boolean.parseBoolean(fl.get(0)); showKs = Boolean.parseBoolean(fl.get(1));
                showTh = Boolean.parseBoolean(fl.get(2)); fpsBoost = Boolean.parseBoolean(fl.get(3));
                weatherMode = Integer.parseInt(fl.get(4)); customTime = Integer.parseInt(fl.get(5));
            }
        } catch (Exception ignored) {}
    }
    public static class ModMenu extends Screen {
        private int tab = 0, scroll = 0;
        private String selPlayer;
        private boolean sortPing = false, expBan = false, expMute = false;
        private Rule pending = null;
        private EditBox search;

        public ModMenu(String targetPlayer) { super(Component.literal("ToplokuDLC")); this.selPlayer = targetPlayer; }

        @Override
        protected void init() {
            int x = (width - 450) / 2, y = (height - 280) / 2;
            search = new EditBox(font, x + 10, y + 34, 145, 18, Component.literal(""));
            search.setHint(Component.literal("Поиск..."));
            addRenderableWidget(search);
        }

        @Override
        public void render(GuiGraphics gui, int mx, int my, float delta) {
            gui.fill(0, 0, width, height, 0x88000000);
            int w = 450, h = 280, x = (width - w) / 2, y = (height - h) / 2;
            gui.fill(x, y, x + w, y + h, 0xF014141C);
            gui.fill(x, y, x + w, y + 2, 0xFF7C4DFF);
            gui.drawString(font, "ToplokuDLC", x + 10, y + 9, 0xFF7C4DFF, true);

            String[] tabs = {"Обзор", "Правила", "Мир & HUD"};
            for (int i = 0; i < 3; i++) {
                int tx = x + 95 + i * 95;
                gui.fill(tx, y + 5, tx + 88, y + 23, tab == i ? 0xFF7C4DFF : 0xFF22222E);
                gui.drawCenteredString(font, tabs[i], tx + 44, y + 10, -1);
            }

            search.visible = (tab == 0);
            if (tab == 0) {
                gui.fill(x + 160, y + 34, x + 212, y + 52, 0xFF262634);
                gui.drawCenteredString(font, sortPing ? "Пинг" : "А-Я", x + 186, y + 39, -1);

                List<PlayerInfo> list = getPlayers();
                int lx = x + 10, ly = y + 56, lw = 202, maxVis = (h - 66) / 19;
                gui.fill(lx, ly, lx + lw, y + h - 10, 0xFF1A1A24);
                PlayerInfo hov = null;

                for (int i = 0; i < Math.min(list.size() - scroll, maxVis); i++) {
                    PlayerInfo e = list.get(i + scroll);
                    String n = e.getProfile().name();
                    int iy = ly + i * 19;
                    boolean isHov = hit(mx, my, lx, iy, lw, 19);
                    if (isHov) hov = e;
                    gui.fill(lx + 2, iy + 1, lx + lw - 2, iy + 18, n.equals(selPlayer) ? 0xFF7C4DFF : (isHov ? 0xFF2A2A38 : 0));
                    gui.drawString(font, n.length() > 15 ? n.substring(0, 14) + "…" : n, lx + 5, iy + 5, -1, true);
                    String pStr = e.getLatency() + "ms";
                    gui.drawString(font, pStr, lx + lw - font.width(pStr) - 5, iy + 5, 0xFF90CAF9, true);
                }

                int rx = x + 220, ry = y + 34, rw = w - 230;
                gui.fill(rx, ry, rx + rw, y + h - 10, 0xFF1A1A24);
                gui.fill(rx + 6, ry + 6, rx + rw - 6, ry + 23, isSpec ? 0xFF2E7D32 : 0xFF37474F);
                gui.drawCenteredString(font, isSpec ? "/gm 0 (Выйти из спека)" : "/spec (Наблюдение)", rx + rw / 2, ry + 11, -1);

                if (selPlayer == null) {
                    gui.drawCenteredString(font, "Выберите игрока слева", rx + rw / 2, ry + 105, 0xFF888899);
                } else {
                    gui.drawString(font, "Цель: " + selPlayer, rx + 8, ry + 30, 0xFFFFD54F, true);
                    gui.fill(rx + 6, ry + 43, rx + rw - 6, ry + 60, 0xFFD32F2F);
                    gui.drawCenteredString(font, "Проверка (/ss)", rx + rw / 2, ry + 48, -1);

                    int cy = ry + 66;
                    cy = drawAccordion(gui, rx, rw, cy, (expBan ? "▼ " : "▶ ") + "Наказания 3.x", 0xFFFF8A80, expBan, false);
                    cy = drawAccordion(gui, rx, rw, cy, (expMute ? "▼ " : "▶ ") + "Муты 4.x (Авто-копия)", 0xFF80D8FF, expMute, true);

                    if (pending != null) {
                        int py = y + h - 50;
                        gui.fill(rx + 6, py, rx + rw - 6, py + 36, 0xFF2B223A);
                        gui.drawString(font, "/" + pending.cmd().replace("%p%", selPlayer), rx + 10, py + 4, 0xFFFFF59D, true);
                        gui.fill(rx + 10, py + 17, rx + 102, py + 32, 0xFF2E7D32);
                        gui.drawCenteredString(font, "Выдать", rx + 56, py + 21, -1);
                        gui.fill(rx + 108, py + 17, rx + rw - 10, py + 32, 0xFF616161);
                        gui.drawCenteredString(font, "Отмена", rx + 108 + (rw - 118) / 2, py + 21, -1);
                    }
                }
                if (hov != null) {
                    gui.setComponentTooltipForNextFrame(font, List.of(
                        Component.literal("Ник: " + hov.getProfile().name()),
                        Component.literal("Пинг: " + hov.getLatency() + " ms").withStyle(ChatFormatting.AQUA)
                    ), mx, my);
                }
            } else if (tab == 1) {
                int cy = y + 34;
                for (Rule r : RULES) {
                    gui.fill(x + 10, cy, x + w - 10, cy + 17, 0xFF1E1E2A);
                    gui.drawString(font, r.code() + " — " + r.name(), x + 15, cy + 4, r.mute() ? 0xFF80D8FF : 0xFFFF8A80, true);
                    String rt = "[" + r.time() + "] /" + r.cmd();
                    gui.drawString(font, rt, x + w - font.width(rt) - 15, cy + 4, 0xFFB0BEC5, true);
                    cy += 19;
                }
            } else {
                int lx = x + 14, ly = y + 38;
                toggle(gui, lx, ly, "Watermark HUD", showWm);
                toggle(gui, lx, ly + 25, "Keystrokes + CPS", showKs);
                toggle(gui, lx, ly + 50, "TargetHUD", showTh);
                toggle(gui, lx, ly + 75, "FPS Boost (Макс.)", fpsBoost);

                String[] wNames = {"Погода: Сервер", "Погода: Ясно", "Погода: Дождь", "Погода: Гроза", "Погода: Снег"};
                gui.fill(lx + 215, ly, lx + 415, ly + 20, 0xFF282838);
                gui.drawCenteredString(font, wNames[weatherMode], lx + 315, ly + 6, -1);

                String tStr = customTime < 0 ? "Время: Сервер" : "Время: " + customTime + " тиков";
                gui.fill(lx + 215, ly + 25, lx + 415, ly + 45, 0xFF282838);
                gui.drawCenteredString(font, tStr, lx + 315, ly + 31, -1);
                gui.drawString(font, "Перетаскивание HUD доступно при открытом чате (T).", lx, y + h - 22, 0xFF9E9E9E, true);
            }
            super.render(gui, mx, my, delta);
        }

        private int drawAccordion(GuiGraphics gui, int rx, int rw, int cy, String title, int col, boolean open, boolean isMute) {
            gui.fill(rx + 6, cy, rx + rw - 6, cy + 17, 0xFF282836);
            gui.drawString(font, title, rx + 10, cy + 4, col, true);
            cy += 19;
            if (open) {
                for (Rule r : RULES) if (r.mute() == isMute) {
                    gui.fill(rx + 10, cy, rx + rw - 10, cy + 14, 0xFF22222E);
                    gui.drawString(font, r.code() + " " + r.name() + " (" + r.time() + ")", rx + 14, cy + 3, 0xFFEEEEEE, true);
                    cy += 15;
                }
            }
            return cy;
        }

        private void toggle(GuiGraphics gui, int x, int y, String s, boolean on) {
            gui.fill(x, y, x + 195, y + 20, on ? 0xFF2E7D32 : 0xFF2A2A36);
            gui.drawString(font, s + ": " + (on ? "ВКЛ" : "ВЫКЛ"), x + 8, y + 6, -1, true);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            int w = 450, h = 280, x = (width - w) / 2, y = (height - h) / 2;
            int mx = (int) event.x(), my = (int) event.y();
            for (int i = 0; i < 3; i++) if (hit(mx, my, x + 95 + i * 95, y + 5, 88, 18)) { tab = i; return true; }

            if (tab == 0) {
                if (hit(mx, my, x + 160, y + 34, 52, 18)) { sortPing = !sortPing; return true; }
                List<PlayerInfo> list = getPlayers();
                int lx = x + 10, ly = y + 56, lw = 202, maxVis = (h - 66) / 19;
                for (int i = 0; i < Math.min(list.size() - scroll, maxVis); i++)
                    if (hit(mx, my, lx, ly + i * 19, lw, 19)) { selPlayer = list.get(i + scroll).getProfile().name(); pending = null; return true; }

                int rx = x + 220, ry = y + 34, rw = w - 230;
                if (hit(mx, my, rx + 6, ry + 6, rw - 12, 17) && minecraft != null && minecraft.player != null && minecraft.player.connection != null) {
                    isSpec = !isSpec; minecraft.player.connection.sendCommand(isSpec ? "spec" : "gm 0"); return true;
                }
                if (selPlayer != null) {
                    if (hit(mx, my, rx + 6, ry + 43, rw - 12, 17) && minecraft != null && minecraft.player != null && minecraft.player.connection != null) {
                        minecraft.player.connection.sendCommand("ss " + selPlayer); ssTarget = selPlayer; ssTicks = 40; onClose(); return true;
                    }
                    int cy = ry + 66;
                    if (hit(mx, my, rx + 6, cy, rw - 12, 17)) { expBan = !expBan; if (expBan) expMute = false; return true; }
                    cy += 19;
                    if (expBan) for (Rule r : RULES) if (!r.mute()) { if (hit(mx, my, rx + 10, cy, rw - 20, 14)) { pending = r; return true; } cy += 15; }
                    if (hit(mx, my, rx + 6, cy, rw - 12, 17)) { expMute = !expMute; if (expMute) expBan = false; return true; }
                    cy += 19;
                    if (expMute) for (Rule r : RULES) if (r.mute()) { if (hit(mx, my, rx + 10, cy, rw - 20, 14)) { pending = r; return true; } cy += 15; }

                    if (pending != null) {
                        int py = y + h - 50;
                        if (hit(mx, my, rx + 10, py + 17, 92, 15)) { punish(pending, selPlayer); pending = null; onClose(); return true; }
                        if (hit(mx, my, rx + 108, py + 17, rw - 118, 15)) { pending = null; return true; }
                    }
                }
            } else if (tab == 2) {
                int lx = x + 14, ly = y + 38;
                if (hit(mx, my, lx, ly, 195, 20)) { showWm = !showWm; saveCfg(); return true; }
                if (hit(mx, my, lx, ly + 25, 195, 20)) { showKs = !showKs; saveCfg(); return true; }
                if (hit(mx, my, lx, ly + 50, 195, 20)) { showTh = !showTh; saveCfg(); return true; }
                if (hit(mx, my, lx, ly + 75, 195, 20)) { fpsBoost = !fpsBoost; applyFpsBoost(minecraft, fpsBoost); saveCfg(); return true; }
                if (hit(mx, my, lx + 215, ly, 200, 20)) { weatherMode = (weatherMode + 1) % 5; saveCfg(); return true; }
                if (hit(mx, my, lx + 215, ly + 25, 200, 20)) {
                    customTime = switch (customTime) { case -1 -> 1000; case 1000 -> 13000; case 13000 -> 18000; default -> -1; };
                    saveCfg(); return true;
                }
            }
            return super.mouseClicked(event, doubleClick);
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double hAmt, double vAmt) {
            if (tab == 0) { scroll = Math.max(0, Math.min(Math.max(0, getPlayers().size() - 10), scroll - (int) vAmt)); return true; }
            return super.mouseScrolled(mx, my, hAmt, vAmt);
        }

        private List<PlayerInfo> getPlayers() {
            if (minecraft == null || minecraft.getConnection() == null) return List.of();
            String q = search != null ? search.getValue().toLowerCase(Locale.ROOT) : "";
            List<PlayerInfo> l = new ArrayList<>(minecraft.getConnection().getOnlinePlayers());
            l.removeIf(e -> !e.getProfile().name().toLowerCase(Locale.ROOT).contains(q));
            l.sort(sortPing ? Comparator.comparingInt(PlayerInfo::getLatency) : Comparator.comparing(e -> e.getProfile().name().toLowerCase(Locale.ROOT)));
            return l;
        }

        @Override
        public boolean isPauseScreen() { return false; }
    }
}
