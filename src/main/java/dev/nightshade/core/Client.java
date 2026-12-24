package dev.nightshade.core;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nightshade.gui.Ui;
import dev.nightshade.modules.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/** Holds every module and decides when they may run. */
public final class Client {
    private Client() {}
    public static final Logger LOG = LoggerFactory.getLogger("Nightshade");

    public static final List<Module> ALL = new ArrayList<>();
    public static final Visual.Esp ESP = new Visual.Esp();
    public static final Visual.Zoom ZOOM = new Visual.Zoom();

    public static void init() {
        Combat.add(ALL); Movement.add(ALL); Visual.add(ALL); Player.add(ALL); World.add(ALL); Friends.add(ALL);
        Config.load();
    }
    public static Module get(String id) { for (Module m : ALL) if (m.id.equals(id)) return m; throw new IllegalArgumentException(id); }

    /**
     * The one rule: a world this computer is hosting, alone or opened to LAN for friends. On anyone else's server there is
     * no server of ours, and the connection goes over the network instead of staying inside the game. Either one locks everything.
     */
    private static boolean allowed;
    public static boolean allowed() { return allowed; }
    private static boolean check(Minecraft mc) {
        IntegratedServer s = mc.getSingleplayerServer();
        return mc.player != null && mc.level != null && mc.hasSingleplayerServer() && s != null && s.isRunning()
            && mc.getConnection() != null && mc.getConnection().getConnection().isMemoryConnection();
    }

    private static final Set<Integer> DOWN = new HashSet<>();
    private static final Set<Module> BROKEN = new HashSet<>();
    private static final AtomicBoolean QUEUED = new AtomicBoolean();

    public static void tick(Minecraft mc) {
        allowed = check(mc);
        if (!allowed) { Friends.here = java.util.List.of(); for (Module m : ALL) if (m.once()) m.set(false); }
        keys(mc);
        if (allowed && !mc.isPaused()) for (Module m : ALL) if (m.on()) guard(m, () -> m.tick(mc));
        for (Module m : ALL) guard(m, () -> m.sync(mc));
        server(mc);
    }

    /** Runs the rule changes on the server thread, never more than one batch waiting. */
    private static void server(Minecraft mc) {
        IntegratedServer s = mc.getSingleplayerServer();
        if (s == null || mc.player == null || !QUEUED.compareAndSet(false, true)) return;
        UUID me = mc.player.getUUID();
        boolean ok = allowed;
        s.execute(() -> {
            QUEUED.set(false);
            ServerPlayer p = s.getPlayerList().getPlayer(me);
            Friends.refresh(s, me);
            if (p == null) return;
            // take back first, so a module still on can put its part of a shared ability straight back
            for (Module m : ALL) if (m.applied && !(ok && m.on())) { m.applied = false; guard(m, () -> m.undo(p)); }
            if (ok) for (Module m : ALL) if (m.on()) { m.applied = true; guard(m, () -> m.apply(p)); }
        });
    }

    /** Leaving a world: nothing may wait for a server that is gone. */
    public static void left() { allowed = false; Xray.off(); QUEUED.set(false); DOWN.clear(); }

    /** One broken module is switched off and logged instead of crashing the game. */
    private static void guard(Module m, Runnable r) {
        try { r.run(); } catch (RuntimeException | LinkageError e) {
            m.set(false);
            synchronized (BROKEN) { if (BROKEN.add(m)) LOG.error("{} failed and was switched off", m.name, e); }
        }
    }
    public static boolean anyBroken() { synchronized (BROKEN) { return !BROKEN.isEmpty(); } }

    private static void keys(Minecraft mc) {
        for (Module m : ALL) {
            if (m.key <= 0) continue;
            boolean down = InputConstants.isKeyDown(mc.getWindow(), m.key);
            if (m.held()) continue;
            if (down && !DOWN.contains(m.key) && mc.screen == null) pressed(mc, m.key);
        }
        Set<Integer> now = new HashSet<>();
        for (Module m : ALL) if (m.key > 0 && InputConstants.isKeyDown(mc.getWindow(), m.key)) now.add(m.key);
        DOWN.clear(); DOWN.addAll(now);
    }
    private static void pressed(Minecraft mc, int key) {
        DOWN.add(key);
        for (Module m : ALL) if (m.key == key && !m.held()) {
            m.set(!m.on());
            if (mc.player != null) mc.player.displayClientMessage(Ui.bold(!allowed ? "Nightshade only works in worlds you host" : m.once() ? m.name : m.name + (m.on() ? " on" : " off")), true);
        }
        Config.save();
    }

    private static long last;
    public static void frame(GuiGraphics g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.nanoTime();
        float dt = Math.min(.1f, (now - last) / 1e9f); last = now;
        if (!allowed || !check(mc) || mc.options.hideGui) return;
        for (Module m : ALL) if (m.on()) guard(m, () -> m.frame(g, mc, partial, dt));
    }
}
