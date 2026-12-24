package dev.nightshade.modules;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nightshade.core.Client;
import dev.nightshade.core.Module;
import dev.nightshade.core.Setting;
import dev.nightshade.gui.ClickGui;
import dev.nightshade.gui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Visual {
    private Visual() {}
    public static void add(List<Module> l) { l.addAll(List.of(new Xray(), Client.ESP, new Tracers(), new BlockFinder(), new Fullbright(), Client.ZOOM, new TargetPanel(), new ModuleList())); }

    static final int HOSTILE = 0xFFFF6B6B, NEUTRAL = 0xFFFFC46B, PASSIVE = 0xFF8FE09A;

    /** A point in the world as GUI coordinates, or null when it's behind you. */
    static float[] screen(Minecraft mc, GuiGraphics g, Vec3 at) {
        Vec3 p = mc.gameRenderer.projectPointToScreen(at);
        if (!(p.z < 1) || !(p.z > -1)) return null;
        return new float[]{(float) (p.x + 1) / 2 * g.guiWidth(), (float) (1 - p.y) / 2 * g.guiHeight()};
    }
    /** The rectangle on screen that a box fills: left, top, right, bottom. */
    static float[] screen(Minecraft mc, GuiGraphics g, AABB b) {
        float x0 = 1e9f, y0 = 1e9f, x1 = -1e9f, y1 = -1e9f;
        for (int i = 0; i < 8; i++) {
            float[] p = screen(mc, g, new Vec3((i & 1) == 0 ? b.minX : b.maxX, (i & 2) == 0 ? b.minY : b.maxY, (i & 4) == 0 ? b.minZ : b.maxZ));
            if (p == null) return null;
            x0 = Math.min(x0, p[0]); y0 = Math.min(y0, p[1]); x1 = Math.max(x1, p[0]); y1 = Math.max(y1, p[1]);
        }
        return x1 < 0 || y1 < 0 || x0 > g.guiWidth() || y0 > g.guiHeight() ? null : new float[]{x0, y0, x1, y1};
    }

    abstract static class Mobs extends Targets {
        final Setting.Num range;
        Mobs(String name, String desc, double range) { super(Category.VISUAL, name, desc); this.range = num("Range", range, 8, 128, 8, ""); }
        boolean shows(Minecraft mc, Entity e) { return wants(e) && e.distanceToSqr(mc.player) < range.get() * range.get(); }
        public int color(Entity e) { return switch (Targets.kind(e)) { case HOSTILE -> HOSTILE; case NEUTRAL -> NEUTRAL; case PLAYER -> Ui.ACCENT2; default -> PASSIVE; }; }
    }

    public static class Esp extends Mobs {
        final Setting.Bool outline = bool("Outline", true), box = bool("Box", false), names = bool("Name, health", true);
        public Esp() { super("ESP", "See mobs and friends anywhere.", 64); kinds(true, true, false, true); }
        public boolean glows(Entity e) { Minecraft mc = Minecraft.getInstance(); return active() && outline.get() && mc.player != null && shows(mc, e); }
        @Override public void frame(GuiGraphics g, Minecraft mc, float partial, float dt) {
            if (mc.screen instanceof ClickGui || !box.get() && !names.get()) return;
            for (Entity e : mc.level.entitiesForRendering()) {
                if (!shows(mc, e)) continue;
                Vec3 at = e.getPosition(partial); double w = e.getBbWidth() / 2 + .05;
                float[] r = screen(mc, g, new AABB(at.x - w, at.y, at.z - w, at.x + w, at.y + e.getBbHeight() + .1, at.z + w));
                if (r == null) continue;
                int x0 = Math.round(r[0]), y0 = Math.round(r[1]), x1 = Math.round(r[2]), y1 = Math.round(r[3]);
                if (box.get()) Ui.frame(g, x0, y0, x1, y1, color(e));
                if (!names.get()) continue;
                LivingEntity l = (LivingEntity) e;
                String n = l.getName().getString(), h = String.valueOf((int) Math.ceil(l.getHealth()));
                int tw = Ui.w(n) + 5 + Ui.wb(h), x = (x0 + x1 - tw) / 2, y = y0 - 13;
                Ui.round(g, x - 5, y - 2, tw + 10, 13, 5, 0xB0141417);
                Ui.text(g, n, x, y + 1, Ui.WHITE); Ui.bold(g, h, x + tw - Ui.wb(h), y + 1, color(e));
            }
        }
    }

    static class Tracers extends Mobs {
        Tracers() { super("Tracers", "Draws lines to nearby mobs.", 48); kinds(true, false, false); }
        @Override public void frame(GuiGraphics g, Minecraft mc, float partial, float dt) {
            if (mc.screen instanceof ClickGui) return;
            float cx = g.guiWidth() / 2f, cy = g.guiHeight() / 2f;
            for (Entity e : mc.level.entitiesForRendering()) {
                if (!shows(mc, e)) continue;
                float[] p = screen(mc, g, e.getPosition(partial).add(0, e.getBbHeight() / 2, 0));
                if (p != null) Ui.line(g, cx, cy, p[0], p[1], Ui.alpha(color(e), .7f));
            }
        }
    }

    /** Marks ores and containers. It reads blocks a few layers at a time, so it never causes a stutter. */
    static class BlockFinder extends Module {
        final Setting.Num range = num("Ore range", 24, 8, 40, 4, "");
        final Setting.Bool chests = bool("Chests", true), spawners = bool("Spawners", true), diamond = bool("Diamond", true), debris = bool("Ancient debris", true), emerald = bool("Emerald", false), gold = bool("Gold", false), iron = bool("Iron", false), redstone = bool("Redstone, lapis", false), coal = bool("Coal", false);
        private record Mark(BlockPos at, int color) {}
        private static final Map<Block, Integer> COLOR = new HashMap<>();
        private final Map<Block, Setting.Bool> ores = new HashMap<>();
        private List<Mark> found = List.of(), storage = List.of(), near = List.of();
        private List<Mark> scan = new ArrayList<>();
        private BlockPos from; private int y; private Object level;

        BlockFinder() {
            super(Category.VISUAL, "Block Finder", "Marks ores and chests nearby.");
            ore(diamond, 0xFF6FE7F2, Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE); ore(debris, 0xFFD08A70, Blocks.ANCIENT_DEBRIS);
            ore(emerald, 0xFF4BE38A, Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE); ore(gold, 0xFFFFD75E, Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE, Blocks.NETHER_GOLD_ORE);
            ore(iron, 0xFFE3BFA6, Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE); ore(redstone, 0xFFFF5252, Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE);
            ore(redstone, 0xFF6C8CFF, Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE); ore(coal, 0xFF9A9A9A, Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE);
        }
        private void ore(Setting.Bool on, int color, Block... bs) { for (Block b : bs) { ores.put(b, on); COLOR.put(b, color); } }
        @Override protected void stopped(Minecraft mc) { found = storage = near = List.of(); from = null; }
        @Override public void tick(Minecraft mc) {
            if (level != mc.level) { level = mc.level; stopped(mc); }
            int r = (int) range.get();
            if (from == null) { from = mc.player.blockPosition(); y = -r; scan = new ArrayList<>(); }
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int n = 0; n < 4 && y <= r; n++, y++)
                for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
                    Block b = mc.level.getBlockState(p.set(from.getX() + x, from.getY() + y, from.getZ() + z)).getBlock();
                    Setting.Bool on = ores.get(b);
                    if (on != null && on.get()) scan.add(new Mark(p.immutable(), COLOR.get(b)));
                }
            if (y > r) { found = scan; from = null; }
            if (mc.player.tickCount % 10 != 0) return;
            List<Mark> s = new ArrayList<>();
            int cx = mc.player.getBlockX() >> 4, cz = mc.player.getBlockZ() >> 4;
            if (chests.get() || spawners.get()) for (int x = cx - 4; x <= cx + 4; x++) for (int z = cz - 4; z <= cz + 4; z++)
                for (Map.Entry<BlockPos, BlockEntity> e : mc.level.getChunk(x, z).getBlockEntities().entrySet()) {
                    BlockEntity b = e.getValue();
                    if (spawners.get() && b instanceof SpawnerBlockEntity) s.add(new Mark(e.getKey(), HOSTILE));
                    else if (chests.get() && (b instanceof ChestBlockEntity || b instanceof BarrelBlockEntity || b instanceof ShulkerBoxBlockEntity || b instanceof EnderChestBlockEntity)) s.add(new Mark(e.getKey(), Ui.ACCENT));
                }
            storage = s;
            List<Mark> all = new ArrayList<>(found); all.addAll(storage);
            BlockPos me = mc.player.blockPosition();
            all.sort(Comparator.comparingDouble(m -> m.at.distSqr(me)));
            near = List.copyOf(all.subList(0, Math.min(80, all.size()))); // the closest ones are what you're after
        }
        @Override public void frame(GuiGraphics g, Minecraft mc, float partial, float dt) {
            if (mc.screen instanceof ClickGui) return;
            for (Mark m : near) {
                if (mc.level.getBlockState(m.at).isAir()) continue; // mined since
                float[] r = screen(mc, g, new AABB(m.at));
                if (r != null) Ui.frame(g, Math.round(r[0]), Math.round(r[1]), Math.max(Math.round(r[2]), Math.round(r[0]) + 3), Math.max(Math.round(r[3]), Math.round(r[1]) + 3), m.color);
            }
        }
    }

    /** Night vision with no icon or particles, handed out in short doses. It never replaces a real potion. */
    static class Fullbright extends Module {
        Fullbright() { super(Category.VISUAL, "Fullbright", "See in the dark."); }
        private static boolean ours(MobEffectInstance e) { return e != null && !e.showIcon() && !e.isVisible() && e.getDuration() <= 400 && !e.isInfiniteDuration(); }
        @Override protected void apply(ServerPlayer p) {
            MobEffectInstance e = p.getEffect(MobEffects.NIGHT_VISION);
            if (e == null || ours(e) && e.getDuration() < 260) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, false, false, false));
        }
        @Override protected void undo(ServerPlayer p) { if (ours(p.getEffect(MobEffects.NIGHT_VISION))) p.removeEffect(MobEffects.NIGHT_VISION); }
    }

    public static class Zoom extends Module {
        final Setting.Num x = num("Zoom", 4, 1.5, 12, .5, "x");
        private float now = 1; private long at;
        public Zoom() { super(Category.VISUAL, "Zoom", "Hold its key to zoom in."); key = 67; set(true); }
        @Override public boolean held() { return true; }
        public float factor() {
            Minecraft mc = Minecraft.getInstance();
            boolean in = active() && key > 0 && mc.screen == null && InputConstants.isKeyDown(mc.getWindow(), key);
            if (!in && now == 1) return 1;
            long t = System.nanoTime(); float dt = Math.min(.05f, (t - at) / 1e9f); at = t;
            float want = in ? 1 / x.f() : 1;
            now += (want - now) * (1 - (float) Math.exp(-18 * dt));
            if (Math.abs(want - now) < .002f) now = want;
            return now;
        }
    }

    static class TargetPanel extends Module {
        TargetPanel() { super(Category.VISUAL, "Target Panel", "Health of what you're fighting."); }
        private float bar = 1;
        @Override public void tick(Minecraft mc) { if (mc.hitResult instanceof EntityHitResult r && r.getEntity() instanceof LivingEntity l && l != mc.player) Targets.show(l); }
        @Override public void frame(GuiGraphics g, Minecraft mc, float partial, float dt) {
            LivingEntity e = Targets.shown;
            if (e == null || mc.screen instanceof ClickGui || e.level() != mc.level) return;
            long age = System.currentTimeMillis() - Targets.shownAt;
            if (age > 2500) { bar = 1; return; }
            float a = Math.min(1, (2500 - age) / 300f), hp = Math.max(0, e.getHealth()), k = Math.min(1, hp / Math.max(1, e.getMaxHealth()));
            bar += (k - bar) * (1 - (float) Math.exp(-14 * dt));
            String n = e.getName().getString(), h = String.format(java.util.Locale.ROOT, "%.1f", hp);
            int w = Math.max(120, Ui.wb(n) + Ui.wb(h) + 28), x = g.guiWidth() / 2 + 18, y = g.guiHeight() / 2 + 18;
            Ui.glow(g, x, y, w, 30, 9, .5f * a); Ui.round(g, x, y, w, 30, 9, Ui.alpha(0xEB080508, a)); Ui.outline(g, x, y, w, 30, 9, Ui.alpha(Ui.ACCENT, .7f * a));
            Ui.bold(g, n, x + 9, y + 7, Ui.alpha(Ui.WHITE, a)); Ui.bold(g, h, x + w - 9 - Ui.wb(h), y + 7, Ui.alpha(Ui.ACCENT, a));
            Ui.round(g, x + 9, y + 20, w - 18, 4, 2, Ui.alpha(Ui.TRACK, a)); Ui.round(g, x + 9, y + 20, Math.round((w - 18) * bar), 4, 2, Ui.alpha(Ui.ACCENT, a));
        }
    }

    static class ModuleList extends Module {
        final Setting.Mode corner = mode("Corner", "Bottom right", "Top right", "Bottom left", "Top left");
        final Setting.Bool details = bool("Show values", true);
        private final Map<Module, Float> in = new HashMap<>();
        ModuleList() { super(Category.VISUAL, "Module List", "Shows what's on, on screen."); set(true); }
        private int wide(Module m) { String i = details.get() ? m.info() : ""; return Ui.wb(m.name) + (i.isEmpty() ? 0 : Ui.w(i) + 5); }
        @Override public void frame(GuiGraphics g, Minecraft mc, float partial, float dt) {
            if (mc.screen instanceof ClickGui) return;
            boolean right = corner.get().endsWith("right"), bottom = corner.get().startsWith("Bottom");
            List<Module> l = new ArrayList<>();
            for (Module m : Client.ALL) {
                if (m == this || m.held() || m.once()) continue;
                float v = in.getOrDefault(m, 0f); v += ((m.on() ? 1 : 0) - v) * (1 - (float) Math.exp(-16 * dt));
                in.put(m, v);
                if (v > .02f) l.add(m);
            }
            l.sort(Comparator.comparingInt((Module m) -> -wide(m)).thenComparing(m -> m.name)); // longest nearest the edge
            float y = 0;
            for (Module m : l) {
                float v = in.get(m); int w = wide(m), top = Math.round(bottom ? g.guiHeight() - 4 - y - 14 : 4 + y);
                int x = right ? g.guiWidth() - 9 - w : 9; x += Math.round((1 - v) * (right ? 24 : -24));
                Ui.glow(g, x - 5, top, w + 10, 14, 6, .4f * v); Ui.round(g, x - 5, top, w + 10, 14, 5, Ui.alpha(0xD8080508, v));
                Ui.bold(g, m.name, x, top + 3, Ui.alpha(Ui.ACCENT2, v));
                if (details.get()) Ui.text(g, m.info(), x + Ui.wb(m.name) + 5, top + 3, Ui.alpha(Ui.SOFT, v));
                y += 15 * v;
            }
        }
    }
}
