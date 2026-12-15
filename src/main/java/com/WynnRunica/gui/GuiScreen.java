package com.WynnRunica.gui;

import com.WynnRunica.Config;
import com.WynnRunica.ContentBookTranslator;
import com.WynnRunica.GuiTranslator;
import com.WynnRunica.MapTranslator;
import com.WynnRunica.QuestNameTranslator;
import com.WynnRunica.TranslationManager;
import com.WynnRunica.WynnRunicaClient;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.WynnRunica.gui.UiText.Kind.*;

public class GuiScreen extends Screen {
    private static final Identifier BIRD = Identifier.fromNamespaceAndPath("wynnrunica", "textures/gui/brand_mark.png");
    private static final Identifier TOPO_LIME = Identifier.fromNamespaceAndPath("wynnrunica", "textures/gui/menu/topo_lime.png");
    private static final Identifier TOPO_GRAY = Identifier.fromNamespaceAndPath("wynnrunica", "textures/gui/menu/topo_gray.png");
    private static final Identifier REFRESH = Identifier.fromNamespaceAndPath("wynnrunica", "textures/gui/menu/refresh.png");
    private static final int TOPO_WIDTH = 1544;
    private static final int TOPO_HEIGHT = 344;
    private static final int TOPO_DRIFT = 360;
    private static final int W = SettingsLayout.WIDTH;
    private static final int H = SettingsLayout.HEIGHT;
    private static final int HERO_W = 568;
    private static final int CARD_H = 172;
    private static final int KEY_ROW = 35;
    private static final int ROW = 44;
    private static final int COLUMN = 300;
    private static final int WIN_TOP = 0xFF171815;
    private static final int WIN_LOW = 0xFF121310;
    private static final int PANEL_TOP = 0xFF20211D;
    private static final int PANEL_LOW = 0xFF1B1C19;
    private static final int HOVER = 0xFF272824;
    private static final int LINE = 0xFF2A2B27;
    private static final int LINE_2 = 0xFF363833;
    private static final int EDGE = 0x12FFFFF0;
    private static final int SHINE = 0x0FFFFFF0;
    private static final int T1 = 0xFFF2F0E7;
    private static final int T2 = 0xFFABAA9F;
    private static final int T3 = 0xFF7E7D75;
    private static final int LIME = 0xFFB9D160;
    private static final int LIME_HI = 0xFFCBE07A;
    private static final int LIME_INK = 0xFF1A2009;
    private static final int RED = 0xFFFF9A8A;

    private record Row(String id, String label, String tip, String more) {}

    private record Group(String title, String sub, boolean translation, List<Row> rows) {}

    private static final List<Group> GROUPS = List.of(
            new Group("Сюжет", "Квесты, персонажи и мир", true, List.of(
                    new Row("Диалоги", "Диалоги", "Реплики персонажей в квестах и варианты ответа.",
                            "Перевод появляется прямо в окне диалога, с цветами и паузами оригинала."),
                    new Row("Задачи квестов", "Задачи квестов", "Текущая цель квеста на экране и в трекере.",
                            "Например, вместо Talk to Aledar будет Поговорите с Аледаром."),
                    new Row("names", "Названия квестов", "Как называть квесты в книге, трекере и чате.",
                            "Английские названия удобнее, если вы ищете прохождение на вики."),
                    new Row("Имена NPC", "Имена NPC", "Имена персонажей и мобов над головой и в окне диалога.",
                            "Уровни и цвета табличек остаются как в оригинале."),
                    new Row("Надписи в мире", "Надписи в мире", "Голограммы и таблички прямо в мире.",
                            "Названия пещер и подземелий, сундуки, станции и подсказки рядом с NPC."))),
            new Group("Интерфейс", "Меню, предметы и чат", true, List.of(
                    new Row("Интерфейсы", "Меню и окна", "Все игровые меню.",
                            "Персонаж, дерево навыков, банк, крафт, Торговый Рынок, лутраны и другие окна."),
                    new Row("Предметы", "Описания предметов", "Характеристики, требования и описания в подсказках к предметам.",
                            "Сами названия предметов остаются на английском, чтобы их было легко найти на Торговом Рынке."),
                    new Row("Карта Wynntils", "Карта Wynntils", "Подписи на большой карте и мини-карте Wynntils.",
                            "Города, территории гильдий, пещеры, квесты и другие метки."),
                    new Row("Уведомления чата", "Сообщения сервера", "Системные сообщения в чате.",
                            "Начало и итоги рейдов, лутраны, награды, события мира и подсказки сервера."))),
            new Group("Инструменты", "Работают и без перевода", false, List.of(
                    new Row("Быстрый диалог", "Пропуск печати", "Реплики NPC появляются сразу целиком, без побуквенной печати.",
                            "Удобно, если вы читаете быстрее, чем игра печатает."),
                    new Row("Общий чат", "Общий чат", "Отдельный чат для игроков с WynnRunica. Работает на любом мире.",
                            "Пишите через /wr текст или /цк текст, чтобы не переключать раскладку. Ещё проще начать сообщение с восклицательного знака. Кто сейчас в сети, покажет /wr online."),
                    new Row("Отправка строк", "Помогать переводу", "Когда вам попадается ещё не переведённая строка, мод отправляет её авторам перевода.",
                            "Так новые квесты и предметы переводятся быстрее."),
                    new Row("Зеркало Hades", "Резервный сервер Hades", "Пати, чат и профили Wynntils продолжают работать, когда основной сервер Hades недоступен.",
                            "Связь идёт через сервер WynnRunica."))));

