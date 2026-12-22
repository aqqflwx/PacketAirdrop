package org.aqqflwx.packetairdrop.render;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import lombok.RequiredArgsConstructor;
import org.aqqflwx.packetairdrop.event.Airdrop;
import org.aqqflwx.packetairdrop.event.AirdropListener;
import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.aqqflwx.packetairdrop.scene.SealedScene;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.logging.Logger;

/** Shows the airdrop to nearby players. Follows its phases and never changes them. */
@RequiredArgsConstructor
public final class SceneRenderer extends PacketListenerAbstract implements AirdropListener {

    private final Server server;
    private final Logger logger;
    private final BooleanSupplier debugEnabled;

    private Airdrop airdrop;
    private boolean debug;
    /** Read from network threads by {@link #onPacketSend}. */
    private volatile ActiveScene scene;

    public void register() {
        PacketEvents.getAPI().getEventManager().registerListener(this);
    }

    public void unregister() {
        PacketEvents.getAPI().getEventManager().unregisterListener(this);
    }

    @Override
    public void onPhaseChange(@NotNull Airdrop airdrop, @NotNull AirdropPhase phase) {
        removeScene();
        if (phase != AirdropPhase.SEALED) {
            return;
        }
        AirdropPosition position = airdrop.getPosition();
        World world = server.getWorld(position.world());
        if (world == null) {
            logger.warning("World '" + position.world() + "' is not loaded, the airdrop has no scene");
            return;
        }
        this.airdrop = airdrop;
        debug = debugEnabled.getAsBoolean();
        scene = new ActiveScene(new SealedScene(airdrop.getDurations().ticks(phase)), new Location(world,
                position.x() + 0.5, position.y() + SealedScene.CORE_HEIGHT, position.z() + 0.5));
        if (debug) {
            logger.info("Scene started in world '" + world.getName() + "' at " + position.x() + " " + position.y()
                    + " " + position.z());
        }
    }

    /** Must be called every tick, after the airdrop itself. */
    public void tick() {
        if (scene != null) {
            scene.update(airdrop.getPhaseTick()).filter(report -> debug).ifPresent(logger::info);
        }
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        ActiveScene current = scene;
        UUID player = event.getUser().getUUID();
        if (current != null && player != null && event.getPacketType() == PacketType.Play.Server.RESPAWN) {
            current.clientWasReset(player);
        }
    }

    private void removeScene() {
        if (scene != null) {
            scene.remove();
            scene = null;
            airdrop = null;
        }
    }
}
