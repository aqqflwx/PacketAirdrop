package org.aqqflwx.packetairdrop.render;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.User;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.UnmodifiableView;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Decides who sees the scene. Main thread only, except {@link #clientWasReset}. */
final class ViewerTracker {

    /** Added to the distance to leave, so that the scene does not blink for a player walking along the edge. */
    private static final double LEAVE_MARGIN = 8;

    record Changes(@NotNull List<Viewer> joined, @NotNull List<Viewer> left) {
    }

    /** Kept apart from the location, which throws once the world is unloaded. */
    private final World world;
    private final Location center;
    private final double viewDistance;

    private final Map<UUID, Viewer> viewers = new HashMap<>();
    private final Set<UUID> resetClients = ConcurrentHashMap.newKeySet();

    ViewerTracker(@NotNull Location center, double viewDistance) {
        this.world = center.getWorld();
        this.center = center;
        this.viewDistance = viewDistance;
    }

    @NotNull @UnmodifiableView Collection<Viewer> viewers() {
        return Collections.unmodifiableCollection(viewers.values());
    }

    /** The client has dropped all its entities: respawn, another world, or a plugin that refreshes the player. */
    void clientWasReset(@NotNull UUID player) {
        resetClients.add(player);
    }

    /** {@code left} holds only those who still have the entities and must be told to remove them. */
    @NotNull Changes refresh() {
        resetClients.removeIf(player -> {
            viewers.remove(player);
            return true;
        });

        List<Viewer> joined = new ArrayList<>();
        List<Viewer> left = new ArrayList<>();
        Map<UUID, Viewer> previous = new HashMap<>(viewers);
        viewers.clear();
        for (Player player : world.getPlayers()) {
            User user = PacketEvents.getAPI().getPlayerManager().getUser(player);
            if (user == null) {
                continue;
            }
            // After a quick rejoin the player has a new connection, and the old one does not count
            Viewer known = previous.get(player.getUniqueId());
            boolean wasViewer = known != null && known.user() == user;
            if (wasViewer ? isWithin(player, viewDistance + LEAVE_MARGIN) : canJoin(player, user)) {
                Viewer viewer = new Viewer(player, user);
                viewers.put(player.getUniqueId(), viewer);
                if (!wasViewer) {
                    joined.add(viewer);
                }
            } else if (wasViewer) {
                left.add(known);
            }
        }
        // Those who quit or changed the world are simply forgotten: their clients have no entities to remove
        return new Changes(joined, left);
    }

    private boolean canJoin(Player player, User user) {
        return isWithin(player, viewDistance)
                // Older clients cannot turn displays smoothly
                && user.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_20_2)
                // The client neither draws nor moves entities in a chunk it has not received yet.
                // Player#isChunkSent is always false on Paper 1.21.4: it reads a vanilla field that Paper never fills.
                // This method copies the whole set, so it is called last and only for those who are about to join.
                && player.getSentChunkKeys().contains(Chunk.getChunkKey(center));
    }

    private boolean isWithin(Player player, double distance) {
        return player.getLocation().distanceSquared(center) <= distance * distance;
    }
}