    private static final List<Row> KEYS = List.of(
            new Row("key:0", "Включить и выключить перевод", "Включает и выключает весь перевод сразу, прямо в игре.",
                    "Удобно, когда хочется сверить строку с оригиналом. Чтобы убрать клавишу совсем, нажмите на строку, затем Delete."),
            new Row("key:1", "Обновить перевод", "Скачивает свежий перевод и сразу его применяет, перезаходить не нужно.",
                    "Пригодится после крупного обновления Wynncraft."),
            new Row("key:2", "Открыть это меню", "Открывает и закрывает это меню из любого места в игре.",
                    "Работает и на главном экране Minecraft."));

    private record Action(String id, String label, float x, float y, float w, float h, Runnable run) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private static String reloadNote = "";
    private final Screen parent;
    private final List<Action> actions = new ArrayList<>();
    private final Map<String, Float> springs = new HashMap<>();
    private UiCanvas canvas;
    private SettingsLayout layout;
    private double mx = -1;
    private double my = -1;
    private String focus = "";
    private boolean keyboardFocus;
    private KeyMapping capturing;
    private int capturedKey = InputConstants.UNKNOWN.getValue();
    private String conflict = "";
    private long lastFrame;
    private float dt;
    private float clock;
    private float opened;
    private float fade = 1f;
    private float masterOn = 1f;
    private float topoPhase;
    private float topoSpeed = 1f;
    private boolean wasBusy;
    private float doneUntil;
    private String hoverId = "";
    private String hoverTip = "";
    private String hoverMore = "";
    private String hoverTitle = "";
    private float hoverX;
    private float hoverY;
    private float hoverTop;
    private float hoverTime;
    private String tipId = "";
    private int forcedRow = -1;

    public GuiScreen(Screen parent) {
        super(Component.literal("Настройки WynnRunica"));
        this.parent = parent;
    }

