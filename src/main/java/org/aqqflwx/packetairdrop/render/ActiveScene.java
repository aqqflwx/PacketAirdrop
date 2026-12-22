package org.aqqflwx.packetairdrop.render;

import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBundle;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import org.aqqflwx.packetairdrop.event.Airdrop;
import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.aqqflwx.packetairdrop.loot.LootItems;
import org.aqqflwx.packetairdrop.loot.Rarity;
import org.aqqflwx.packetairdrop.loot.RolledLoot;
import org.aqqflwx.packetairdrop.scene.Cue;
import org.aqqflwx.packetairdrop.scene.LootOrbit;
import org.aqqflwx.packetairdrop.scene.Piece;
import org.aqqflwx.packetairdrop.scene.PieceKind;
import org.aqqflwx.packetairdrop.scene.RiftScene;
import org.aqqflwx.packetairdrop.scene.SceneProgress;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.stream.IntStream;

/** One airdrop on the screens of its viewers: sends them what changes and newcomers the whole picture. */
final class ActiveScene {

    /** The client draws displays up to 64 blocks times this. Doubled to keep the distance at a 50% entity setting. */
    private static final float VIEW_RANGE_PER_BLOCK = 2f / 64;

    private final Airdrop airdrop;
    private final World world;
    private final VisualSettings settings;
    private final Vector3d anchor;
    private final ViewerTracker tracker;
    private final Effects effects;
    private final BlockData shardBlock;
    /** Indexes of the loot shown above the flower, the rarest first in case not all of it fits. */
    private final List<Integer> shownLoot;
    private final List<ItemStack> items;
    private final Rarity bestRarity;
    private final Consumer<Player> onClick;

    private final SceneProgress progress = new SceneProgress();
    private final Map<Integer, VirtualDisplay> displays = new HashMap<>();
    private final PacketStats stats = new PacketStats();

    /** Players who clicked since the last tick. Sets, because one click may come as several packets. */
    private final Set<UUID> clicks = ConcurrentHashMap.newKeySet();
    private final Set<UUID> attacks = ConcurrentHashMap.newKeySet();
    /** Null unless the airdrop is open. Read from network threads. */
    private volatile ClickTarget clickTarget;

    private Ground ground = Ground.nothing();
    private RiftScene scene;
    private Looks looks;

    ActiveScene(@NotNull Airdrop airdrop, @NotNull World world, @NotNull VisualSettings settings,
                @NotNull Consumer<Player> onClick) {
        this.airdrop = airdrop;
        this.world = world;
        this.settings = settings;
        this.onClick = onClick;
        AirdropPosition position = airdrop.getPosition();
        Location center = new Location(world, position.x() + 0.5, position.y(), position.z() + 0.5);
        anchor = new Vector3d(center.getX(), center.getY(), center.getZ());
        tracker = new ViewerTracker(center, settings.viewDistance());
        shardBlock = Registry.MATERIAL.getOrThrow(settings.shardBlock()).createBlockData();
        List<RolledLoot> loot = airdrop.getLoot();
        shownLoot = IntStream.range(0, loot.size()).boxed()
                .sorted(Comparator.comparing((Integer index) -> loot.get(index).entry().rarity()).reversed())
                .limit(LootOrbit.MAX_ITEMS).toList();
        items = shownLoot.stream().map(index -> LootItems.create(loot.get(index))).toList();
        bestRarity = loot.stream().map(item -> item.entry().rarity()).max(Comparator.naturalOrder())
                .orElse(Rarity.COMMON);
        effects = new Effects(center, shardBlock, bestRarity);
        rebuild();
    }

    /** The ground is read right before the impact: players may have built or dug there since the announcement. */
    void phaseChanged(@NotNull AirdropPhase phase) {
        boolean waveIsNear = phase == AirdropPhase.FALLING
                || phase == AirdropPhase.IMPACT && ground.blocks().isEmpty();
        if (waveIsNear) {
            ground = Ground.read(world, airdrop.getPosition());
            rebuild();
        }
    }

    /** Must be called every tick. Returns packet statistics when a new report is ready. */
    @NotNull Optional<String> update() {
        AirdropPhase phase = airdrop.getPhase();
        int tick = airdrop.getPhaseTick();

        ViewerTracker.Changes viewers = tracker.refresh();
        if (!viewers.left().isEmpty()) {
            send(viewers.left(), destroyAll());
        }

        List<Cue> cues = new ArrayList<>(scene.cuesAt(phase, tick));
        List<Piece> pieces = withoutTaken(scene.at(phase, tick), cues);
        List<PacketWrapper<?>> difference = apply(progress.advance(pieces, tick));
        difference.addAll(updateClickTarget(phase));
        List<Viewer> watching = new ArrayList<>(tracker.viewers());
        watching.removeAll(viewers.joined());
        send(watching, difference);

        if (!viewers.joined().isEmpty()) {
            List<PacketWrapper<?>> picture = new ArrayList<>();
            pieces.forEach(piece -> picture.addAll(displays.get(piece.index()).spawn(piece, looks.of(piece))));
            if (clickTarget != null) {
                picture.addAll(clickTarget.spawn());
            }
            send(viewers.joined(), picture);
        }

        for (Cue cue : cues) {
            BlockData dust = ground.middle().orElseGet(Material.STONE::createBlockData);
            stats.sent(effects.play(cue, dust, tracker.viewers()) * tracker.viewers().size());
        }
        handleClicks();
        return stats.tick(tracker.viewers().size());
    }

