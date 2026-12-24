package colorimetry_test.utils;

import colorimetry.ColorSpace;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.xyz.XyzE;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;

/**
 * Utilities for working with the color space tree: building parent-children
 * maps, undirected adjacency, BFS traversal, and diameter computation.
 */
public final class TreeUtil {
    private TreeUtil() {}

    /**
     * Builds a directed parent to children map from the registry.
     * The root (XyzE) is always included as a key.
     *
     * @return ordered map of parent to list of children
     */
    public static Map<ColorSpace, List<ColorSpace>> buildTree() {
        Map<ColorSpace, List<ColorSpace>> tree = new LinkedHashMap<>();
        tree.put(XyzE.INSTANCE, new ArrayList<>());

        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            tree.putIfAbsent(space, new ArrayList<>());
            ColorSpace parent = space.parentSpace();

            if (parent != null) {
                tree.computeIfAbsent(parent, k -> new ArrayList<>()).add(space);
            }
        }

        return tree;
    }

    /**
     * Builds an undirected adjacency list from the registry.
     * Each space maps to its parent and all its children.
     *
     * @return map of each space to its neighbors
     */
    public static Map<ColorSpace, List<ColorSpace>> buildAdjacency() {
        Map<ColorSpace, List<ColorSpace>> adj = new HashMap<>();
        adj.put(XyzE.INSTANCE, new ArrayList<>());

        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            adj.putIfAbsent(space, new ArrayList<>());
            ColorSpace parent = space.parentSpace();

            if (parent != null) {
                adj.computeIfAbsent(parent, k -> new ArrayList<>()).add(space);
                adj.get(space).add(parent);
            }
        }

        return adj;
    }

    /**
     * BFS from a start node, returns the farthest node found.
     *
     * @param start starting space
     * @param adj undirected adjacency list
     * @return the space farthest from start
     */
    public static ColorSpace bfsFarthest(ColorSpace start, Map<ColorSpace, List<ColorSpace>> adj) {
        Map<ColorSpace, Integer> dist = new HashMap<>();
        Queue<ColorSpace> queue = new LinkedList<>();

        dist.put(start, 0);
        queue.add(start);

        ColorSpace farthest = start;
        int maxDist = 0;

        while (!queue.isEmpty()) {
            ColorSpace current = queue.poll();
            int d = dist.get(current);

            for (ColorSpace neighbor : adj.getOrDefault(current, Collections.emptyList())) {
                if (!dist.containsKey(neighbor)) {
                    dist.put(neighbor, d + 1);
                    queue.add(neighbor);

                    if (d + 1 > maxDist) {
                        maxDist = d + 1;
                        farthest = neighbor;
                    }
                }
            }
        }

        return farthest;
    }

    /**
     * Computes the BFS distance between two nodes.
     *
     * @param a first space
     * @param b second space
     * @param adj undirected adjacency list
     * @return number of edges between a and b, or -1 if unreachable
     */
    public static int bfsDistance(ColorSpace a, ColorSpace b, Map<ColorSpace, List<ColorSpace>> adj) {
        if (a == b) {
            return 0;
        }

        Map<ColorSpace, Integer> dist = new HashMap<>();
        Queue<ColorSpace> queue = new LinkedList<>();

        dist.put(a, 0);
        queue.add(a);

        while (!queue.isEmpty()) {
            ColorSpace current = queue.poll();

            if (current == b) {
                return dist.get(current);
            }

            for (ColorSpace neighbor : adj.getOrDefault(current, Collections.emptyList())) {
                if (!dist.containsKey(neighbor)) {
                    dist.put(neighbor, dist.get(current) + 1);
                    queue.add(neighbor);
                }
            }
        }

        return -1;
    }

    /**
     * Finds the tree diameter: the most distant pair of spaces.
     * Uses two BFS traversals from the root.
     *
     * @param adj undirected adjacency list
     * @return {endpointA, endpointB} the most distant pair
     */
    public static ColorSpace[] findDiameter(Map<ColorSpace, List<ColorSpace>> adj) {
        ColorSpace a = bfsFarthest(XyzE.INSTANCE, adj);
        ColorSpace b = bfsFarthest(a, adj);

        return new ColorSpace[] {a, b};
    }
}
