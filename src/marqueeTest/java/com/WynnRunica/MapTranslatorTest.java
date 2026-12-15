package com.WynnRunica;

import java.nio.file.Path;

public final class MapTranslatorTest {
    public static void main(String[] args) {
        try {
            int broken = TranslationLoader.loadAll(Path.of("src/main/resources"));
            check(broken == 0, "expected 0 broken files, got " + broken);
            check(MapTranslator.size() >= 600, "expected >= 600 map entries, got " + MapTranslator.size());

            MapTranslator.setEnabledForTest(true);
            check("Провинция Винн".equals(MapTranslator.translateLabel("The Province of Wynn")),
                    "province mismatch: " + MapTranslator.translateLabel("The Province of Wynn"));
            check("Детлас".equals(MapTranslator.translateLabel("Detlas")),
                    "city mismatch: " + MapTranslator.translateLabel("Detlas"));
            check("Идентификатор предметов".equals(MapTranslator.translatePoiName("Item Identifier")),
                    "service mismatch: " + MapTranslator.translatePoiName("Item Identifier"));
            check("Быстрое перемещение: Детлас".equals(MapTranslator.translatePoiName("Fast Travel: Detlas")),
                    "fast travel mismatch: " + MapTranslator.translatePoiName("Fast Travel: Detlas"));
            check("[Ур. 45]".equals(MapTranslator.translateLabel("[Lv. 45]")),
                    "level mismatch: " + MapTranslator.translateLabel("[Lv. 45]"));
            check("Unknown Custom Label".equals(MapTranslator.translateLabel("Unknown Custom Label")),
                    "unknown label should stay unchanged");

            MapTranslator.setEnabledForTest(false);
            check("Detlas".equals(MapTranslator.translateLabel("Detlas")),
                    "disabled translation must keep original");
            System.out.println("MapTranslatorTest: all checks passed (" + MapTranslator.size() + " entries)");
        } finally {
            MapTranslator.resetForTest();
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
