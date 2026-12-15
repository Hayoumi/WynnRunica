package com.WynnRunica.mixin;

import com.WynnRunica.Config;
import com.WynnRunica.NameplateStyler;
import com.WynnRunica.NpcNameResolver;
import com.WynnRunica.NpcNameplateCapture;
import com.WynnRunica.TextEmojiUtils;
import com.WynnRunica.TranslationManager;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Display.TextDisplay.class)
public abstract class NpcNameRendererMixin implements TranslationManager.NpcRefreshable {

    @Unique
    private Component wr$lastCapture;
    @Unique
    private Component wr$translationSource;
    @Unique
    private Component wr$translationResult;

    @Shadow
    protected abstract void updateRenderSubState(boolean interpolate, float lerpProgress);

    @Override
    public void wr$refresh() {
        wr$translationSource = null;
        wr$translationResult = null;
        this.updateRenderSubState(false, 0.0f);
    }

    @Shadow
    private Component getText() {
        throw new AssertionError();
    }

    @Redirect(method = {"createFreshTextRenderState", "createInterpolatedTextRenderState"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Display$TextDisplay;getText()Lnet/minecraft/network/chat/Component;"))
    private Component wr$shownText(Display.TextDisplay self) {
        Component text = getText();
        if (text == null) return null;
        if (Config.isEnabled("Отправка строк") && text != wr$lastCapture) {
            wr$lastCapture = text;
            Component[] parts = NameplateStyler.splitTail(text);
            if (parts == null || NpcNameResolver.resolveNameplate(parts[0].getString()) == null) {
                NpcNameplateCapture.record(text);
            }
        }
        if (!Config.isEnabled(NameplateStyler.isMob(text) || wr$aboveCreature() ? "Имена NPC" : "Надписи в мире")) return text;
        if (text != wr$translationSource) {
            wr$translationSource = text;
            wr$translationResult = NameplateStyler.translatePills(translateText(text));
        }
        return wr$translationResult;
    }

    @Unique
    private long wr$kindCheckedAt;
    @Unique
    private boolean wr$aboveCreature;

    @Unique
    private boolean wr$aboveCreature() {
        long now = System.currentTimeMillis();
        if (now - wr$kindCheckedAt < 1000) return wr$aboveCreature;
        wr$kindCheckedAt = now;
        Entity self = (Entity) (Object) this;
        Entity localPlayer = Minecraft.getInstance().player;
        AABB below = new AABB(self.getX() - 0.6, self.getY() - 3.2, self.getZ() - 0.6,
                self.getX() + 0.6, self.getY() + 0.2, self.getZ() + 0.6);
        wr$aboveCreature = self.isPassenger() || !self.level().getEntities(self, below,
                entity -> entity instanceof LivingEntity && !(entity instanceof ArmorStand)
                        && entity != localPlayer).isEmpty();
        return wr$aboveCreature;
    }

    private Component translateText(Component text) {
        if (text == null) return null;
        Component whole = translateWhole(text);
        if (whole != text) return whole;
        Component[] parts = NameplateStyler.splitTail(text);
        if (parts == null) return text;
        Component name = translateWhole(parts[0]);
        if (name == parts[0]) return text;
        return Component.empty().append(name).append(parts[1]);
    }

    private Component translateWhole(Component text) {
        var extracted = TextEmojiUtils.extract(text);
        String complete = NpcNameResolver.resolveNameplate(text.getString());
        Component shaped = complete == null ? null : NameplateStyler.apply(text, complete);
        if (shaped != null) return shaped;
        if (complete != null && (extracted.icons.isEmpty()
                || (complete.length() - complete.replace("<em>", "").length()) / 4 == extracted.icons.size())) {
            if (extracted.key.startsWith("<em>\n") && complete.startsWith("<em>")
                    && !complete.startsWith("<em>\n")) {
                complete = "<em>\n" + complete.substring(4).stripLeading();
            }
            return TextEmojiUtils.rebuild(complete, extracted.icons, extracted.contentStyle);
        }
        boolean[] modified = {false};
        Component translated = translateNode(text, modified);
        return modified[0] ? translated : text;
    }

    private Component translateNode(Component text, boolean[] modified) {
        if (text == null) return null;
        ComponentContents content = text.getContents();
        ComponentContents newContent = content;
        if (content instanceof PlainTextContents plain) {
            String str = plain.text();
            String replaced = NpcNameResolver.resolve(str);
            if (replaced != null && !replaced.equals(str)) {
                newContent = PlainTextContents.create(replaced.replaceAll("§#[0-9a-fA-F]{6}", ""));
                modified[0] = true;
            }
        }
        MutableComponent result = MutableComponent.create(newContent).setStyle(text.getStyle());
        for (Component sibling : text.getSiblings()) {
            result.append(translateNode(sibling, modified));
        }
        return result;
    }
}
