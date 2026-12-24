package dev.nightshade.modules;

import dev.nightshade.core.Module;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.HttpUtil;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Pranks for friends who joined your world. All of it is done by your world's own server, so there is
 * nothing here that could reach a server you only joined. Pranks do no damage, lose no items and undo themselves.
 */
public final class Friends {
    private Friends() {}

    // ---------------------------------------------------------------- who
    public record Friend(UUID id, String name) {}
    /** Everyone in your world but you. Replaced as a whole, so any thread may read it. */
    public static volatile List<Friend> here = List.of();
    public static volatile boolean everyone = true;
    public static final Set<UUID> PICKED = ConcurrentHashMap.newKeySet();
    public static void pick(UUID id) { if (everyone) { everyone = false; PICKED.clear(); } if (!PICKED.remove(id)) PICKED.add(id); }
    public static boolean picked(UUID id) { return everyone || PICKED.contains(id); }

    /** Server thread, every tick. */
    public static void refresh(MinecraftServer s, UUID me) {
        List<Friend> l = new ArrayList<>();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) if (!p.getUUID().equals(me)) l.add(new Friend(p.getUUID(), p.getName().getString()));
        if (!l.equals(here)) here = List.copyOf(l);
        PROPS.removeIf(p -> { if (p.entity.level().getGameTime() < p.until && !p.entity.isRemoved()) return false; p.entity.discard(); return true; });
    }

    // ---------------------------------------------------------------- opening your world
    public static final int PORT = 25565;
    /** Opens your world on the usual port, so a home IP and a port forward stay right from one day to the next. */
    public static void open(Minecraft mc) {
        var s = mc.getSingleplayerServer();
        if (s == null || s.isPublished() || mc.player == null) return;
        boolean usual = s.publishServer(s.getDefaultGameType(), false, PORT);
        if (!usual && !s.publishServer(s.getDefaultGameType(), false, HttpUtil.getAvailablePort())) { say(mc, "Couldn't open the world. Try Open to LAN in the pause menu."); return; }
        String at = ":" + s.getPort();
        say(mc, "Your world is open on port " + s.getPort() + ".");
        String home = local(); if (home != null) say(mc, "Friends in your house: " + home + at);
        say(mc, "Friends elsewhere: your home IP" + at + ", with that port forwarded to this computer on your router.");
        if (!usual) say(mc, "Port " + PORT + " was busy (another server?), so this one will change next time.");
    }
    private static void say(Minecraft mc, String s) { mc.player.displayClientMessage(Component.literal(s), false); }
    /** This computer's address at home. Nothing is sent: it only asks which network card would be used. */
    private static String local() { try (DatagramSocket d = new DatagramSocket()) { d.connect(new InetSocketAddress("192.0.2.1", 9)); return d.getLocalAddress().getHostAddress(); } catch (Exception e) { return null; } }

    // ---------------------------------------------------------------- things that go away by themselves
    private record Prop(Entity entity, long until) {}
    private static final List<Prop> PROPS = new ArrayList<>();
    private static <T extends Entity> T prop(EntityType<T> type, ServerPlayer p, double x, double y, double z, int ticks) {
        T e = type.create(p.level(), EntitySpawnReason.TRIGGERED);
        if (e == null) return null;
        e.setPos(x, y, z); e.setInvulnerable(true); p.level().addFreshEntity(e); PROPS.add(new Prop(e, p.level().getGameTime() + ticks));
        return e;
    }
    /** Before the world is saved for the last time, so no prop is ever left in it. */
    public static void clean() { for (Prop p : PROPS) p.entity.discard(); PROPS.clear(); }
    public static int propsForTest() { return PROPS.size(); }

    // ---------------------------------------------------------------- blocks only they see
    /** Tells one player that some blocks look different. The world itself never changes, and the truth is sent when it stops. */
    static class Illusion extends ToFriends {
        interface Look { void at(ServerPlayer p, BlockPos start, Map<BlockPos, BlockState> out); }
        private final Look look; private final boolean insist;
        private final Map<UUID, Map<BlockPos, BlockState>> sent = new HashMap<>(); private final Map<UUID, BlockPos> start = new HashMap<>();
        Illusion(String name, String desc, boolean insist, Look look) { super(Category.TROLL, name, desc); this.insist = insist; this.look = look; }
        @Override protected void act(ServerPlayer you, ServerPlayer p) {
            BlockPos from = start.computeIfAbsent(p.getUUID(), k -> p.blockPosition());
            if (sent.containsKey(p.getUUID()) && p.level().getGameTime() % 10 != 0) return;
            Map<BlockPos, BlockState> now = new HashMap<>(), old = sent.getOrDefault(p.getUUID(), Map.of());
            look.at(p, from, now);
            for (BlockPos b : old.keySet()) if (!now.containsKey(b)) truth(p, b);
            now.forEach((b, s) -> { if (insist || old.get(b) != s) p.connection.send(new ClientboundBlockUpdatePacket(b, s)); });
            sent.put(p.getUUID(), now);
        }
        private static void truth(ServerPlayer p, BlockPos b) { p.connection.send(new ClientboundBlockUpdatePacket(b, p.level().getBlockState(b))); }
        @Override protected void end(ServerPlayer p) { start.remove(p.getUUID()); Map<BlockPos, BlockState> m = sent.remove(p.getUUID()); if (m != null) for (BlockPos b : m.keySet()) truth(p, b); }
        int countForTest() { int n = 0; for (var m : sent.values()) n += m.size(); return n; }
    }
    public static int illusionForTest(String id) { return ((Illusion) dev.nightshade.core.Client.get(id)).countForTest(); }

    // ---------------------------------------------------------------- how
    /** Does something to each picked friend: once, or for as long as it's on. */
    abstract static class ToFriends extends Module {
        private final Set<UUID> touched = new HashSet<>();
        ToFriends(Category c, String name, String desc) { super(c, name, desc); }
        protected abstract void act(ServerPlayer you, ServerPlayer friend);
        protected void end(ServerPlayer friend) {}
        @Override public boolean remembered() { return false; }
        @Override protected void apply(ServerPlayer you) {
            Set<UUID> now = new HashSet<>();
            for (ServerPlayer p : List.copyOf(you.level().getServer().getPlayerList().getPlayers())) {
                if (p.getUUID().equals(you.getUUID())) continue;
                if (picked(p.getUUID())) { now.add(p.getUUID()); act(you, p); } else if (touched.contains(p.getUUID())) end(p);
            }
            touched.clear();
            if (once()) set(false); else touched.addAll(now);
        }
        @Override protected void undo(ServerPlayer you) {
            for (UUID id : touched) { ServerPlayer p = you.level().getServer().getPlayerList().getPlayer(id); if (p != null) end(p); }
            touched.clear();
        }
    }
    private static Module once(Module.Category c, String name, String desc, BiConsumer<ServerPlayer, ServerPlayer> what) {
        return new ToFriends(c, name, desc) {
            @Override public boolean once() { return true; }
            @Override protected void act(ServerPlayer you, ServerPlayer p) { what.accept(you, p); }
        };
    }
    private static Module during(Module.Category c, String name, String desc, Consumer<ServerPlayer> start, Consumer<ServerPlayer> end) {
        return new ToFriends(c, name, desc) {
            @Override protected void act(ServerPlayer you, ServerPlayer p) { start.accept(p); }
            @Override protected void end(ServerPlayer p) { end.accept(p); }
        };
    }
    /** Attribute changes are temporary, so they're never saved with your friend. */
    private static Module attribute(String name, String desc, double by, List<Holder<Attribute>> which) {
        Identifier id = Identifier.fromNamespaceAndPath("nightshade", "troll-" + name.toLowerCase(java.util.Locale.ROOT).replace(' ', '-'));
        return during(Module.Category.TROLL, name, desc, p -> {
            for (Holder<Attribute> a : which) { AttributeInstance i = p.getAttribute(a); if (i != null && !i.hasModifier(id)) i.addOrUpdateTransientModifier(new AttributeModifier(id, by, Operation.ADD_MULTIPLIED_TOTAL)); }
        }, p -> { for (Holder<Attribute> a : which) { AttributeInstance i = p.getAttribute(a); if (i != null) i.removeModifier(id); } });
    }
    /** Short doses with no icon, topped up while it's on. A real potion of the same kind is left alone. */
    private static Module effect(Module.Category c, String name, String desc, Holder<MobEffect> e) {
        return during(c, name, desc, p -> { MobEffectInstance i = p.getEffect(e); if (i == null || ours(i) && i.getDuration() < 80) p.addEffect(new MobEffectInstance(e, 140, 0, false, false, false)); }, p -> { if (ours(p.getEffect(e))) p.removeEffect(e); });
    }
    private static boolean ours(MobEffectInstance i) { return i != null && !i.showIcon() && !i.isVisible() && !i.isInfiniteDuration() && i.getDuration() <= 140; }
    /** A sound only they hear, from just behind them. */
    private static void behind(ServerPlayer p, SoundEvent s, float volume, float pitch) {
        Vec3 at = p.position().subtract(p.getLookAngle().multiply(1, 0, 1).normalize().scale(2.5));
        p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(s), SoundSource.PLAYERS, at.x, at.y, at.z, volume, pitch, p.getRandom().nextLong()));
    }
    private static void push(ServerPlayer p, double x, double y, double z) { p.setDeltaMovement(x, y, z); p.connection.send(new ClientboundSetEntityMotionPacket(p)); }
    /** Turns their view without moving them. */
    private static void nudge(ServerPlayer p, float yaw, float pitch) { p.connection.teleport(new PositionMoveRotation(Vec3.ZERO, Vec3.ZERO, yaw, pitch), Relative.ALL); }
    private static void soft(ServerPlayer p) { p.resetFallDistance(); p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, false, false)); }
    private static void title(ServerPlayer p, String big, String small) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(5, 60, 15));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(small))); p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(big).withStyle(ChatFormatting.RED)));
    }
    private static void move(ServerPlayer p, ServerPlayer to) { move(p, to.level(), to.position(), to.getYRot(), to.getXRot()); }
    private static void move(ServerPlayer p, ServerLevel l, Vec3 at, float yaw, float pitch) { p.teleportTo(l, at.x, at.y, at.z, Set.of(), yaw, pitch, true); p.resetFallDistance(); }

    // ---------------------------------------------------------------- what
    public static void add(List<Module> l) {
        Module.Category t = Module.Category.TROLL;
        l.add(once(t, "Launch", "Sends them flying. Soft landing.", (you, p) -> {
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 240, 0, false, false, false));
            p.setDeltaMovement(p.getDeltaMovement().x, 1.5, p.getDeltaMovement().z);
            p.connection.send(new ClientboundSetEntityMotionPacket(p));
        }));
        l.add(once(t, "Fake Lightning", "A harmless strike on them.", (you, p) -> {
            LightningBolt b = EntityType.LIGHTNING_BOLT.create(p.level(), EntitySpawnReason.TRIGGERED);
            if (b == null) return;
            b.setVisualOnly(true); b.setPos(p.position()); p.level().addFreshEntity(b);
        }));
        l.add(once(t, "Creeper Hiss", "A hiss right behind them.", (you, p) -> behind(p, SoundEvents.CREEPER_PRIMED, 1, .5f)));
        l.add(once(t, "Jump Scare", "The Elder Guardian face.", (you, p) -> p.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.GUARDIAN_ELDER_EFFECT, 1))));
        l.add(once(t, "Turn Around", "Spins them to face backwards.", (you, p) -> p.connection.teleport(p.getX(), p.getY(), p.getZ(), p.getYRot() + 180, p.getXRot())));
        l.add(once(t, "Butterfingers", "They drop what they hold.", (you, p) -> p.drop(true)));
        l.add(attribute("Freeze", "They can't walk or jump.", -1, List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH)));
        l.add(attribute("Tiny", "Shrinks them.", -.65, List.of(Attributes.SCALE)));
        l.add(attribute("Giant", "Makes them three times bigger.", 2, List.of(Attributes.SCALE)));
        l.add(attribute("Moon Gravity", "They float when they jump.", -.8, List.of(Attributes.GRAVITY)));
        l.add(effect(t, "Drunk", "Makes their screen wobble.", MobEffects.NAUSEA));
        l.add(effect(t, "Lights Out", "Darkness closes in on them.", MobEffects.DARKNESS));
        l.add(during(t, "Footsteps", "Steps behind them, now and then.", p -> { if (p.getRandom().nextInt(p.tickCount / 60 % 3 == 0 ? 7 : 400) == 0) behind(p, SoundEvents.STONE_STEP, .8f, .9f); }, p -> {}));

        l.add(once(t, "Bring", "Brings them to you.", (you, p) -> move(p, you)));
        l.add(once(t, "Go To", "Takes you to them.", (you, p) -> move(you, p)));
        l.add(once(t, "Swap Places", "You two trade spots.", (you, p) -> {
            ServerLevel l0 = you.level(); Vec3 at = you.position(); float yaw = you.getYRot(), pitch = you.getXRot();
            move(you, p); move(p, l0, at, yaw, pitch);
        }));

        l.add(once(t, "Creeper Crowd", "Eight creepers around them.", (you, p) -> {
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4; Creeper c = prop(EntityType.CREEPER, p, p.getX() + Math.cos(a) * 2.6, p.getY(), p.getZ() + Math.sin(a) * 2.6, 120);
                if (c == null) continue;
                c.setNoAi(true); float yaw = (float) Math.toDegrees(a) + 90; c.setYRot(yaw); c.setYHeadRot(yaw); c.setYBodyRot(yaw); // no AI, so they stare and never blow up
            }
            behind(p, SoundEvents.CREEPER_PRIMED, 1, .5f);
        }));
        l.add(once(t, "Chicken Rain", "It's raining chickens.", (you, p) -> { for (int i = 0; i < 24; i++) prop(EntityType.CHICKEN, p, p.getX() + p.getRandom().nextDouble() * 8 - 4, p.getY() + 7 + p.getRandom().nextDouble() * 6, p.getZ() + p.getRandom().nextDouble() * 8 - 4, 240); }));
        l.add(once(t, "Pig Ride", "Sits them on a runaway pig.", (you, p) -> {
            Pig pig = prop(EntityType.PIG, p, p.getX(), p.getY(), p.getZ(), 200); if (pig == null) return;
            AttributeInstance v = pig.getAttribute(Attributes.MOVEMENT_SPEED); if (v != null) v.setBaseValue(.6);
            p.startRiding(pig);
        }));
        l.add(once(t, "Fake Death", "Shows them \"You Died!\"", (you, p) -> { title(p, "You Died!", "Score: -1"); behind(p, SoundEvents.PLAYER_DEATH, 1, 1); }));
        l.add(once(t, "Fake Ban", "Kicks them. They can rejoin.", (you, p) -> p.connection.disconnect(Component.literal("You are banned from this world.\nReason: too good looking\n\nJust kidding. Come back in!"))));
        l.add(once(t, "Shuffle", "Mixes up their hotbar.", (you, p) -> {
            List<ItemStack> bar = new ArrayList<>(); for (int i = 0; i < 9; i++) bar.add(p.getInventory().getItem(i).copy());
            java.util.Collections.shuffle(bar); for (int i = 0; i < 9; i++) p.getInventory().setItem(i, bar.get(i));
        }));
        l.add(new Illusion("Cage", "Locks them in an ice box.", true, (p, from, out) -> {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = 0; y <= 2; y++) {
                BlockPos b = from.offset(x, y, z);
                if ((x != 0 || z != 0 || y == 2) && p.level().getBlockState(b).isAir()) out.put(b, Blocks.PACKED_ICE.defaultBlockState());
            }
        }));
        l.add(new Illusion("Fake Diamonds", "Stone turns to diamond ore.", false, (p, from, out) -> {
            for (BlockPos b : BlockPos.betweenClosed(p.blockPosition().offset(-6, -5, -6), p.blockPosition().offset(6, 5, 6))) {
                BlockState s = p.level().getBlockState(b);
                if (s.is(BlockTags.BASE_STONE_OVERWORLD) && Math.floorMod(b.getX() * 31 + b.getY() * 17 + b.getZ() * 13, 5) < 2) out.put(b.immutable(), (b.getY() < 0 ? Blocks.DEEPSLATE_DIAMOND_ORE : Blocks.DIAMOND_ORE).defaultBlockState());
            }
        }));
        l.add(new Illusion("Floor Is Lava", "The ground looks like magma.", false, (p, from, out) -> {
            for (BlockPos b : BlockPos.betweenClosed(p.blockPosition().offset(-4, -3, -4), p.blockPosition().offset(4, 0, 4)))
                if (p.level().getBlockState(b).isCollisionShapeFullBlock(p.level(), b) && p.level().getBlockState(b.above()).isAir()) out.put(b.immutable(), Blocks.MAGMA_BLOCK.defaultBlockState());
        }));
        l.add(during(t, "Pogo", "They can't stop bouncing.", p -> { p.resetFallDistance(); if (p.onGround() && p.tickCount % 4 == 0) push(p, p.getDeltaMovement().x, .9, p.getDeltaMovement().z); }, Friends::soft));
        l.add(during(t, "Levitate", "Floats them into the sky.", p -> { p.resetFallDistance(); MobEffectInstance i = p.getEffect(MobEffects.LEVITATION); if (i == null || ours(i) && i.getDuration() < 20) p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 60, 1, false, false, false)); },
            p -> { if (ours(p.getEffect(MobEffects.LEVITATION))) p.removeEffect(MobEffects.LEVITATION); soft(p); }));
        l.add(during(t, "Spin Cycle", "Keeps turning them round.", p -> { if (p.tickCount % 2 == 0) nudge(p, 22, 0); }, p -> {}));
        l.add(during(t, "Earthquake", "Shakes their view.", p -> {
            if (p.tickCount % 2 == 0) nudge(p, (p.getRandom().nextFloat() - .5f) * 5, (p.getRandom().nextFloat() - .5f) * 4);
            if (p.tickCount % 24 == 0) behind(p, SoundEvents.LIGHTNING_BOLT_THUNDER, .5f, .5f);
        }, p -> {}));
        l.add(during(t, "Disco", "A light show follows them.", p -> {
            float h = p.tickCount % 40 / 40f; int c = java.awt.Color.HSBtoRGB(h, .8f, 1) & 0xFFFFFF;
            for (int i = 0; i < 6; i++) { double a = p.tickCount * .3 + i * Math.PI / 3; p.level().sendParticles(new DustParticleOptions(c, 1.6f), p.getX() + Math.cos(a) * 1.4, p.getY() + 1 + Math.sin(p.tickCount * .2 + i) * .9, p.getZ() + Math.sin(a) * 1.4, 1, 0, 0, 0, 0); }
            if (p.tickCount % 5 == 0) behind(p, SoundEvents.EXPERIENCE_ORB_PICKUP, .35f, .6f + new float[]{0, .25f, .5f, .75f, .5f, .25f, 1, .5f}[p.tickCount / 5 % 8]);
        }, p -> {}));
        l.add(during(t, "Cat Choir", "Meowing, from everywhere.", p -> { if (p.getRandom().nextInt(14) == 0) behind(p, SoundEvents.CAT_AMBIENT, 1, .5f + p.getRandom().nextFloat() * 1.3f); }, p -> {}));
        l.add(during(t, "Warden Near", "A heartbeat behind them.", p -> { if (p.tickCount % 22 == 0) behind(p, SoundEvents.WARDEN_HEARTBEAT, 2, 1); if (p.getRandom().nextInt(500) == 0) behind(p, SoundEvents.WARDEN_ROAR, 1.5f, 1); }, p -> {}));
        l.add(new ToFriends(t, "Tractor Beam", "Drags them towards you.") {
            @Override protected void act(ServerPlayer you, ServerPlayer p) {
                if (you.level() != p.level() || p.tickCount % 2 != 0) return;
                Vec3 d = you.position().subtract(p.position()); p.resetFallDistance();
                if (d.length() > 3) { d = d.normalize().scale(.75); push(p, d.x, d.y < -.2 ? d.y : Math.max(d.y, .12), d.z); }
            }
            @Override protected void end(ServerPlayer p) { soft(p); }
        });
        l.add(attribute("Too Fast", "Far too much speed.", 4, List.of(Attributes.MOVEMENT_SPEED)));
        l.add(attribute("Short Arms", "They can barely reach a thing.", -.7, List.of(Attributes.BLOCK_INTERACTION_RANGE, Attributes.ENTITY_INTERACTION_RANGE)));
    }
}
