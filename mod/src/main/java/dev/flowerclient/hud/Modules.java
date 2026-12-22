package dev.flowerclient.hud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.flowerclient.cosmetics.CosmeticsScreen;
import dev.flowerclient.screen.FlowerScreen;
import dev.flowerclient.screen.HudEditorScreen;
import dev.flowerclient.ui.A;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Stream;

/** Every module, its saved state (config/flowerclient/modules.json) and the switchable HUD profiles. */
public final class Modules {
    private Modules() {}

    public static final List<Module> ALL = new ArrayList<>();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    // ================================================================ text readouts

    /** Icon, value and what it's measured in. The value is worked out ten times a second, not every frame. */
    static class Text extends Module {
        private final String unit, example;
        private final Function<Minecraft, String> value;
        private String cached = "";
        private long at;
        Text(String id, String name, String desc, Group g, boolean on, String unit, String example, Function<Minecraft, String> value) {
            super(id, name, desc, g, on);
            this.unit = unit; this.example = example; this.value = value;
        }
        @Override public boolean isHud() { return true; }
        private String v(Minecraft mc) {
            if (sample || mc.player == null || mc.level == null) return example;
            long now = System.currentTimeMillis();
            if (now - at > 100) { at = now; try { cached = value.apply(mc); } catch (RuntimeException e) { cached = "-"; } }
            return cached;
        }
        private String u(String v) { return !v.isEmpty() && Character.isDigit(v.charAt(0)) ? unit : ""; } // "Singleplayer" isn't in ms
        @Override public int width(Minecraft mc) { String v = v(mc); int w = lineW(mc, v, u(v)); return sample ? w : Math.round(A.to("wide-" + id, w, 22)); }
        @Override public void render(GuiGraphics g, Minecraft mc, long now) { String v = v(mc); line(g, mc, id, v, u(v)); }
    }

    // ================================================================ PvP

    static class TargetHud extends Module {
        TargetHud() {
            super("target", "Target HUD", "Shows the health and armor of who you're fighting. Some servers don't allow this, so check their rules.", Group.PVP, false);
            opt("hide", "Hide after", 5, 1, 15, 1, "s");
            opt("mobs", "Show mobs too", 0, 0, 1, 1, "");
            plain(A.BERRY);
        }
        @Override public boolean isHud() { return true; }
        @Override public float[] home() { return new float[]{0.5f, 0.5f, 100, 46}; }
        @Override protected float[] was() { return new float[]{0.5f, 0.5f, 92, 44}; }
        @Override public int width(Minecraft mc) { return 152; }
        @Override public int height(Minecraft mc) { return 42; }
        @Override public boolean visible(Minecraft mc, long now) {
            LivingEntity t = Combat.target;
            return t != null && now - Combat.targetAt < opts.get(0).value * 1000 && (opts.get(1).on() || t instanceof net.minecraft.world.entity.player.Player);
        }
        @Override public void render(GuiGraphics g, Minecraft mc, long now) {
            LivingEntity t = Combat.target;
            boolean ex = sample || t == null;
            String name = ex ? "Opponent" : t.getName().getString();
            float hp = ex ? 14.5f : t.getHealth() + t.getAbsorptionAmount(), max = ex ? 20 : Math.max(1, t.getMaxHealth()), f = hp / max;
            // their face, flashing when they're hurt. Mobs get a heart
            float hurt = ex ? 0 : t.hurtTime / 10f;
            A.px(g, 5, 5, 37, 37, A.mix(0x60050A22, color, hurt));
            net.minecraft.world.entity.player.PlayerSkin skin = ex ? (mc.player != null ? mc.player.getSkin() : null) : t instanceof net.minecraft.client.player.AbstractClientPlayer pl ? pl.getSkin() : null;
            if (skin != null) net.minecraft.client.gui.components.PlayerFaceRenderer.draw(g, skin, 9, 9, 24);
            else { float beat = 20 + (float) Math.max(0, Math.sin(now / 260.0)) * 1.6f; A.icon(g, "heart", 21 - beat / 2, 21 - beat / 2, beat, hurt > .3f ? A.WHITE : color); }
            String h = String.format(Locale.ROOT, "%.1f", hp);
            int hw = tw(mc, h);
            while (name.length() > 3 && tw(mc, name) > 86 - hw) name = name.substring(0, name.length() - 1);
            text(g, mc, name, 43, 6, A.WHITE);
            text(g, mc, h, 146 - hw, 6, A.WHITE); A.icon(g, "heart", 136 - hw, 6, 8, color);
            // health glides down, with the part just lost left behind in white for a moment
            String who = ex ? "target-example" : "target-" + t.getId();
            float front = A.to(who, f, 18), trail = Math.max(front, A.to(who + "-lost", f, 3.2f));
            if (trail > front + .003f) { A.meter(g, 43, 18, 103, 7, trail, 0xF0FFFFFF, 0x70050A22); A.meter(g, 43, 18, 103, 7, front, color, 0); }
            else A.meter(g, 43, 18, 103, 7, front, color, 0x70050A22);
            String left;
            if (ex) left = "81%";
            else {
                float sum = 0; int n = 0;
                for (EquipmentSlot s : ARMOR) { ItemStack st = t.getItemBySlot(s); if (!st.isEmpty() && st.isDamageableItem()) { sum += 1f - st.getDamageValue() / (float) st.getMaxDamage(); n++; } }
                left = n == 0 ? "No armor" : Math.round(sum / n * 100) + "%";
            }
            A.icon(g, "armor", 42, 28, 10, A.SOFT); text(g, mc, left, 54, 29, A.SOFT);
            int pops = ex ? 1 : Combat.pops(t);
            if (pops > 0) { String p = String.valueOf(pops); int px = 146 - tw(mc, p); text(g, mc, p, px, 29, A.GOLD); small(g, TOTEM, px - 13, 27, .7f); }
        }
    }

