package sibarum.algcad.core;

import sibarum.algcad.core.lang.Line;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** What a button writes. {@code A} is the shape on the line the person is on, or the last one drawn; {@code B} the last but one. */
public enum Making {
    BALL("Ball", 0, "N: x² + y² + z² ≤ 1"),
    BOX("Box", 0, "N: x² ≤ 1/2 ∩ y² ≤ 1/2 ∩ z² ≤ 1/2"),
    CYLINDER("Cylinder", 0, "N: x² + y² ≤ 1/4 ∩ z² ≤ 1"),
    CONE("Cone", 0, "N: x² + y² ≤ (1 - z)²/4 ∩ 0 ≤ z ≤ 1"),
    RING("Ring", 0, "N: (√(x² + y²) - 1)² + z² ≤ 1/16"),
    GYROID("Gyroid", 0, "N: x² + y² + z² ≤ 1 ∩ (sin(5x) cos(5y) + sin(5y) cos(5z) + sin(5z) cos(5x))² ≤ 1/10"),
    JOIN("Join", 2, "N = B ∪ A"),
    CUT("Cut", 2, "N = B ∖ A"),
    OVERLAP("Overlap", 2, "N = B ∩ A"),
    BLEND("Blend", 2, "N = blend(B, A, 1/4)"),
    MOVE("Move", 1, "N = move(A, 1/2, 0, 0)"),
    TURN("Turn", 1, "N = turn(A, x, 1/8)"),
    SCALE("Scale", 1, "N = scale(A, 3/4)");

    public final String label;
    /** How many shapes it takes. */
    public final int takes;
    private final String writes;

    Making(String label, int takes, String writes) {
        this.label = label;
        this.takes = takes;
        this.writes = writes;
    }

    /** The line this writes, with the first letter nothing in {@code lines} uses for its name. */
    String line(List<Line> lines, String a, String b) {
        Set<String> used = new HashSet<>();
        lines.forEach(l -> used.addAll(List.of(l.text().split("[^\\p{L}\\p{N}_]+"))));
        String name = "";
        for (int round = 0; name.isEmpty(); round++) {
            for (char c = 'a'; c <= 'w' && name.isEmpty(); c++) {
                String free = round == 0 ? "" + c : "" + c + round;
                name = used.contains(free) ? "" : free;
            }
        }
        return writes.replace("N", name).replace("A", a).replace("B", b);
    }
}
