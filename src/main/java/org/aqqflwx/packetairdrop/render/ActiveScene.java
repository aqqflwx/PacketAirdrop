package org.aqqflwx.packetairdrop.render;

import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBundle;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import org.aqqflwx.packetairdrop.scene.Piece;
import org.aqqflwx.packetairdrop.scene.PieceKind;
import org.aqqflwx.packetairdrop.scene.SealedScene;
import org.aqqflwx.packetairdrop.scene.SpinKeyframes;
import org.bukkit.Location;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/** One scene in one place: sends viewers the difference between ticks and newcomers the whole picture. */
final class ActiveScene {

    private final SealedScene scene;
    private final Vector3d anchor;
    private final ViewerTracker tracker;
    private final Map<PieceKind, Integer> blockStates = new EnumMap<>(PieceKind.class);
    private final Map<Integer, VirtualDisplay> displays = new HashMap<>();
    private final PacketStats stats = new PacketStats();

    ActiveScene(@NotNull SealedScene scene, @NotNull Location anchor) {
        this.scene = scene;
        this.anchor = new Vector3d(anchor.getX(), anchor.getY(), anchor.getZ());
        this.tracker = new ViewerTracker(anchor);
        blockStates.put(PieceKind.CORE, blockState(Material.AMETHYST_BLOCK));
        blockStates.put(PieceKind.SHARD, blockState(Material.CRYING_OBSIDIAN));
    }

    /** Must be called every tick. Returns packet statistics when a new report is ready. */
    @NotNull Optional<String> update(int tick) {
        ViewerTracker.Changes changes = tracker.refresh();
        if (!changes.left().isEmpty()) {
            send(changes.left(), List.of(destroy(displays.values())));
        }

        List<Piece> pieces = scene.at(tick);
        List<PacketWrapper<?>> difference = applyDifference(pieces, tick);
        List<User> watching = new ArrayList<>(tracker.viewers());
        watching.removeAll(changes.joined());
        send(watching, difference);

        if (!changes.joined().isEmpty()) {
            List<PacketWrapper<?>> picture = new ArrayList<>();
            pieces.forEach(piece -> picture.addAll(displays.get(piece.index()).spawn(piece)));
            send(changes.joined(), picture);
        }
        return stats.tick(tracker.viewers().size());
    }

    void remove() {
        send(tracker.viewers(), List.of(destroy(displays.values())));
        displays.clear();
    }

    void clientWasReset(@NotNull UUID player) {
        tracker.clientWasReset(player);
    }

    private List<PacketWrapper<?>> applyDifference(List<Piece> pieces, int tick) {
        List<PacketWrapper<?>> packets = new ArrayList<>();
        for (Piece piece : pieces) {
            VirtualDisplay display = displays.get(piece.index());
            if (display == null) {
                display = new VirtualDisplay(anchor, blockStates.get(piece.kind()), piece.target());
                displays.put(piece.index(), display);
                packets.addAll(display.spawn(piece));
                continue;
            }
            if (display.needsTransform(piece)) {
                packets.add(display.transform(piece));
            }
            if (tick % SpinKeyframes.INTERVAL == 0) {
                packets.add(display.turn(piece));
            }
        }

        Map<Integer, VirtualDisplay> gone = new HashMap<>(displays);
        gone.keySet().removeAll(pieces.stream().map(Piece::index).collect(Collectors.toSet()));
        if (!gone.isEmpty()) {
            packets.add(destroy(gone.values()));
            displays.keySet().removeAll(gone.keySet());
        }
        return packets;
    }

    /** Sends the packets as a bundle: the client applies them all in the same frame. */
    private void send(Iterable<User> receivers, List<PacketWrapper<?>> packets) {
        if (packets.isEmpty()) {
            return;
        }
        for (User user : receivers) {
            user.writePacket(new WrapperPlayServerBundle());
            packets.forEach(user::writePacket);
            user.sendPacket(new WrapperPlayServerBundle());
            stats.sent(packets.size() + 2);
        }
    }

    private static PacketWrapper<?> destroy(Iterable<VirtualDisplay> displays) {
        List<Integer> ids = new ArrayList<>();
        displays.forEach(display -> ids.add(display.getEntityId()));
        return new WrapperPlayServerDestroyEntities(ids.stream().mapToInt(Integer::intValue).toArray());
    }

    private static int blockState(Material material) {
        return SpigotConversionUtil.fromBukkitBlockData(material.createBlockData()).getGlobalId();
    }
}