    private static final ItemStack TOTEM = new ItemStack(Items.TOTEM_OF_UNDYING);
    /** An item drawn at part of its usual size. */
    static void small(GuiGraphics g, ItemStack st, float x, float y, float k) { g.pose().pushMatrix(); g.pose().translate(x, y); g.pose().scale(k, k); g.renderItem(st, 0, 0); g.pose().popMatrix(); }

    static class Reach extends Module {
        Reach() { super("reach", "Reach display", "How far away your last hit landed.", Group.PVP, true); opt("hide", "Hide after", 3, 1, 15, 1, "s"); }
        @Override public boolean isHud() { return true; }
        @Override public float[] home() { return new float[]{0.5f, 0.5f, -78, 26}; }
        @Override protected float[] was() { return new float[]{0.5f, 0.5f, -72, 22}; }
        private String s() { return String.format(Locale.ROOT, "%.2f", sample ? 2.84 : Combat.reach); }
        @Override public int width(Minecraft mc) { return lineW(mc, s(), "blocks"); }
        @Override public boolean visible(Minecraft mc, long now) { return now - Combat.hitAt < opts.get(0).value * 1000; }
        @Override public void render(GuiGraphics g, Minecraft mc, long now) { line(g, mc, id, s(), "blocks"); }
    }

    static class Combo extends Module {
        Combo() { super("combo", "Combo counter", "Hits you've landed in a row without being hit back.", Group.PVP, true); opt("hide", "Hide after", 3, 1, 15, 1, "s"); opt("from", "Show from", 2, 1, 5, 1, ""); }
        @Override public boolean isHud() { return true; }
        @Override public float[] home() { return new float[]{0.5f, 0.5f, -78, 0}; }
        @Override protected float[] was() { return new float[]{0.5f, 0.5f, -72, 0}; }
        private int n() { return sample ? 7 : Combat.combo; }
        private String unit() { return n() == 1 ? "hit" : "hits"; }
        @Override public int width(Minecraft mc) { return 30 + Math.round(tw(mc, "" + n()) * 1.7f) + tw(mc, unit()); }
        @Override public int height(Minecraft mc) { return 26; }
        @Override public boolean visible(Minecraft mc, long now) { return Combat.combo >= opts.get(1).value && now - Combat.comboAt < opts.get(0).value * 1000; }
        @Override public void render(GuiGraphics g, Minecraft mc, long now) {
            // each hit punches the number up, brighter, and it settles. The line underneath is the time left to land the next one
            float kick = sample ? 0 : Math.max(0, 1 - (now - Combat.comboAt) / 260f), k = 1.7f * (1 + kick * kick * .4f), w = tw(mc, "" + n()), fire = 15 + kick * 4;
            A.icon(g, "combo", 13 - fire / 2, 11 - fire / 2, fire, A.mix(color, A.WHITE, kick * .6f));
            g.pose().pushMatrix(); g.pose().translate(22 + w * .85f, 11.5f); g.pose().scale(k, k); g.pose().translate(-w / 2f, -4);
            text(g, mc, "" + n(), 0, 0, A.mix(A.WHITE, color, kick));
            g.pose().popMatrix();
            text(g, mc, unit(), 25 + Math.round(w * 1.7f), 10, A.SOFT);
            A.meter(g, 6, 21, width(mc) - 12, 2, sample ? .7f : 1 - (now - Combat.comboAt) / (opts.get(0).value * 1000), color, 0x40FFFFFF);
        }
    }

    static class Pops extends Module {
        Pops() { super("pops", "Totem pops", "Totems used by you and by who you're fighting.", Group.PVP, true); }
        @Override public boolean isHud() { return true; }
        @Override public float[] home() { return new float[]{0.5f, 0.5f, -78, 46}; }
        @Override protected float[] was() { return new float[]{0.5f, 0.5f, -72, 40}; }
        private String you(Minecraft mc) { return sample ? "0" : "" + Combat.pops(mc.player); }
        private String them() { return sample ? "1" : "" + Combat.pops(Combat.target); }
        @Override public int width(Minecraft mc) { return 38 + tw(mc, "You") + tw(mc, "Them") + tw(mc, you(mc)) + tw(mc, them()); }
        @Override public boolean visible(Minecraft mc, long now) { return Combat.pops(mc.player) > 0 || Combat.pops(Combat.target) > 0; }
        @Override public void render(GuiGraphics g, Minecraft mc, long now) {
            small(g, TOTEM, 3, 2, .8f);
            int x = 18;
            text(g, mc, "You", x, 5, A.SOFT); x += tw(mc, "You") + 3; text(g, mc, you(mc), x, 5, A.WHITE); x += tw(mc, you(mc)) + 8;
            text(g, mc, "Them", x, 5, A.SOFT); x += tw(mc, "Them") + 3; text(g, mc, them(), x, 5, color);
        }
    }

