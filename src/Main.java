import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

public class Main {
    public static void main(String[] args) {
        if (args.length != 1) {
            System.err.println("Usage: ./graph_solution path/to/graph.csv");
            System.exit(1);
        }

        try {
            GraphData graphData = parseGraph(args[0]);

            boolean isDag = isDAG(graphData);
            int maxInDegree = getMaxDegree(graphData.inDegree, graphData.nodes);
            int maxOutDegree = getMaxDegree(graphData.outDegree, graphData.nodes);

            double[] pageRankRange = computePageRankMinMax(graphData, 0.85, 20);
            double prMax = pageRankRange[0];
            double prMin = pageRankRange[1];

            System.out.println("is_dag: " + (isDag ? "true" : "false"));
            System.out.println("max_in_degree: " + maxInDegree);
            System.out.println("max_out_degree: " + maxOutDegree);
            System.out.printf(Locale.US, "pr_max: %.6f%n", prMax);
            System.out.printf(Locale.US, "pr_min: %.6f%n", prMin);
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(1);
        }
    }

    private static GraphData parseGraph(String filePath) throws IOException {
        Map<Integer, List<Integer>> adjacency = new HashMap<>();
        Map<Integer, Integer> inDegree = new HashMap<>();
        Map<Integer, Integer> outDegree = new HashMap<>();
        Set<Integer> nodes = new HashSet<>();

        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;
            int lineNumber = 0;

            while ((line = reader.readLine()) != null) {
                lineNumber++;
                line = line.trim();

                if (line.isEmpty()) {
                    continue;
                }

                String[] parts = line.split(",");
                if (parts.length != 2) {
                    throw new IllegalArgumentException(
                        "Invalid CSV format at line " + lineNumber + ": " + line
                    );
                }

                int source;
                int target;

                try {
                    source = Integer.parseInt(parts[0].trim());
                    target = Integer.parseInt(parts[1].trim());
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException(
                        "Invalid integer at line " + lineNumber + ": " + line
                    );
                }

                if (source < 0 || target < 0) {
                    throw new IllegalArgumentException(
                        "Node IDs must be non-negative at line " + lineNumber + ": " + line
                    );
                }

                adjacency.computeIfAbsent(source, k -> new ArrayList<>()).add(target);

                nodes.add(source);
                nodes.add(target);

                outDegree.put(source, outDegree.getOrDefault(source, 0) + 1);
                inDegree.put(target, inDegree.getOrDefault(target, 0) + 1);

                inDegree.putIfAbsent(source, inDegree.getOrDefault(source, 0));
                outDegree.putIfAbsent(target, outDegree.getOrDefault(target, 0));
            }
        }

        for (int node : nodes) {
            adjacency.putIfAbsent(node, new ArrayList<>());
            inDegree.putIfAbsent(node, 0);
            outDegree.putIfAbsent(node, 0);
        }

        return new GraphData(adjacency, inDegree, outDegree, nodes);
    }

    private static boolean isDAG(GraphData graphData) {
        Map<Integer, Integer> inDegreeCopy = new HashMap<>(graphData.inDegree);
        Queue<Integer> queue = new ArrayDeque<>();

        for (int node : graphData.nodes) {
            if (inDegreeCopy.get(node) == 0) {
                queue.offer(node);
            }
        }

        int visitedCount = 0;

        while (!queue.isEmpty()) {
            int current = queue.poll();
            visitedCount++;

            for (int neighbor : graphData.adjacency.getOrDefault(current, Collections.emptyList())) {
                int updatedDegree = inDegreeCopy.get(neighbor) - 1;
                inDegreeCopy.put(neighbor, updatedDegree);

                if (updatedDegree == 0) {
                    queue.offer(neighbor);
                }
            }
        }

        return visitedCount == graphData.nodes.size();
    }

    private static int getMaxDegree(Map<Integer, Integer> degreeMap, Set<Integer> nodes) {
        int maxDegree = 0;
        for (int node : nodes) {
            maxDegree = Math.max(maxDegree, degreeMap.getOrDefault(node, 0));
        }
        return maxDegree;
    }

    private static double[] computePageRankMinMax(GraphData graphData, double dampingFactor, int iterations) {
        List<Integer> sortedNodes = new ArrayList<>(graphData.nodes);
        Collections.sort(sortedNodes);

        int n = sortedNodes.size();
        if (n == 0) {
            return new double[] {0.0, 0.0};
        }

        Map<Integer, Integer> nodeToIndex = new HashMap<>();
        for (int i = 0; i < sortedNodes.size(); i++) {
            nodeToIndex.put(sortedNodes.get(i), i);
        }

        double[] pageRank = new double[n];
        double initialValue = 1.0 / n;
        for (int i = 0; i < n; i++) {
            pageRank[i] = initialValue;
        }

        for (int iter = 0; iter < iterations; iter++) {
            double[] nextPageRank = new double[n];
            double baseValue = (1.0 - dampingFactor) / n;

            for (int i = 0; i < n; i++) {
                nextPageRank[i] = baseValue;
            }

            for (int sourceNode : sortedNodes) {
                int sourceIndex = nodeToIndex.get(sourceNode);
                List<Integer> neighbors = graphData.adjacency.getOrDefault(sourceNode, Collections.emptyList());

                if (neighbors.isEmpty()) {
                    double share = dampingFactor * pageRank[sourceIndex] / n;
                    for (int i = 0; i < n; i++) {
                        nextPageRank[i] += share;
                    }
                } else {
                    double share = dampingFactor * pageRank[sourceIndex] / neighbors.size();
                    for (int targetNode : neighbors) {
                        int targetIndex = nodeToIndex.get(targetNode);
                        nextPageRank[targetIndex] += share;
                    }
                }
            }

            pageRank = nextPageRank;
        }

        double max = Double.NEGATIVE_INFINITY;
        double min = Double.POSITIVE_INFINITY;

        for (double value : pageRank) {
            max = Math.max(max, value);
            min = Math.min(min, value);
        }

        return new double[] {max, min};
    }

    private static class GraphData {
        Map<Integer, List<Integer>> adjacency;
        Map<Integer, Integer> inDegree;
        Map<Integer, Integer> outDegree;
        Set<Integer> nodes;

        GraphData(Map<Integer, List<Integer>> adjacency,
                  Map<Integer, Integer> inDegree,
                  Map<Integer, Integer> outDegree,
                  Set<Integer> nodes) {
            this.adjacency = adjacency;
            this.inDegree = inDegree;
            this.outDegree = outDegree;
            this.nodes = nodes;
        }
    }
}