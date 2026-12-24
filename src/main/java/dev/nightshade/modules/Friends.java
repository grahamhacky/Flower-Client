package dev.nightshade.modules;

import dev.nightshade.core.Module;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Pranks and help for friends who joined your world. All of it is done by your world's own server, so there is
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
    }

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
    private static void move(ServerPlayer p, ServerPlayer to) { move(p, to.level(), to.position(), to.getYRot(), to.getXRot()); }
    private static void move(ServerPlayer p, ServerLevel l, Vec3 at, float yaw, float pitch) { p.teleportTo(l, at.x, at.y, at.z, Set.of(), yaw, pitch, true); p.resetFallDistance(); }
    private static void abilities(ServerPlayer p) { p.gameMode.getGameModeForPlayer().updatePlayerAbilities(p.getAbilities()); p.onUpdateAbilities(); }

    // ---------------------------------------------------------------- what
    public static void add(List<Module> l) {
        Module.Category t = Module.Category.TROLL, f = Module.Category.FRIENDS;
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

        l.add(once(f, "Bring", "Brings them to you.", (you, p) -> move(p, you)));
        l.add(once(f, "Go To", "Takes you to them.", (you, p) -> move(you, p)));
        l.add(once(f, "Swap Places", "You two trade spots.", (you, p) -> {
            ServerLevel l0 = you.level(); Vec3 at = you.position(); float yaw = you.getYRot(), pitch = you.getXRot();
            move(you, p); move(p, l0, at, yaw, pitch);
        }));
        l.add(once(f, "Heal", "Full health and food.", (you, p) -> { p.setHealth(p.getMaxHealth()); p.getFoodData().setFoodLevel(20); p.clearFire(); }));
        l.add(during(f, "Share Flying", "Lets them fly too.", p -> { if (!p.getAbilities().mayfly) { p.getAbilities().mayfly = true; p.onUpdateAbilities(); } }, p -> { abilities(p); p.resetFallDistance(); }));
        l.add(during(f, "Protect", "Nothing can hurt them.", p -> { if (!p.getAbilities().invulnerable) { p.getAbilities().invulnerable = true; p.onUpdateAbilities(); } }, Friends::abilities));
        l.add(effect(f, "Highlight", "Outlines them for everyone.", MobEffects.GLOWING));
    }
}