    void preview(int row, int key) {
        opened = 1f;
        forcedRow = row;
        capturing = key >= 0 ? WynnRunicaClient.keyBindings().get(key) : null;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void extractBackground(GuiGraphicsExtractor context) {
        if (!GuiShots.drawBackdrop(context, width, height) && minecraft != null && minecraft.level == null) {
            extractPanorama(context);
        }
        context.nextStratum();
        extractBlurredBackground(context);
        context.fill(0, 0, width, height, UiShaders.scaleAlpha(0x7A0A0A08, appear()));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context) {
        long now = System.nanoTime();
        dt = lastFrame == 0 ? 0f : Math.min(0.05f, (now - lastFrame) / 1_000_000_000f);
        lastFrame = now;
        clock += dt;
        opened = Math.min(1f, opened + dt / 0.42f);
        canvas = UiCanvas.fit();
        layout = SettingsLayout.fit(canvas.width(), canvas.height());
        if (!keyboardFocus) {
            mx = canvas.logical(context.mouseX()) / layout.scale();
            my = canvas.logical(context.mouseY()) / layout.scale();
        }
        actions.clear();
        masterOn = spring("master", Config.isTranslationOn() ? 1f : 0f, 9f);
        updateBusy();
        String hoveredBefore = hoverId;
        hoverId = "";
        canvas.push(context);
        var matrices = context.pose();
        matrices.pushMatrix();
        matrices.scale(layout.scale(), layout.scale());
        try {
            float a = appear();
            fade = a;
            int x = layout.x();
            int y = layout.y();
            float lift = (1f - a) * 12f;
            float zoom = 0.985f + 0.015f * a;
            matrices.pushMatrix();
            matrices.translate(x + W / 2f, y + H / 2f + lift);
            matrices.scale(zoom, zoom);
            matrices.translate(-(x + W / 2f), -(y + H / 2f));
            drawWindow(context, x, y);
            drawTop(context, x, y);
            drawHero(context, x + 20, y + 64);
            drawKeys(context, x + 20 + HERO_W + 12, y + 64);
            drawSheet(context, x + 20, y + 64 + CARD_H + 12);
            hoverTime = hoverId.equals(hoveredBefore) && !hoverId.isEmpty() ? hoverTime + dt : 0f;
            if (forcedRow >= 0) hoverTime = 1f;
            if (hoverTime > 0.25f) tipId = hoverId;
            float tip = spring("tip", hoverTime > 0.25f && capturing == null ? 1f : 0f, 24f);
            drawTooltip(context, x, y, tip);
            drawFocus(context);
            matrices.popMatrix();
        } finally {
            matrices.popMatrix();
            matrices.popMatrix();
        }
    }

    private float appear() {
        return ease(opened);
    }

    private void updateBusy() {
        boolean busy = WynnRunicaClient.isReloadingTranslations();
        if (wasBusy && !busy && !reloadNote.isEmpty()) doneUntil = clock + 2.6f;
        wasBusy = busy;
    }

    private void card(GuiGraphicsExtractor ctx, float x, float y, float w, float h) {
        UiShaders.shadow(ctx, x, y + 8, w, h, 12, 18, c(0x38000000));
        UiShaders.fillRoundedGradient(ctx, x, y, w, h, 12, c(PANEL_TOP), c(PANEL_LOW));
        UiShaders.strokeRounded(ctx, x, y, w, h, 12, 1, c(EDGE));
        UiShaders.fillRounded(ctx, x + 12, y, w - 24, 1, 0, c(SHINE));
    }

    private void drawWindow(GuiGraphicsExtractor ctx, int x, int y) {
        UiShaders.shadow(ctx, x, y + 34, W, H, 14, 90, c(0x8C000000));
        UiShaders.shadow(ctx, x, y + 10, W, H, 14, 26, c(0x59000000));
        UiShaders.fillRoundedGradient(ctx, x, y, W, H, 14, c(WIN_TOP), c(WIN_LOW));
        UiShaders.light(ctx, x, y, W, H, 14, x + 140, y + 120, 260, c(0x14B9D160));
        UiShaders.strokeRounded(ctx, x - 1, y - 1, W + 2, H + 2, 15, 1, c(0x14FFFFF0));
        UiShaders.fillRounded(ctx, x + 14, y, W - 28, 1, 0, c(0x12FFFFF0));
    }

    private void drawTop(GuiGraphicsExtractor ctx, int x, int y) {
        ctx.blit(GuiPipeline.TEXTURED, BIRD, x + 20, y + 13, 0f, 0f, 36, 36, 320, 320, 320, 320, c(0xFFFFFFFF));
        int nameW = UiText.width(ctx, "WynnRunica", BRAND);
        UiText.drawBox(ctx, "WynnRunica", BRAND, x + 67, y, nameW + 4, 62, -1, c(T1));
        UiText.drawBoxRef(ctx, version(), SMALL_MEDIUM, BRAND, x + 67 + nameW + 11, y, 80, 62, -1, c(T3));

        int labelW = UiText.width(ctx, "Закрыть", BUTTON);
        int escW = keyWidth(ctx, "Esc");
        int closeW = 12 + labelW + 9 + escW + 6;
        int bx = x + W - 14 - closeW;
        int by = y + 14;
        action("close", "Закрыть настройки", bx, by, closeW, 34, this::onClose);
        boolean closeHover = hovered("close");
        if (closeHover) UiShaders.fillRounded(ctx, bx, by, closeW, 34, 8, c(0x0DFFFFF0));
        UiText.drawBox(ctx, "Закрыть", BUTTON, bx + 12, by, labelW + 2, 34, -1, c(closeHover ? T1 : T2));
        drawKey(ctx, "Esc", bx + 12 + labelW + 9, by + 6, false);

        boolean busy = WynnRunicaClient.isReloadingTranslations();
        boolean done = !busy && clock < doneUntil;
        String label = busy ? "Проверяем..." : done ? reloadNote : "Проверить обновления перевода";
        int textW = UiText.width(ctx, label, BUTTON);
        int ghostW = 11 + 15 + 8 + textW + 13;
        int gx = bx - 6 - ghostW;
        if (!busy) action("reload", "Проверить обновления перевода", gx, by, ghostW, 34, this::reload);
        boolean ghostHover = !busy && hovered("reload");
        UiShaders.shadow(ctx, gx, by + 1, ghostW, 34, 8, 2, c(0x4D000000));
        UiShaders.fillRoundedGradient(ctx, gx, by, ghostW, 34, 8, c(ghostHover ? 0xFF2B2C28 : 0xFF252622), c(ghostHover ? 0xFF242521 : 0xFF1F201C));
        UiShaders.strokeRounded(ctx, gx, by, ghostW, 34, 8, 1, c(LINE_2));
        UiShaders.fillRounded(ctx, gx + 8, by, ghostW - 16, 1, 0, c(SHINE));
        var matrices = ctx.pose();
        matrices.pushMatrix();
        matrices.translate(gx + 11 + 7.5f, by + 17f);
        if (busy) matrices.rotate(clock * 6.2832f);
        ctx.blit(GuiPipeline.TEXTURED, REFRESH, -8, -8, 0f, 0f, 16, 16, 64, 64, 64, 64, c(done ? LIME : T2));
        matrices.popMatrix();
        UiText.drawBox(ctx, label, BUTTON, gx + 11 + 15 + 8, by, textW + 2, 34, -1, c(T1));
    }

    private void drawHero(GuiGraphicsExtractor ctx, int x, int y) {
        action("master", Config.isTranslationOn() ? "Перевод включён" : "Перевод на паузе", x, y, HERO_W, CARD_H, this::toggleMaster);
        boolean hover = hovered("master");
        card(ctx, x, y, HERO_W, CARD_H);
        float lightAlpha = masterOn * (hover ? 1.15f : 1f);
        UiShaders.light(ctx, x, y, HERO_W, CARD_H, 12, x + 26, y + 38, 340, c(UiShaders.scaleAlpha(0x33B9D160, lightAlpha)));
        drawTopo(ctx, x, y);

        float cx = x + 31;
        float cy = y + 37;
        UiShaders.shadow(ctx, cx - 5, cy - 5, 10, 10, 5, 18, c(UiShaders.scaleAlpha(0xB3B9D160, masterOn * 0.6f)));
        UiShaders.circle(ctx, cx, cy, 9, c(UiShaders.lerpColor(0x0DFFFFF0, 0x29B9D160, masterOn)));
        UiShaders.circle(ctx, cx, cy, 5, c(UiShaders.lerpColor(0xFF5A5B54, LIME_HI, masterOn)));

        float state = spring("state", Config.isTranslationOn() ? 1f : 0f, 11f);
        String checked = checkedText();
        String onSub = checked.isEmpty() ? "Перевод включён" : "Перевод включён · " + checked;
        int textW = HERO_W - 50 - 150;
        stateLayer(ctx, "Wynncraft на русском", onSub, x + 50, y + 22, textW, state, -6f * (1f - state));
        stateLayer(ctx, "Перевод на паузе", "Игра показывает оригинальный английский текст", x + 50, y + 22, textW, 1f - state, 6f * state);

        int tx = x + HERO_W - 22 - 52;
        drawSwitch(ctx, "switch:master", tx, y + 22, 52, 30, Config.isTranslationOn(), false);
        drawKey(ctx, keyName(0), tx - 12 - keyWidth(ctx, keyName(0)), y + 26, false);

        int quests = TranslationManager.translations.size();
        int menus = TranslationManager.guiTranslations.size();
        int labels = MapTranslator.size();
        float statAlpha = 0.45f + 0.55f * masterOn;
        float saved = fade;
        fade = saved * statAlpha;
        int sx = x + 26;
        sx = stat(ctx, sx, y + CARD_H - 20, number(quests), plural(quests, "строка", "строки", "строк") + " в квестах", true);
        sx = stat(ctx, sx + 22, y + CARD_H - 20, number(menus), plural(menus, "строка", "строки", "строк") + " в меню", false);
        stat(ctx, sx + 22, y + CARD_H - 20, number(labels), plural(labels, "подпись", "подписи", "подписей") + " на карте", false);
        fade = saved;
    }

    private void stateLayer(GuiGraphicsExtractor ctx, String title, String sub, int x, int y, int w, float alpha, float shift) {
        if (alpha <= 0.01f) return;
        float saved = fade;
        fade = saved * alpha;
        var matrices = ctx.pose();
        matrices.pushMatrix();
        matrices.translate(0f, shift);
        UiText.drawBox(ctx, title, TITLE, x, y, w, 30, -1, c(T1));
        UiText.drawBox(ctx, sub, BODY, x, y + 33, w, 17, -1, c(T2));
        matrices.popMatrix();
        fade = saved;
    }

    private int stat(GuiGraphicsExtractor ctx, int x, int bottom, String value, String label, boolean first) {
        int left = first ? x : x + 12;
        if (!first) UiShaders.fillRounded(ctx, x, bottom - 40, 1, 40, 0, c(LINE_2));
        int w = Math.max(UiText.width(ctx, value, STAT), UiText.width(ctx, label, SMALL));
        UiText.drawBox(ctx, value, STAT, left, bottom - 40, w + 4, 22, -1, c(T1));
        UiText.drawBox(ctx, label, SMALL, left, bottom - 16, w + 4, 16, -1, c(T3));
        return left + w;
    }

    private void drawTopo(GuiGraphicsExtractor ctx, int x, int y) {
        float target = Config.isTranslationOn() ? 1f : 0f;
        topoSpeed += (target - topoSpeed) * Math.min(1f, dt * 2.2f);
        topoPhase += dt * topoSpeed;
        float drift = (float) (Math.sin(topoPhase / 9.0 - Math.PI / 2.0) + 1.0) / 2f;
        float offset = drift * TOPO_DRIFT;
        int radius = 12;
        int sx = 0;
        while (sx < HERO_W) {
            int step = sx >= HERO_W - radius - 1 ? 1 : 8;
            int sw = Math.min(step, HERO_W - sx);
            float f = (sx + sw / 2f) / HERO_W;
            float mask = f < 0.4f ? 0f : f < 0.75f ? (f - 0.4f) / 0.35f : 1f;
            if (mask > 0f) {
                int inset = 0;
                float dx = sx + sw / 2f - (HERO_W - radius);
                if (dx > 0f) inset = Math.round(radius - (float) Math.sqrt(Math.max(0f, radius * radius - dx * dx)));
                int top = inset;
                int hs = CARD_H - inset * 2;
                float u = offset + sx * 2f;
                int lime = UiShaders.scaleAlpha(0xFFFFFFFF, mask * masterOn);
                int gray = UiShaders.scaleAlpha(0xFFFFFFFF, mask * (1f - masterOn));
                if ((lime >>> 24) > 0) ctx.blit(GuiPipeline.TEXTURED, TOPO_LIME, x + sx, y + top, u, top * 2f,
                        sw, hs, sw * 2, hs * 2, TOPO_WIDTH, TOPO_HEIGHT, c(lime));
                if ((gray >>> 24) > 0) ctx.blit(GuiPipeline.TEXTURED, TOPO_GRAY, x + sx, y + top, u, top * 2f,
                        sw, hs, sw * 2, hs * 2, TOPO_WIDTH, TOPO_HEIGHT, c(gray));
            }
            sx += sw;
        }
    }

    private void drawKeys(GuiGraphicsExtractor ctx, int x, int y) {
        int w = W - 40 - HERO_W - 12;
        card(ctx, x, y, w, CARD_H);
        UiText.drawBox(ctx, "Клавиши", HEAD, x + 18, y + 18, w - 36, 20, -1, c(T1));
        boolean changed = keysModified();
        if (!conflict.isEmpty()) {
            UiText.drawTrimmedBox(ctx, conflict, SMALL, x + 18, y + 41, w - 36, 15, c(RED));
        } else if (capturing != null) {
            UiText.drawTrimmedBox(ctx, "Нажмите новую клавишу или Esc для отмены", SMALL, x + 18, y + 41, w - 36, 15, c(T3));
        } else if (changed) {
            String head = "Клавиши изменены · ";
            String link = "вернуть стандартные";
            int headW = UiText.width(ctx, head, SMALL);
            int linkW = UiText.width(ctx, link, SMALL);
            UiText.drawBox(ctx, head, SMALL, x + 18, y + 41, headW + 4, 15, -1, c(T3));
            action("keys:reset", "Вернуть стандартные клавиши", x + 18 + headW + 3, y + 38, linkW + 4, 21, () -> {
                for (KeyMapping key : WynnRunicaClient.keyBindings()) key.setKey(key.getDefaultKey());
                saveKeys();
            });
            UiText.drawBox(ctx, link, SMALL, x + 18 + headW + 4, y + 41, linkW + 4, 15, -1, c(hovered("keys:reset") ? LIME_HI : LIME));
        } else {
            UiText.drawBox(ctx, "Нажмите на строку, затем на новую клавишу", SMALL, x + 18, y + 41, w - 36, 15, -1, c(T3));
        }
        List<KeyMapping> bindings = WynnRunicaClient.keyBindings();
        for (int i = 0; i < KEYS.size(); i++) {
            Row row = KEYS.get(i);
            int ry = y + 64 + i * KEY_ROW;
            KeyMapping binding = bindings.get(i);
            boolean active = capturing == binding;
            action(row.id(), row.label() + ", " + keyCaption(binding), x + 16, ry, w - 32, KEY_ROW, () -> {
                capturing = binding;
                conflict = "";
            });
            boolean hover = hovered(row.id());
            if (hover && capturing == null) hoverOn(row, x + 16, ry, ry + KEY_ROW);
            float h = spring("hover:" + row.id(), hover ? 1f : 0f, 18f);
            if (i > 0) UiShaders.fillRounded(ctx, x + 16, ry, w - 32, 1, 0, c(LINE));
            UiShaders.fillRounded(ctx, x + 8, ry + 2, w - 16, KEY_ROW - 4, 8, c(UiShaders.scaleAlpha(HOVER, h)));
            String caption = active ? "..." : keyCaption(binding);
            int keyW = keyWidth(ctx, caption);
            UiText.drawTrimmedBox(ctx, row.label(), BUTTON, x + 18, ry, w - 36 - keyW - 10, KEY_ROW, c(T1));
            drawKey(ctx, caption, x + w - 18 - keyW, ry + (KEY_ROW - 22) / 2, active);
        }
    }

    private void drawSheet(GuiGraphicsExtractor ctx, int x, int y) {
        int h = H - 64 - CARD_H - 12 - 20;
        card(ctx, x, y, W - 40, h);
        UiShaders.fillRounded(ctx, x + COLUMN, y + 1, 1, h - 2, 0, c(LINE));
        UiShaders.fillRounded(ctx, x + COLUMN * 2, y + 1, 1, h - 2, 0, c(LINE));
        int index = 0;
        for (int g = 0; g < GROUPS.size(); g++) {
            Group group = GROUPS.get(g);
            int cx = x + g * COLUMN;
            int on = 0;
            int total = 0;
            for (Row row : group.rows()) {
                if (row.id().equals("names")) continue;
                total++;
                if (Config.feature(row.id()).isEnabled()) on++;
            }
            UiText.drawBox(ctx, group.title(), HEAD, cx + 22, y + 16, 180, 20, -1, c(T1));
            UiText.drawBox(ctx, group.sub(), SMALL, cx + 22, y + 39, 240, 15, -1, c(T3));
            UiText.drawBoxRef(ctx, on + " из " + total, SMALL_MEDIUM, HEAD, cx + 22, y + 16, 256, 20, 1, c(T2));
            for (int i = 0; i < group.rows().size(); i++) {
                Row row = group.rows().get(i);
                int ry = y + 66 + i * ROW;
                boolean hover = forcedRow >= 0 ? forcedRow == index : hoveredArea(cx + 20, ry, 260, ROW);
                drawRow(ctx, group, row, cx, ry, hover);
                index++;
            }
        }
    }

    private void drawRow(GuiGraphicsExtractor ctx, Group group, Row row, int cx, int ry, boolean hover) {
        if (hover) hoverOn(row, cx + 20, ry, ry + ROW);
        float h = spring("hover:" + row.id(), hover ? 1f : 0f, 18f);
        UiShaders.fillRounded(ctx, cx + 20, ry, 260, 1, 0, c(LINE));
        UiShaders.fillRounded(ctx, cx + 12, ry + 3, 276, ROW - 6, 8, c(UiShaders.scaleAlpha(HOVER, h)));
        UiShaders.fillRounded(ctx, cx + 20, ry + 3, 260, 1, 0, c(UiShaders.scaleAlpha(0x0AFFFFF0, h)));
        float muted = group.translation() ? 1f - masterOn : 0f;
        if (row.id().equals("names")) {
            UiText.drawBox(ctx, row.label(), LABEL, cx + 22, ry, 150, ROW, -1, c(UiShaders.lerpColor(T1, T3, muted)));
            drawNames(ctx, cx + 278, ry + (ROW - 26) / 2);
            return;
        }
        var feature = Config.feature(row.id());
        boolean enabled = feature.isEnabled();
        action("feature:" + row.id(), row.label() + (enabled ? ", включено" : ", выключено"), cx + 20, ry, 260, ROW, () -> {
            feature.toggle();
            if (group.translation()) saveTranslationChange();
            else Config.saveConfig();
        });
        float p = drawSwitch(ctx, "switch:" + row.id(), cx + 278 - 36, ry + (ROW - 22) / 2, 36, 22, enabled, group.translation() && !Config.isTranslationOn());
        int base = UiShaders.lerpColor(T2, T1, p);
        UiText.drawBox(ctx, row.label(), LABEL, cx + 22, ry, 200, ROW, -1, c(UiShaders.lerpColor(base, T3, muted)));
    }

    private void drawNames(GuiGraphicsExtractor ctx, int right, int y) {
        String[] labels = {"Рус", "Англ"};
        int[] widths = new int[2];
        int total = 4;
        for (int i = 0; i < 2; i++) {
            widths[i] = UiText.width(ctx, labels[i], SMALL_MEDIUM) + 18;
            total += widths[i];
        }
        int x = right - total;
        UiShaders.fillRounded(ctx, x, y, total, 26, 8, c(0x4D000000));
        UiShaders.strokeRounded(ctx, x, y, total, 26, 8, 1, c(LINE));
        float sel = spring("names", Config.isQuestNamesRu() ? 0f : 1f, 16f);
        float pillX = x + 2 + sel * widths[0];
        float pillW = widths[0] + (widths[1] - widths[0]) * sel;
        UiShaders.shadow(ctx, pillX, y + 3, pillW, 22, 6, 2, c(0x66000000));
        UiShaders.fillRoundedGradient(ctx, pillX, y + 2, pillW, 22, 6, c(0xFF34352F), c(0xFF2B2C27));
        UiShaders.fillRounded(ctx, pillX + 5, y + 2, pillW - 10, 1, 0, c(0x14FFFFF0));
        int bx = x + 2;
        for (int i = 0; i < 2; i++) {
            boolean russian = i == 0;
            String id = russian ? "names:ru" : "names:en";
            action(id, "Названия квестов: " + (russian ? "русские" : "английские"), bx, y + 2, widths[i], 22, () -> {
                if (Config.isQuestNamesRu() == russian) return;
                Config.setQuestNamesRu(russian);
                ContentBookTranslator.clear();
                QuestNameTranslator.clearCache();
                GuiTranslator.clearCaches();
                saveTranslationChange();
            });
            boolean selected = Config.isQuestNamesRu() == russian;
            UiText.drawBox(ctx, labels[i], SMALL_MEDIUM, bx, y + 2, widths[i], 22, 0, c(selected || hovered(id) ? T1 : T3));
            bx += widths[i];
        }
    }

    private float drawSwitch(GuiGraphicsExtractor ctx, String id, float x, float y, float w, float h, boolean on, boolean dim) {
        float p = spring(id, on ? 1f : 0f, 14f);
        float r = h / 2f;
        boolean big = h >= 28f;
        if (!dim && p > 0.01f) UiShaders.shadow(ctx, x, y, w, h, r, big ? 22 : 12, c(UiShaders.scaleAlpha(big ? 0x4DB9D160 : 0x2EB9D160, p)));
        UiShaders.fillRoundedGradient(ctx, x, y, w, h, r, c(0xFF222320), c(0xFF2E2F2B));
        if (dim) UiShaders.fillRounded(ctx, x, y, w, h, r, c(UiShaders.scaleAlpha(0xFF4B5136, p)));
        else {
            UiShaders.fillRoundedGradient(ctx, x, y, w, h, r, c(UiShaders.scaleAlpha(LIME_HI, p)), c(UiShaders.scaleAlpha(LIME, p)));
            UiShaders.fillRounded(ctx, x + r, y, w - 2 * r, 1, 0, c(UiShaders.scaleAlpha(0x40FFFFFF, p)));
        }
        float inset = big ? 4f : 3f;
        float k = h - inset * 2f;
        float kx = x + inset + (w - inset * 2f - k) * p;
        UiShaders.shadow(ctx, kx, y + inset + 1, k, k, k / 2f, 3, c(0x73000000));
        int top = dim ? UiShaders.lerpColor(0xFFC4C3B8, 0xFF262920, p) : UiShaders.lerpColor(0xFFC4C3B8, 0xFF2A3112, p);
        int low = dim ? UiShaders.lerpColor(0xFF9F9E93, 0xFF262920, p) : UiShaders.lerpColor(0xFF9F9E93, LIME_INK, p);
        UiShaders.fillRoundedGradient(ctx, kx, y + inset, k, k, k / 2f, c(top), c(low));
        return p;
    }

    private int keyWidth(GuiGraphicsExtractor ctx, String label) {
        return Math.max(24, UiText.width(ctx, label, KEY) + 14);
    }

    private void drawKey(GuiGraphicsExtractor ctx, String label, int x, int y, boolean active) {
        int w = keyWidth(ctx, label);
        if (active) {
            float pulse = 0.5f + 0.5f * (float) Math.sin(clock * 5.7f);
            UiShaders.strokeRounded(ctx, x - 4, y - 4, w + 8, 30, 9, 3 + 2 * pulse, c(UiShaders.scaleAlpha(0x33B9D160, 1f - 0.6f * pulse)));
            UiShaders.fillRounded(ctx, x, y, w, 22, 6, c(LIME));
            UiText.drawBox(ctx, label, KEY, x, y, w, 22, 0, c(LIME_INK));
            return;
        }
        UiShaders.fillRounded(ctx, x, y + 1, w, 22, 6, c(0x80000000));
        UiShaders.fillRoundedGradient(ctx, x, y, w, 22, 6, c(0xFF2C2D29), c(0xFF242521));
        UiShaders.strokeRounded(ctx, x, y, w, 22, 6, 1, c(0xFF3B3D37));
        UiShaders.fillRounded(ctx, x + 5, y + 1, w - 10, 1, 0, c(0x14FFFFF0));
        UiText.drawBox(ctx, label, KEY, x, y, w, 22, 0, c(T1));
    }

    private void hoverOn(Row row, float x, float top, float bottom) {
        hoverId = row.id();
        hoverTitle = row.label();
        hoverTip = row.tip();
        hoverMore = row.more();
        hoverX = x - 4;
        hoverY = bottom + 6;
        hoverTop = top - 6;
    }

    private void drawTooltip(GuiGraphicsExtractor ctx, int windowX, int windowY, float shown) {
        if (shown <= 0.01f || tipId.isEmpty()) return;
        float saved = fade;
        fade = saved * shown;
        int w = 300;
        int inner = w - 26;
        List<String> first = wrap(ctx, hoverTip, TIP, inner);
        List<String> second = wrap(ctx, hoverMore, TIP, inner);
        int h = 11 + 18 + 4 + Math.round(first.size() * 18.5f) + (second.isEmpty() ? 0 : 6 + Math.round(second.size() * 18.5f)) + 12;
        int x = Math.round(Math.min(hoverX, windowX + W - w));
        boolean above = hoverY + h > windowY + H;
        int y = Math.round(above ? hoverTop - h : hoverY);
        var matrices = ctx.pose();
        matrices.pushMatrix();
        matrices.translate(0f, (above ? 4f : -4f) * (1f - shown));
        UiShaders.shadow(ctx, x, y + 14, w, h, 10, 32, c(0x80000000));
        UiShaders.fillRoundedGradient(ctx, x, y, w, h, 10, c(0xFF2F302B), c(0xFF292A26));
        UiShaders.strokeRounded(ctx, x, y, w, h, 10, 1, c(0x17FFFFF0));
        UiShaders.fillRounded(ctx, x + 10, y, w - 20, 1, 0, c(0x0FFFFFF0));
        UiText.drawBox(ctx, hoverTitle, TIP_HEAD, x + 13, y + 11, inner, 18, -1, c(T1));
        float ly = y + 11 + 18 + 4;
        for (String line : first) {
            UiText.drawBox(ctx, line, TIP, x + 13, Math.round(ly), inner, 18, -1, c(0xFFD2D0C5));
            ly += 18.5f;
        }
        ly += 6;
        for (String line : second) {
            UiText.drawBox(ctx, line, TIP, x + 13, Math.round(ly), inner, 18, -1, c(T2));
            ly += 18.5f;
        }
        matrices.popMatrix();
        fade = saved;
    }

    private void drawFocus(GuiGraphicsExtractor ctx) {
        if (!keyboardFocus) return;
        for (Action a : actions) {
            if (a.id().equals(focus)) UiShaders.strokeRounded(ctx, a.x() - 2, a.y() - 2, a.w() + 4, a.h() + 4, 10, 2, LIME);
        }
    }

    private static List<String> wrap(GuiGraphicsExtractor ctx, String text, UiText.Kind kind, int width) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty()) return lines;
        String line = "";
        for (String word : text.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && UiText.width(ctx, next, kind) > width) {
                lines.add(line);
                line = word;
            } else line = next;
        }
        if (!line.isEmpty()) lines.add(line);
        return lines;
    }

    private String checkedText() {
        long last = WynnRunicaClient.lastUpdateCheck;
        if (last == 0) return "";
        long minutes = (System.currentTimeMillis() - last) / 60000L;
        if (minutes < 1) return "проверено только что";
        if (minutes < 60) return "проверено " + minutes + " " + plural((int) minutes, "минуту", "минуты", "минут") + " назад";
        long hours = minutes / 60;
        return "проверено " + hours + " " + plural((int) hours, "час", "часа", "часов") + " назад";
    }

    private static String version() {
        return FabricLoader.getInstance().getModContainer("wynn_runica")
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("");
    }

    private static String number(int n) {
        return String.format(Locale.ROOT, "%,d", n).replace(',', ' ');
    }

    private static String plural(int n, String one, String few, String many) {
        int last = n % 10;
        int tens = n % 100;
        if (last == 1 && tens != 11) return one;
        if (last >= 2 && last <= 4 && (tens < 12 || tens > 14)) return few;
        return many;
    }

    private float spring(String id, float target, float rate) {
        float old = springs.getOrDefault(id, target);
        float next = old + (target - old) * (1f - (float) Math.exp(-dt * rate));
        if (Math.abs(next - target) < 0.002f) next = target;
        springs.put(id, next);
        return next;
    }

    private static float ease(float t) {
        if (t >= 1f) return 1f;
        float u = 1f - t;
        return 1f - u * u * u * u * u;
    }

    private int c(int argb) {
        return UiShaders.scaleAlpha(argb, fade);
    }

    private void action(String id, String label, float x, float y, float w, float h, Runnable run) {
        actions.add(new Action(id, label, x, y, w, h, run));
    }

    private boolean hovered(String id) {
        if (keyboardFocus) return false;
        for (int i = actions.size() - 1; i >= 0; i--) {
            Action a = actions.get(i);
            if (a.id().equals(id)) return a.contains(mx, my);
        }
        return false;
    }

    private boolean hoveredArea(float x, float y, float w, float h) {
        return !keyboardFocus && mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private String keyName(int index) {
        KeyMapping binding = WynnRunicaClient.keyBindings().get(index);
        return keyCaption(binding);
    }

    private String keyCaption(KeyMapping binding) {
        if (binding.isUnbound()) return "Нет";
        return switch (binding.saveString()) {
            case "key.keyboard.right.shift" -> "Правый Shift";
            case "key.keyboard.left.shift" -> "Левый Shift";
            default -> binding.getTranslatedKeyMessage().getString();
        };
    }

    private boolean keysModified() {
        for (KeyMapping key : WynnRunicaClient.keyBindings()) {
            if (!key.isDefault()) return true;
        }
        return false;
    }

    private void toggleMaster() {
        Config.setTranslationEnabled(!Config.isTranslationOn());
        saveTranslationChange();
    }

    private void saveTranslationChange() {
        Config.saveConfig();
        TranslationManager.refreshNpcs();
        GuiTranslator.refreshOpenScreen();
    }

    public void reload() {
        if (minecraft != null && !WynnRunicaClient.isReloadingTranslations())
            WynnRunicaClient.triggerLiveReloadFromGui(minecraft, status -> reloadNote = status);
    }

    @Override
    public void onClose() {
        if (capturing != null) {
            capturing = null;
            conflict = "";
        } else if (minecraft != null) {
            minecraft.gui.setScreen(parent);
        }
    }

    @Override
    public void mouseMoved(double x, double y) {
        keyboardFocus = false;
        if (!GuiShots.active()) forcedRow = -1;
        super.mouseMoved(x, y);
    }

    private void invoke(Action a, boolean keyboard) {
        if (!a.id().startsWith("key:")) {
            capturing = null;
            conflict = "";
        }
        focus = a.id();
        keyboardFocus = keyboard;
        a.run().run();
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f, 0.25f));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (!event.isLeftMouse() || canvas == null || layout == null) return super.mouseClicked(event, doubled);
        double x = canvas.logical(event.x()) / layout.scale();
        double y = canvas.logical(event.y()) / layout.scale();
        for (int i = actions.size() - 1; i >= 0; i--) {
            Action a = actions.get(i);
            if (a.contains(x, y)) {
                invoke(a, false);
                return true;
            }
        }
        return super.mouseClicked(event, doubled);
    }

    private int focusedIndex() {
        for (int i = 0; i < actions.size(); i++) if (actions.get(i).id().equals(focus)) return i;
        return -1;
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput builder) {
        super.updateNarrationState(builder);
        int i = focusedIndex();
        if (i >= 0) builder.nest().add(NarratedElementType.TITLE, Component.literal(actions.get(i).label()));
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        int key = input.key();
        if (capturing != null) return capture(input);
        if (key == InputConstants.KEY_ESCAPE) { onClose(); return true; }
        if (actions.isEmpty()) return super.keyPressed(input);
        int index = focusedIndex();
        if (key == InputConstants.KEY_TAB || key == InputConstants.KEY_DOWN || key == InputConstants.KEY_UP) {
            boolean back = key == InputConstants.KEY_UP || (key == InputConstants.KEY_TAB && (input.modifiers() & InputConstants.MOD_SHIFT) != 0);
            int next = index < 0 ? (back ? actions.size() - 1 : 0) : Math.floorMod(index + (back ? -1 : 1), actions.size());
            focus = actions.get(next).id();
            keyboardFocus = true;
            triggerImmediateNarration(false);
            return true;
        }
        if (index >= 0 && (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_SPACE || key == InputConstants.KEY_NUMPADENTER)) {
            invoke(actions.get(index), true);
            return true;
        }
        return super.keyPressed(input);
    }

    private boolean capture(KeyEvent input) {
        int key = input.key();
        if (key == InputConstants.KEY_ESCAPE) { onClose(); return true; }
        InputConstants.Key bound = key == InputConstants.KEY_DELETE || key == InputConstants.KEY_BACKSPACE ? InputConstants.UNKNOWN : InputConstants.getKey(input);
        capturedKey = key;
        if (!bound.equals(InputConstants.UNKNOWN)) {
            for (KeyMapping other : minecraft.options.keyMappings) {
                if (other != capturing && other.matches(input)) {
                    conflict = "Клавиша " + bound.getDisplayName().getString() + " уже занята: " + Component.translatable(other.getName()).getString();
                    return true;
                }
            }
        }
        capturing.setKey(bound);
        saveKeys();
        return true;
    }

    private void saveKeys() {
        capturing = null;
        conflict = "";
        KeyMapping.resetMapping();
        minecraft.options.save();
    }

    public boolean suppressesShortcuts() {
        int unknown = InputConstants.UNKNOWN.getValue();
        if (capturedKey != unknown && !InputConstants.isKeyDown(capturedKey))
            capturedKey = unknown;
        return capturing != null || capturedKey != unknown;
    }
}