    static class HitColor extends Module {
        HitColor() { super("hitcolor", "Hit color", "The color players and mobs flash when they're hurt.", Group.PVP, false); opt("strength", "Strength", 70, 10, 100, 5, "%"); plain(A.BERRY); }
        @Override public boolean hasColor() { return true; }
        @Override public void changed() { HitTint.dirty = true; }
    }

    static class Crosshair extends Module {
        Crosshair() {
            super("crosshair", "Crosshair", "Your own crosshair, with an attack cooldown bar under it.", Group.PVP, false);
            opt("len", "Length", 4, 1, 12, 1, "px"); opt("gap", "Gap", 2, 0, 8, 1, "px"); opt("thick", "Thickness", 1, 1, 4, 1, "px");
            opt("dot", "Center dot", 0, 0, 1, 1, ""); opt("outline", "Outline", 1, 0, 1, 1, "");
            plain(A.WHITE);
        }
        @Override public boolean hasColor() { return true; }
        void draw(GuiGraphics g, int cx, int cy) {
            int L = (int) opts.get(0).value, G = (int) opts.get(1).value, T = (int) opts.get(2).value, a = T / 2, b = T - a;
            int[][] r = {{cx - a, cy - G - L - a, cx + b, cy - G - a}, {cx - a, cy + G + b, cx + b, cy + G + L + b}, {cx - G - L - a, cy - a, cx - G - a, cy + b}, {cx + G + b, cy - a, cx + G + L + b, cy + b}, {cx - a, cy - a, cx + b, cy + b}};
            int n = opts.get(3).on() ? 5 : 4;
            if (opts.get(4).on()) for (int i = 0; i < n; i++) g.fill(r[i][0] - 1, r[i][1] - 1, r[i][2] + 1, r[i][3] + 1, 0xB0000000);
            for (int i = 0; i < n; i++) g.fill(r[i][0], r[i][1], r[i][2], r[i][3], color);
        }
        @Override public int width(Minecraft mc) { return 31; }
        @Override public int height(Minecraft mc) { return 31; }
    }

    public static void crosshairPreview(GuiGraphics g, int x, int y) { crosshair.draw(g, x, y); }

    /** Draws the custom crosshair. False means vanilla should draw its own. */
    public static boolean drawCrosshair(GuiGraphics g, Minecraft mc) {
        if (crosshair == null || !crosshair.enabled || mc.player == null || !mc.options.getCameraType().isFirstPerson() || mc.player.isSpectator()) return false;
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        crosshair.draw(g, cx, cy);
        float s = mc.player.getAttackStrengthScale(0f);
        if (s < 1f) A.meter(g, cx - 9, cy + 12, 19, 3, s, crosshair.color, 0x90050A22);
        return true;
    }

    static class Cps extends Module {
        private final ArrayDeque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
        Cps() { super("cps", "CPS", "Clicks per second, left and right.", Group.PVP, true); }
        void click(int button) { (button == 0 ? left : right).add(System.currentTimeMillis()); }
        private String s() {
            if (sample) return "9  |  2";
            long now = System.currentTimeMillis();
            while (!left.isEmpty() && now - left.peekFirst() > 1000) left.pollFirst();
            while (!right.isEmpty() && now - right.peekFirst() > 1000) right.pollFirst();
            return left.size() + "  |  " + right.size();
        }
        @Override public boolean isHud() { return true; }
        @Override public int width(Minecraft mc) { return lineW(mc, s(), "CPS"); }
        @Override public void render(GuiGraphics g, Minecraft mc, long now) { line(g, mc, id, s(), "CPS"); }
    }

