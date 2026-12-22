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

    private static final double ENTER_DISTANCE = 96;
    /** Larger than the distance to enter, so that the scene does not blink for a player walking along the edge. */
    private static final double LEAVE_DISTANCE = 104;

    record Changes(@NotNull List<User> joined, @NotNull List<User> left) {
    }

    /** Kept apart from the location, which throws once the world is unloaded. */
    private final World world;
    private final Location center;

    private final Map<UUID, User> viewers = new HashMap<>();
    private final Set<UUID> resetClients = ConcurrentHashMap.newKeySet();

    ViewerTracker(@NotNull Location center) {
        this.world = center.getWorld();
        this.center = center;
    }

    @NotNull @UnmodifiableView Collection<User> viewers() {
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

        List<User> joined = new ArrayList<>();
        List<User> left = new ArrayList<>();
        Map<UUID, User> previous = new HashMap<>(viewers);
        viewers.clear();
        for (Player player : world.getPlayers()) {
            User user = PacketEvents.getAPI().getPlayerManager().getUser(player);
            if (user == null) {
                continue;
            }
            // After a quick rejoin the player has a new connection, and the old one does not count
            boolean wasViewer = previous.get(player.getUniqueId()) == user;
            if (wasViewer ? isWithin(player, LEAVE_DISTANCE) : canJoin(player, user)) {
                viewers.put(player.getUniqueId(), user);
                if (!wasViewer) {
                    joined.add(user);
                }
            } else if (wasViewer) {
                left.add(user);
            }
        }
        // Those who quit or changed the world are simply forgotten: their clients have no entities to remove
        return new Changes(joined, left);
    }

    private boolean canJoin(Player player, User user) {
        return isWithin(player, ENTER_DISTANCE)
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
