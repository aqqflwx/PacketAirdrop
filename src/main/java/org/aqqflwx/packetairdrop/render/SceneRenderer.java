package org.aqqflwx.packetairdrop.render;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import lombok.RequiredArgsConstructor;
import org.aqqflwx.packetairdrop.event.Airdrop;
import org.aqqflwx.packetairdrop.event.AirdropListener;
import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Logger;

/** Shows the airdrop to nearby players. Follows its phases and never changes them. */
@RequiredArgsConstructor
public final class SceneRenderer extends PacketListenerAbstract implements AirdropListener {

    private final Server server;
    private final Logger logger;
    private final Supplier<VisualSettings> currentSettings;
    private final BooleanSupplier debugEnabled;
    private final Consumer<Player> onCapsuleClick;

    private boolean debug;
    /** Read from network threads. */
    private volatile ActiveScene scene;

    public void register() {
        PacketEvents.getAPI().getEventManager().registerListener(this);
    }

    public void unregister() {
        PacketEvents.getAPI().getEventManager().unregisterListener(this);
    }

    @Override
    public void onPhaseChange(@NotNull Airdrop airdrop, @NotNull AirdropPhase phase) {
        if (phase.isFinal()) {
            removeScene();
            return;
        }
        if (phase == AirdropPhase.ANNOUNCED && scene == null) {
            createScene(airdrop);
        }
        if (scene != null) {
            scene.phaseChanged(phase);
        }
    }

    /** Must be called every tick, after the airdrop itself. */
    public void tick() {
        if (scene != null) {
            scene.update().filter(report -> debug).ifPresent(logger::info);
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

    /** Only compares the entity id; the click itself is handled on the main thread. */
    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        ActiveScene current = scene;
        UUID player = event.getUser().getUUID();
        if (current == null || player == null || event.getPacketType() != PacketType.Play.Client.INTERACT_ENTITY) {
            return;
        }
        WrapperPlayClientInteractEntity packet = new WrapperPlayClientInteractEntity(event);
        boolean attack = packet.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK;
        if (current.click(player, packet.getEntityId(), attack)) {
            event.setCancelled(true);
        }
    }

    private void createScene(Airdrop airdrop) {
        AirdropPosition position = airdrop.getPosition();
        World world = server.getWorld(position.world());
        if (world == null) {
            logger.warning("World '" + position.world() + "' is not loaded, the airdrop has no scene");
            return;
        }
        debug = debugEnabled.getAsBoolean();
        scene = new ActiveScene(airdrop, world, currentSettings.get(), onCapsuleClick);
        if (debug) {
            logger.info("Scene started in world '" + world.getName() + "' at " + position.x() + " " + position.y()
                    + " " + position.z());
        }
    }

    private void removeScene() {
        if (scene != null) {
            scene.remove();
            scene = null;
        }
    }
}