    static class Keystrokes extends Module {
        Keystrokes() { super("keystrokes", "Keystrokes", "WASD, jump and mouse buttons as you press them.", Group.PVP, true); plain(A.GO); }
        @Override public boolean isHud() { return true; }
        @Override public float[] home() { return new float[]{0, 0.5f, 4, 10}; }
        @Override public int width(Minecraft mc) { return 61; }
        @Override public int height(Minecraft mc) { return 69; }
        @Override protected void background(GuiGraphics g, Minecraft mc) {} // every key has its own
        @Override public void render(GuiGraphics g, Minecraft mc, long now) {
            var o = mc.options;
            key(g, mc, 21, 0, 19, 19, "W", o.keyUp); key(g, mc, 0, 21, 19, 19, "A", o.keyLeft); key(g, mc, 21, 21, 19, 19, "S", o.keyDown); key(g, mc, 42, 21, 19, 19, "D", o.keyRight);
            key(g, mc, 0, 42, 29, 15, "LMB", o.keyAttack); key(g, mc, 31, 42, 30, 15, "RMB", o.keyUse); key(g, mc, 0, 59, 61, 10, "", o.keyJump);
        }
        private void key(GuiGraphics g, Minecraft mc, int x, int y, int w, int h, String s, KeyMapping k) {
            boolean down = sample ? s.equals("W") || s.equals("LMB") : k.isDown();
            float p = A.to((sample ? "sample-" : "press-") + s, down ? 1 : 0, down ? 45 : 14); // down at once, up softly
            g.pose().pushMatrix(); g.pose().translate(0, p); // it sinks a little, like a real key
            pane(g, x, y, w, h);
            if (p > .02f) { A.shade(g, x, y, x + w, y + h, 6, A.a(color, p * .5f)); A.px(g, x, y, x + w, y + h, A.a(color, p)); A.edge(g, x, y, x + w, y + h, A.a(0x90FFFFFF, p)); }
            int ink = A.mix(A.WHITE, A.on(color), p);
            if (s.isEmpty()) A.px(g, x + 18, y + 4, x + w - 18, y + 6, ink);
            else text(g, mc, s, x + (w - tw(mc, s)) / 2 + (mono ? 0 : 1), y + h / 2 - 4, ink);
            g.pose().popMatrix();
        }
    }

    static class Counter extends Module {
        private static final Item[] ITEMS = {Items.TOTEM_OF_UNDYING, Items.ENDER_PEARL, Items.GOLDEN_APPLE, Items.END_CRYSTAL};
        private final int[] n = new int[ITEMS.length];
        private ItemStack[] icons;
        Counter() { super("counter", "Item counter", "Totems, pearls, golden apples and crystals you're carrying.", Group.PVP, false); }
        @Override public boolean isHud() { return true; }
        @Override public float[] home() { return new float[]{1, 1, -4, -4}; }
        @Override public int width(Minecraft mc) { return 4 + ITEMS.length * 24; }
        @Override public int height(Minecraft mc) { return 33; }
        @Override public void tick(Minecraft mc) {
            if (mc.player == null) return;
            var inv = mc.player.getInventory();
            for (int k = 0; k < ITEMS.length; k++) { n[k] = 0; for (int i = 0; i < inv.getContainerSize(); i++) { ItemStack s = inv.getItem(i); if (s.is(ITEMS[k])) n[k] += s.getCount(); } }
        }
        @Override public void render(GuiGraphics g, Minecraft mc, long now) {
            if (icons == null) { icons = new ItemStack[ITEMS.length]; for (int i = 0; i < icons.length; i++) icons[i] = new ItemStack(ITEMS[i]); }
            for (int i = 0; i < ITEMS.length; i++) {
                int c = sample ? new int[]{3, 11, 6, 24}[i] : n[i];
                int x = 4 + i * 24; String n = String.valueOf(c);
                A.px(g, x, 4, x + 20, 21, 0x24FFFFFF);
                g.renderItem(icons[i], x + 2, 4);
                if (c == 0) A.px(g, x, 4, x + 20, 21, 0xB00E173C); // none left
                float pop = sample ? 0 : Math.abs(A.to("count-" + i, c, 9) - c), k = 1 + Math.min(.35f, pop * .5f);
                g.pose().pushMatrix(); g.pose().translate(x + 10, 26.5f); g.pose().scale(k, k); text(g, mc, n, -tw(mc, n) / 2, -4, c == 0 ? 0xFF8391BE : pop > .05f ? color : A.WHITE); g.pose().popMatrix();
            }
        }
    }

    static class Armor extends Module {
        Armor() { super("armor", "Armor status", "Your armor and held item with what's left of them.", Group.PVP, true); plain(A.ICE); }
        @Override public boolean isHud() { return true; }
        @Override public float[] home() { return new float[]{1, 0.5f, -4, 30}; }
        private List<ItemStack> kept = List.of();
        private long keptAt = -1;
        private List<ItemStack> items(Minecraft mc) {
            if (sample || mc.player == null) return read(mc);
            long now = System.nanoTime() / 50_000_000L; // 20 times a second, like the game itself
            if (now != keptAt) { keptAt = now; kept = read(mc); }
            return kept;
        }
        private List<ItemStack> read(Minecraft mc) {
            List<ItemStack> l = new ArrayList<>();
            if (sample || mc.player == null) { for (Item i : new Item[]{Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS}) l.add(new ItemStack(i)); return l; }
            for (EquipmentSlot s : ARMOR) { ItemStack st = mc.player.getItemBySlot(s); if (!st.isEmpty()) l.add(st); }
            ItemStack hand = mc.player.getItemBySlot(EquipmentSlot.MAINHAND);
            if (hand.isDamageableItem()) l.add(hand);
            return l;
        }
        @Override public int width(Minecraft mc) { return 64; }
        @Override public int height(Minecraft mc) { return 4 + 19 * Math.max(1, items(mc).size()); }
        @Override public boolean visible(Minecraft mc, long now) { return !items(mc).isEmpty(); }
        @Override public void render(GuiGraphics g, Minecraft mc, long now) {
            int y = 3, i = 0;
            for (ItemStack st : items(mc)) {
                g.renderItem(st, 4, y);
                boolean wears = st.isDamageableItem();
                float f = sample ? new float[]{.9f, .7f, .82f, .35f}[Math.min(3, i)] : wears ? 1f - st.getDamageValue() / (float) st.getMaxDamage() : 1f;
                boolean low = f < .15f;
                int c = low ? A.mix(A.BERRY, A.WHITE, .4f + .4f * (float) Math.sin(now / 140.0)) : f < .4f ? 0xFFFF9A5C : color;
                text(g, mc, Math.round(f * 100) + "%", 24, y + 2, low ? c : A.WHITE);
                A.meter(g, 24, y + 12, 34, 3, sample ? f : A.to("armor-" + i, f, 10), c, 0x40FFFFFF);
                y += 19; i++;
            }
        }
    }

