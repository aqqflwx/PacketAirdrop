package org.aqqflwx.packetairdrop.scene;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Remembers what clients have been told and works out what has to be sent for the next tick. */
public final class SceneProgress {

    /**
     * A new entity that is told to move at once jumps to the end: the client has not drawn its first state yet.
     */
    private static final int TICKS_BEFORE_FIRST_MOVE = 2;

    /** @param moved pieces with a new target, {@code turned} with a new yaw, {@code restyled} with a new kind */
    public record Changes(@NotNull @Unmodifiable List<Piece> spawned, @NotNull @Unmodifiable List<Piece> moved,
                          @NotNull @Unmodifiable List<Piece> turned, @NotNull @Unmodifiable List<Piece> restyled,
                          @NotNull @Unmodifiable List<Integer> removed) {

        /** One packet per change, all removals in one, and three per spawned piece: entity, data and turn. */
        public int packets() {
            return spawned.size() * 3 + moved.size() + turned.size() + restyled.size() + (removed.isEmpty() ? 0 : 1);
        }
    }

    private static final class Known {
        private int age;
        private Transform target;
        private PieceKind kind;
        private float spin;
    }

    private final Map<Integer, Known> known = new HashMap<>();

    /** Must be called every tick. */
    public @NotNull Changes advance(@NotNull List<Piece> pieces, int tick) {
        List<Piece> spawned = new ArrayList<>();
        List<Piece> moved = new ArrayList<>();
        List<Piece> turned = new ArrayList<>();
        List<Piece> restyled = new ArrayList<>();
        for (Piece piece : pieces) {
            Known state = known.get(piece.index());
            if (state == null) {
                state = new Known();
                state.target = piece.transform();
                known.put(piece.index(), state);
                spawned.add(piece);
            } else {
                state.age++;
                if (state.age >= TICKS_BEFORE_FIRST_MOVE && !state.target.equals(piece.target())) {
                    state.target = piece.target();
                    moved.add(piece);
                }
                if (state.spin != piece.spin() || piece.spin() != 0 && tick % SpinKeyframes.INTERVAL == 0) {
                    turned.add(piece);
                }
                if (state.kind != piece.kind()) {
                    restyled.add(piece);
                }
            }
            state.kind = piece.kind();
            state.spin = piece.spin();
        }
        Set<Integer> present = pieces.stream().map(Piece::index).collect(Collectors.toSet());
        List<Integer> removed = known.keySet().stream().filter(index -> !present.contains(index)).toList();
        removed.forEach(known::remove);
        return new Changes(List.copyOf(spawned), List.copyOf(moved), List.copyOf(turned), List.copyOf(restyled), removed);
    }
}
