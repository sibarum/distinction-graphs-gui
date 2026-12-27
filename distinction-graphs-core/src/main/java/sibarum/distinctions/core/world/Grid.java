package sibarum.distinctions.core.world;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * A square lattice of any dimension, that does not wrap: a node's neighbours are one step away along one direction.
 *
 * @param sizes how many nodes there are along each direction
 */
public record Grid(List<Integer> sizes) implements Lattice<Grid.At> {

    /** A node, by its coordinates, each from 0. */
    public record At(List<Integer> along) {

        public At {
            along = List.copyOf(along);
        }

        public static At of(Integer... along) {
            return new At(List.of(along));
        }

        /** The node {@code by} steps away along one direction, whether or not a grid has it. */
        public At step(int direction, int by) {
            List<Integer> to = new ArrayList<>(along);
            to.set(direction, to.get(direction) + by);
            return new At(to);
        }

        @Override
        public String toString() {
            return along.stream().map(String::valueOf).collect(Collectors.joining(",", "(", ")"));
        }
    }

    public Grid {
        sizes = List.copyOf(sizes);
        if (sizes.isEmpty() || sizes.stream().anyMatch(s -> s < 1)) {
            throw new IllegalArgumentException("a grid has a direction, and a node along each");
        }
    }

    public static Grid of(Integer... sizes) {
        return new Grid(List.of(sizes));
    }

    public At centre() {
        return new At(sizes.stream().map(s -> s / 2).toList());
    }

    public boolean has(At n) {
        if (n.along().size() != sizes.size()) {
            return false;
        }
        for (int i = 0; i < sizes.size(); i++) {
            if (n.along().get(i) < 0 || n.along().get(i) >= sizes.get(i)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public List<At> nodes() {
        List<List<Integer>> all = List.of(List.of());
        for (int size : sizes) {
            List<List<Integer>> longer = new ArrayList<>();
            for (List<Integer> start : all) {
                for (int i = 0; i < size; i++) {
                    List<Integer> next = new ArrayList<>(start);
                    next.add(i);
                    longer.add(next);
                }
            }
            all = longer;
        }
        return all.stream().map(At::new).toList();
    }

    @Override
    public List<At> neighbours(At n) {
        List<At> out = new ArrayList<>();
        for (int i = 0; i < sizes.size(); i++) {
            for (int by : new int[] {-1, 1}) {
                At to = n.step(i, by);
                if (has(to)) {
                    out.add(to);
                }
            }
        }
        return out;
    }
}