    static class Effects extends Module {
        Effects() { super("effects", "Potion effects", "Active effects with time left. Takes the place of Minecraft's own icons.", Group.HUD, true); }
        private record Row(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect, String name, String time, boolean ending) {}
        @Override public boolean isHud() { return true; }
        @Override public float[] home() { return new float[]{1, 0, -4, 4}; }
        @Override protected float[] was() { return new float[]{1, 0, -4, 28}; }
        private List<Row> kept = List.of();
        private long keptAt = -1;
        private List<Row> rows(Minecraft mc) {
            if (sample || mc.player == null) return read(mc);
            long now = System.nanoTime() / 50_000_000L;
            if (now != keptAt) { keptAt = now; kept = read(mc); }
            return kept;
        }
        private List<Row> read(Minecraft mc) {
            List<Row> r = new ArrayList<>();
            if (sample || mc.player == null) { r.add(new Row(net.minecraft.world.effect.MobEffects.STRENGTH, "Strength II", "1:12", false)); r.add(new Row(net.minecraft.world.effect.MobEffects.SPEED, "Speed II", "0:48", false)); return r; }
            for (MobEffectInstance e : mc.player.getActiveEffects()) {
                String n = e.getEffect().value().getDisplayName().getString();
                int a = e.getAmplifier();
                if (a > 0) n += " " + (a < 5 ? new String[]{"", "II", "III", "IV", "V"}[a] : String.valueOf(a + 1));
                int s = e.getDuration() / 20;
                r.add(new Row(e.getEffect(), n, e.isInfiniteDuration() ? "on" : s / 60 + ":" + String.format("%02d", s % 60), !e.isInfiniteDuration() && s < 10));
            }
            return r;
        }
        @Override public int width(Minecraft mc) { int w = 40; for (Row r : rows(mc)) w = Math.max(w, tw(mc, r.name) + tw(mc, r.time) + 38); return w; }
        @Override public int height(Minecraft mc) { return 3 + 17 * Math.max(1, rows(mc).size()); }
        @Override public boolean visible(Minecraft mc, long now) { return !mc.player.getActiveEffects().isEmpty(); }
        @Override public void render(GuiGraphics g, Minecraft mc, long now) {
            int y = 3, w = width(mc);
            for (Row r : rows(mc)) {
                g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, net.minecraft.client.gui.Gui.getMobEffectSprite(r.effect), 4, y, 14, 14);
                text(g, mc, r.name, 22, y + 3, A.WHITE);
                text(g, mc, r.time, w - 7 - tw(mc, r.time), y + 3, r.ending ? A.mix(A.BERRY, A.WHITE, .4f + .4f * (float) Math.sin(now / 140.0)) : color);
                y += 17;
            }
        }
    }
    /** True while our own effect list is on, so Minecraft's icons don't show it twice. */
    public static boolean ownEffects() { Module m = get("effects"); return m != null && m.enabled; }

    static class Sprint extends Module {
        Sprint() { super("togglesprint", "Toggle sprint", "Always sprint when you walk forward.", Group.UTILITY, true); }
        @Override public void tick(Minecraft mc) { if (mc.player != null && mc.screen == null) mc.options.keySprint.setDown(true); }
        @Override public void changed() { if (!enabled) Minecraft.getInstance().options.keySprint.setDown(false); }
    }

    static class ZoomModule extends Module {
        ZoomModule() { super("zoom", "Zoom", "Hold C to zoom in. Change the key in Minecraft's Controls.", Group.UTILITY, true); opt("power", "Zoom", 4, 2, 10, 1, "x"); }
    }

    /** Shows Flower on your own Discord profile. Talks only to the Discord app on this PC. */
    static class Discord extends Module {
        private final dev.flowerclient.integration.DiscordRPC rpc = new dev.flowerclient.integration.DiscordRPC();
        private String startedWith = "";
        private int wait;
        Discord() { super("discord", "Discord presence", "Shows Flower on your Discord profile. Needs an application ID from the launcher's Settings.", Group.UTILITY, false); }
        @Override public void changed() { if (!enabled) { rpc.stop(); startedWith = ""; } }
        @Override public void tick(Minecraft mc) {
            if (wait-- > 0) return;
            wait = 100;
            String id = "";
            try { id = JsonParser.parseString(Files.readString(FabricLoader.getInstance().getConfigDir().resolve("flowerclient.json"))).getAsJsonObject().get("discordAppId").getAsString(); } catch (Exception e) { /* none set */ }
            if (!id.matches("\\d{15,22}")) { if (!startedWith.isEmpty()) { rpc.stop(); startedWith = ""; } return; }
            if (!id.equals(startedWith)) { rpc.start(id); startedWith = id; }
            String where = mc.level == null ? "" : switch (mc.level.dimension().identifier().getPath()) { case "overworld" -> "Overworld"; case "the_nether" -> "The Nether"; case "the_end" -> "The End"; default -> ""; };
            rpc.setPresence(mc.level == null ? "In the menus" : mc.getCurrentServer() != null ? "On a server" : "Singleplayer", where);
        }
    }

    // ================================================================ registry

    static Cps cps;
    static Module zoom;
    static Crosshair crosshair;
    static HitColor hitColor;

    public static void init() {
        ALL.clear();
        ALL.add(new TargetHud());
        ALL.add(new Reach());
        ALL.add(new Combo());
        ALL.add(new Pops());
        ALL.add(hitColor = new HitColor());
        ALL.add(crosshair = new Crosshair());
        ALL.add(cps = new Cps());
        ALL.add(new Keystrokes());
        ALL.add(new Counter());
        ALL.add(new Armor());
        ALL.add(new Text("fps", "FPS", "How smooth the game is running. Higher is better.", Module.Group.HUD, true, "FPS", "240", mc -> String.valueOf(mc.getFps())));
        ALL.add(new Text("ping", "Ping", "Your delay to the server. Lower is better.", Module.Group.HUD, true, "ms", "41", Modules::ping));
        ALL.add(new Text("coords", "Coordinates", "Where you are, in blocks.", Module.Group.HUD, true, "", "12  64  -208", mc -> mc.player.getBlockX() + "  " + mc.player.getBlockY() + "  " + mc.player.getBlockZ()));
        ALL.add(new Text("direction", "Direction", "The way you're facing.", Module.Group.HUD, false, "", "North", Modules::facing));
        ALL.add(new Text("speed", "Speed", "How fast you're moving, in blocks per second.", Module.Group.HUD, false, "blocks/s", "5.6",
            mc -> String.format(Locale.ROOT, "%.1f", Math.hypot(mc.player.getX() - mc.player.xo, mc.player.getZ() - mc.player.zo) * 20)));
        ALL.add(new Effects());
        ALL.add(new Text("biome", "Biome", "The biome you're standing in.", Module.Group.WORLD, false, "", "Cherry grove", Modules::biome));
        ALL.add(new Text("server", "Server", "The server you're on.", Module.Group.WORLD, false, "", "play.example.net", mc -> mc.getCurrentServer() != null ? mc.getCurrentServer().ip : "Singleplayer"));
        ALL.add(new Text("day", "Day counter", "Minecraft days in this world.", Module.Group.WORLD, false, "", "Day 128", mc -> "Day " + (mc.level.getDayTime() / 24000L)));
        ALL.add(new Text("clock", "Clock", "Real-world time.", Module.Group.UTILITY, false, "", "3:12 PM", mc -> LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))));
        ALL.add(new Text("memory", "Memory", "Memory the game is using.", Module.Group.UTILITY, false, "GB", "1.4 / 4.0", mc -> { Runtime r = Runtime.getRuntime(); return String.format(Locale.ROOT, "%.1f / %.1f", (r.totalMemory() - r.freeMemory()) / 1073741824.0, r.maxMemory() / 1073741824.0); }));
        ALL.add(new Sprint());
        ALL.add(new Discord());
        ALL.add(zoom = new ZoomModule());
        readFile(file());
        active = readActive();
    }

    public static Module get(String id) { for (Module m : ALL) if (m.id.equals(id)) return m; return null; }
    public static void clicked(int button) { if (cps != null && button <= 1) cps.click(button); }

    private static String facing(Minecraft mc) {
        float yaw = ((mc.player.getYRot() % 360) + 360) % 360;
        return new String[]{"South", "South-west", "West", "North-west", "North", "North-east", "East", "South-east"}[Math.round(yaw / 45f) % 8];
    }
    private static String biome(Minecraft mc) {
        String n = mc.level.getBiome(mc.player.blockPosition()).getRegisteredName();
        n = n.substring(n.indexOf(':') + 1).replace('_', ' ');
        return n.isEmpty() ? "-" : Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }
    private static String ping(Minecraft mc) {
        if (mc.hasSingleplayerServer()) return "local";
        PlayerInfo i = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(mc.player.getUUID());
        return i == null ? "-" : String.valueOf(i.getLatency());
    }

    // ================================================================ per tick, per frame

    private static final java.util.Set<Integer> HELD = new java.util.HashSet<>();

    public static void tick(Minecraft mc) {
        Combat.tick(mc);
        for (Module m : ALL) if (m.enabled) m.tick(mc);
        if (mc.player == null) return;
        if (mc.player.tickCount % 200 == 0) Module.forgetWords();
        for (Module m : ALL) {
            if (m.key <= 0) continue;
            boolean down = com.mojang.blaze3d.platform.InputConstants.isKeyDown(mc.getWindow(), m.key);
            if (down && HELD.add(m.key) && mc.screen == null) pressed(mc, m.key);
            else if (!down) HELD.remove(m.key);
        }
    }

    /** Toggles everything bound to a key. */
    public static void pressed(Minecraft mc, int key) {
        for (Module m : ALL) if (m.key == key) {
            m.setEnabled(!m.enabled);
            if (mc.player != null) mc.player.displayClientMessage(A.bold(m.name + (m.enabled ? " on" : " off")), true);
        }
        save();
    }

    public static void renderHud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        HitTint.apply(mc);
        if (mc.player == null || mc.options.hideGui) return;
        if (mc.screen instanceof FlowerScreen || mc.screen instanceof HudEditorScreen || mc.screen instanceof CosmeticsScreen) return;
        long now = System.currentTimeMillis();
        layout(mc);
        for (Module m : ALL) if (m.enabled && m.isHud() && m.visible(mc, now)) m.show(g, mc, now);
        hint(g, mc);
    }

    /** Gives modules that were never moved their default place. */
    public static void layout(Minecraft mc) {
        float col = -1;
        for (Module m : ALL) {
            if (!m.isHud() || m.placed || !m.enabled) continue;
            float[] h = m.home();
            if (h != null) { m.ax = h[0]; m.ay = h[1]; m.ox = h[2]; m.oy = h[3]; m.placed = true; continue; }
            if (col < 0) { col = 4; for (Module o : ALL) if (o.isHud() && o.enabled && o.placed && o.ax == 0 && o.ay == 0 && o.ox < 60) col = Math.max(col, o.oy + o.h(mc) + 2); }
            m.ax = 0; m.ay = 0; m.ox = 4; m.oy = col; m.placed = true;
            col += m.h(mc) + 2;
        }
    }

    public static void resetLayout() { for (Module m : ALL) { m.placed = false; m.scale = 1f; } save(); }

    // ================================================================ styles and the first-time hint

    /** One-click screens. Same lists as STYLES in the launcher's mods.js. */
    public static final java.util.Map<String, List<String>> STYLES = java.util.Map.of(
        "PvP", List.of("reach", "combo", "pops", "cps", "keystrokes", "armor", "counter", "fps", "ping", "effects", "togglesprint", "zoom"),
        "Survival", List.of("coords", "direction", "biome", "day", "armor", "effects", "fps", "togglesprint", "zoom"),
        "Clean", List.of("fps", "zoom"));
    private static final List<String> PERSONAL = List.of("discord", "crosshair", "hitcolor"); // a style leaves these alone

    public static void style(String name) {
        for (Module m : ALL) if (!PERSONAL.contains(m.id)) { m.setEnabled(STYLES.get(name).contains(m.id)); if (m.isHud() && m.home() == null) m.placed = false; }
        save();
    }
    public static boolean isStyle(String name) {
        for (Module m : ALL) if (!PERSONAL.contains(m.id) && m.enabled != STYLES.get(name).contains(m.id)) return false;
        return true;
    }

    private static Boolean menuSeen;
    public static boolean menuSeen() { if (menuSeen == null) menuSeen = Files.exists(dir().resolve("menu-seen.txt")); return menuSeen; }
    public static void sawMenu() { if (!menuSeen()) { menuSeen = true; write(dir().resolve("menu-seen.txt"), "The Flower menu has been opened, so the first-time hint stays hidden."); } }

    /** For the CI game test. */
    public static void forgetMenu() { menuSeen = false; }

    private static void hint(GuiGraphics g, Minecraft mc) {
        if (menuSeen() || mc.screen != null) return;
        String key = dev.flowerclient.FlowerClient.menuKey.getTranslatedKeyMessage().getString(), a = "Press ", c = " to change what's on your screen";
        int w = A.w(a) + A.wb(key) + A.w(c) + 40, x = (mc.getWindow().getGuiScaledWidth() - w) / 2, kx = x + 27 + A.w(a);
        float bob = (float) Math.sin(System.currentTimeMillis() / 420.0) * 1.2f;
        g.pose().pushMatrix(); g.pose().translate(0, bob - (1 - A.to("hint", 1, 6, 0)) * 40);
        A.shade(g, x, 9, x + w, 32, 8, 0x60020518); A.red(g, x, 8, w, 22, false, 1);
        dev.flowerclient.ui.Art.poinsettia(g, x + 13, 19, 19);
        A.t(g, a, x + 24, 15, A.WHITE); A.px(g, kx - 1, 12, kx + 7 + A.wb(key), 26, A.WHITE); A.b(g, key, kx + 3, 15, A.GO); A.t(g, c, kx + 8 + A.wb(key), 15, A.WHITE);
        g.pose().popMatrix();
    }

    // ================================================================ saving

    private static Path dir() { return FabricLoader.getInstance().getConfigDir().resolve("flowerclient"); }
    private static Path file() { return dir().resolve("modules.json"); }

    private static void readFile(Path f) {
        if (!Files.exists(f)) return;
        try { fromJson(JsonParser.parseString(Files.readString(f)).getAsJsonObject()); } catch (Exception e) { /* keep defaults */ }
    }

    private static void fromJson(JsonObject root) {
        for (Module m : ALL) {
            if (!root.has(m.id) || !root.get(m.id).isJsonObject()) continue;
            JsonObject o = root.getAsJsonObject(m.id);
            try {
                if (o.has("enabled")) m.enabled = o.get("enabled").getAsBoolean();
                if (o.has("color")) m.color = 0xFF000000 | Integer.parseInt(o.get("color").getAsString().replace("#", ""), 16);
                if (o.has("scale")) m.scale = Math.max(0.5f, Math.min(2.5f, o.get("scale").getAsFloat()));
                if (o.has("back")) m.back = Math.max(0, Math.min(100, o.get("back").getAsInt()));
                if (o.has("mono")) m.mono = o.get("mono").getAsBoolean();
                if (o.has("key")) m.key = o.get("key").getAsInt();
                m.placed = o.has("ax") && o.has("oy");
                if (m.placed) { m.ax = o.get("ax").getAsFloat(); m.ay = o.get("ay").getAsFloat(); m.ox = o.get("ox").getAsFloat(); m.oy = o.get("oy").getAsFloat(); }
                if (!root.has("look")) m.freshen();
                if (o.has("opts")) for (Opt p : m.opts) if (o.getAsJsonObject("opts").has(p.id)) p.set(o.getAsJsonObject("opts").get(p.id).getAsFloat());
            } catch (RuntimeException e) { /* a damaged entry keeps its defaults */ }
        }
        HitTint.dirty = true;
    }

    private static JsonObject toJson() {
        JsonObject root = new JsonObject();
        root.addProperty("look", 32); // the 3.2 look, see Module.freshen
        for (Module m : ALL) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.enabled);
            o.addProperty("color", String.format("#%06x", m.color & 0xFFFFFF));
            o.addProperty("scale", m.scale);
            o.addProperty("back", m.back);
            o.addProperty("mono", m.mono);
            o.addProperty("key", m.key);
            if (m.placed) { o.addProperty("ax", m.ax); o.addProperty("ay", m.ay); o.addProperty("ox", m.ox); o.addProperty("oy", m.oy); }
            if (!m.opts.isEmpty()) { JsonObject p = new JsonObject(); for (Opt x : m.opts) p.addProperty(x.id, x.value); o.add("opts", p); }
            root.add(m.id, o);
        }
        return root;
    }

    /** Writes to a temp file first, so a crash can't leave half a config behind. */
    private static void write(Path f, String s) {
        try {
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
            Files.writeString(tmp, s);
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) { /* try again on the next change */ }
    }

    public static void save() {
        String s = GSON.toJson(toJson());
        write(file(), s);
        write(hud(active), s);
    }

    // ---------------------------------------------------------------- HUD profiles: one file each in config/flowerclient/hud

    public static String active = "Main";
    private static Path hud(String name) { return dir().resolve("hud").resolve(name + ".json"); }
    private static String readActive() { try { String s = clean(Files.readString(dir().resolve("hud-active.txt"))); return s.isEmpty() ? "Main" : s; } catch (IOException e) { return "Main"; } }

    /** Letters, digits, spaces and dashes, so a name is always a safe file name. */
    public static String clean(String s) { s = s.replaceAll("[^A-Za-z0-9 _-]", "").trim(); return s.length() > 24 ? s.substring(0, 24).trim() : s; }

    public static List<String> profiles() {
        List<String> out = new ArrayList<>();
        try (Stream<Path> l = Files.list(dir().resolve("hud"))) {
            l.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json")).forEach(n -> out.add(n.substring(0, n.length() - 5)));
        } catch (IOException e) { /* none saved yet */ }
        if (!out.contains(active)) out.add(active);
        out.sort(Comparator.comparing((String s) -> s.toLowerCase(Locale.ROOT)));
        return out;
    }

    public static void use(String name) {
        if (name.equals(active)) return;
        save();
        for (Module m : ALL) { m.setEnabled(m.onByDefault); m.resetLook(); m.key = 0; m.placed = false; }
        active = name;
        readFile(hud(name));
        for (Module m : ALL) m.changed();
        write(dir().resolve("hud-active.txt"), name);
        save();
    }

    /** Saves the current setup under a new name and switches to the copy. */
    public static boolean copyTo(String raw) {
        String name = clean(raw);
        if (name.isEmpty() || profiles().stream().anyMatch(p -> p.equalsIgnoreCase(name))) return false;
        save();
        active = name;
        write(dir().resolve("hud-active.txt"), name);
        save();
        return true;
    }

    public static void delete(String name) {
        if (name.equals(active)) return;
        try { Files.deleteIfExists(hud(name)); } catch (IOException e) { /* still listed */ }
    }
}