    void remove() {
        send(tracker.viewers(), destroyAll());
        displays.clear();
        clickTarget = null;
    }

    /** Called from network threads. Returns whether the click was meant for this scene. */
    boolean click(@NotNull UUID player, int entityId, boolean attack) {
        ClickTarget target = clickTarget;
        if (target == null || target.getEntityId() != entityId) {
            return false;
        }
        (attack ? attacks : clicks).add(player);
        return true;
    }

    private void handleClicks() {
        for (Viewer viewer : List.copyOf(tracker.viewers())) {
            UUID id = viewer.player().getUniqueId();
            if (attacks.remove(id)) {
                attackThrough(viewer.player());
            }
            if (clicks.remove(id) && clickTarget != null) {
                onClick.accept(viewer.player());
            }
        }
        attacks.clear();
        clicks.clear();
    }

    /** The box must not shield anyone: a hit on it goes to the player behind it, as if the box were not there. */
    private void attackThrough(Player attacker) {
        AttributeInstance reach = attacker.getAttribute(Attribute.ENTITY_INTERACTION_RANGE);
        if (reach == null || attacker.isDead() || attacker.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        Location eyes = attacker.getEyeLocation();
        RayTraceResult hit = attacker.getWorld().rayTrace(eyes, eyes.getDirection(), reach.getValue(),
                FluidCollisionMode.NEVER, true, 0,
                entity -> entity instanceof Player target && target != attacker && attacker.canSee(target)
                        && target.getGameMode() != GameMode.SPECTATOR);
        if (hit != null && hit.getHitEntity() != null) {
            attacker.attack(hit.getHitEntity());
        }
    }

    /** The box exists only while there is something to take. */
    private List<PacketWrapper<?>> updateClickTarget(AirdropPhase phase) {
        ClickTarget target = clickTarget;
        if (phase == AirdropPhase.OPEN && target == null) {
            clickTarget = new ClickTarget(anchor);
            return clickTarget.spawn();
        }
        if (phase != AirdropPhase.OPEN && target != null) {
            clickTarget = null;
            return List.of(new WrapperPlayServerDestroyEntities(target.getEntityId()));
        }
        return List.of();
    }

    /** Drops the items that players already have and adds an effect for each that has just been taken. */
    private List<Piece> withoutTaken(List<Piece> pieces, List<Cue> cues) {
        List<Piece> left = new ArrayList<>(pieces.size());
        for (Piece piece : pieces) {
            boolean taken = piece.kind() == PieceKind.ITEM
                    && airdrop.isTaken(shownLoot.get(piece.index() - LootOrbit.FIRST_INDEX));
            if (!taken) {
                left.add(piece);
            } else if (displays.containsKey(piece.index())) {
                cues.add(Cue.taken(piece));
            }
        }
        return left;
    }

    void clientWasReset(@NotNull UUID player) {
        tracker.clientWasReset(player);
    }

    private void rebuild() {
        scene = new RiftScene(airdrop.getDurations(), settings.height(), items.size(), bestRarity,
                settings.groundWave() ? ground.blocks() : List.of());
        looks = new Looks(shardBlock, items, ground.looks());
    }

    private List<PacketWrapper<?>> apply(SceneProgress.Changes changes) {
        List<PacketWrapper<?>> packets = new ArrayList<>();
        for (Piece piece : changes.spawned()) {
            VirtualDisplay display = new VirtualDisplay(anchor, settings.viewDistance() * VIEW_RANGE_PER_BLOCK);
            displays.put(piece.index(), display);
            packets.addAll(display.spawn(piece, looks.of(piece)));
        }
        changes.restyled().forEach(piece -> packets.add(displays.get(piece.index()).restyle(looks.of(piece))));
        changes.moved().forEach(piece -> packets.add(displays.get(piece.index()).move(piece)));
        changes.turned().forEach(piece -> packets.add(displays.get(piece.index()).turn(piece)));
        if (!changes.removed().isEmpty()) {
            packets.add(destroy(changes.removed().stream().map(displays::remove).toList()));
        }
        return packets;
    }

    /** Sends the packets as a bundle: the client applies them all in the same frame. */
    private void send(Collection<Viewer> receivers, List<PacketWrapper<?>> packets) {
        if (packets.isEmpty()) {
            return;
        }
        for (Viewer viewer : receivers) {
            viewer.user().writePacket(new WrapperPlayServerBundle());
            packets.forEach(viewer.user()::writePacket);
            viewer.user().sendPacket(new WrapperPlayServerBundle());
            stats.sent(packets.size() + 2);
        }
    }

    private List<PacketWrapper<?>> destroyAll() {
        List<PacketWrapper<?>> packets = new ArrayList<>();
        if (!displays.isEmpty()) {
            packets.add(destroy(displays.values()));
        }
        if (clickTarget != null) {
            packets.add(new WrapperPlayServerDestroyEntities(clickTarget.getEntityId()));
        }
        return packets;
    }

    private static PacketWrapper<?> destroy(Collection<VirtualDisplay> displays) {
        return new WrapperPlayServerDestroyEntities(displays.stream().mapToInt(VirtualDisplay::getEntityId).toArray());
    }
}
