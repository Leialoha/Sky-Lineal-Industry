package dev.leialoha.mods.sli.weight;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.jspecify.annotations.Nullable;

public final class LoadPaths {
    public static final int GROUND = -1;
    public static final int UNBREAKABLE = 1 << 20;
    private static final int UNSET = -2;

    private final List<Node> nodes = new ArrayList<>();
    private boolean labelled;

    public enum Link {
        REST,
        SIDE,
        BACK,
        HANG,
        CHAIN_TOP,
        CHAIN_END
    }

    private record Arc(int to, Link link, int strength, int limit) {
    }

    private record Label(int side, int hang, boolean last) {
        static final Label STANDING = new Label(0, 0, false);

        boolean betterThan(@Nullable Label other) {
            if (other == null) {
                return true;
            }
            if (this.last != other.last) {
                return other.last;
            }
            int run = this.side + this.hang;
            int otherRun = other.side + other.hang;
            return run != otherRun ? run < otherRun : this.side < other.side;
        }
    }

    private static final class Node {
        final int weight;
        final List<Arc> arcs = new ArrayList<>(4);
        final List<Integer> carried = new ArrayList<>(4);
        @Nullable Label label;
        int parent = UNSET;

        Node(int weight) {
            this.weight = weight;
        }
    }

    public int add(int weight) {
        this.nodes.add(new Node(weight));
        return this.nodes.size() - 1;
    }

    public int size() {
        return this.nodes.size();
    }

    public void link(int from, int to, Link link, int strength, int limit) {
        this.nodes.get(from).arcs.add(new Arc(to, link, strength, limit));
        if (to != GROUND) {
            this.nodes.get(to).carried.add(from);
        }
    }

    public boolean held(int node) {
        this.label();
        return this.nodes.get(node).label != null;
    }

    private void label() {
        if (this.labelled) {
            return;
        }
        this.labelled = true;
        ArrayDeque<Integer> open = new ArrayDeque<>();
        for (int i = 0; i < this.nodes.size(); i++) {
            open.add(i);
        }
        while (!open.isEmpty()) {
            int index = open.poll();
            Node node = this.nodes.get(index);
            boolean improved = false;
            for (Arc arc : node.arcs) {
                Label label = this.through(arc);
                if (label != null && label.betterThan(node.label) && !this.reliesOn(arc.to, index)) {
                    node.label = label;
                    node.parent = arc.to;
                    improved = true;
                }
            }
            if (improved) {
                open.addAll(node.carried);
            }
        }
    }

    private boolean reliesOn(int node, int other) {
        while (node >= 0) {
            if (node == other) {
                return true;
            }
            node = this.nodes.get(node).parent;
        }
        return false;
    }

    private @Nullable Label through(Arc arc) {
        Label holder = arc.to == GROUND ? Label.STANDING : this.nodes.get(arc.to).label;
        if (holder == null || arc.strength <= 0) {
            return null;
        }
        if (arc.link == Link.REST) {
            return Label.STANDING;
        }
        if (holder.last) {
            return null;
        }
        return switch (arc.link) {
            case SIDE -> holder.side < arc.limit ? new Label(holder.side + 1, holder.hang, false) : null;
            case HANG -> holder.hang < arc.limit ? new Label(holder.side, holder.hang + 1, false) : null;
            case CHAIN_TOP -> arc.limit > 0 ? new Label(0, 1, false) : null;
            case BACK -> new Label(0, 0, true);
            default -> Label.STANDING;
        };
    }

    public Overload overload() {
        this.label();
        boolean[] failing = this.failing(1, 1);
        boolean[] weak = new boolean[failing.length];
        boolean any = false;
        for (int i = 0; i < failing.length; i++) {
            if (!failing[i]) {
                continue;
            }
            any = true;
            for (Arc arc : this.nodes.get(i).arcs) {
                if ((arc.to == GROUND || !failing[arc.to]) && this.through(arc) != null) {
                    weak[i] = true;
                    break;
                }
            }
        }
        return new Overload(failing, weak, any);
    }

    public boolean[] strained(int percent) {
        this.label();
        return this.failing(percent, 100);
    }

    public record Overload(boolean[] failing, boolean[] weak, boolean any) {
    }

    public int[] stress(int levels) {
        this.label();
        int[] stress = new int[this.nodes.size()];
        for (int level = 1; level <= levels; level++) {
            boolean[] failing = this.failing(level, levels);
            for (int i = 0; i < stress.length; i++) {
                if (failing[i]) {
                    stress[i]++;
                }
            }
        }
        return stress;
    }

    private boolean[] failing(int strengthScale, int weightScale) {
        int count = this.nodes.size();
        Flow flow = new Flow(count + 2);
        int source = count;
        int sink = count + 1;
        for (int i = 0; i < count; i++) {
            Node node = this.nodes.get(i);
            if (node.label == null) {
                continue;
            }
            flow.arc(source, i, node.weight * weightScale);
            for (Arc arc : node.arcs) {
                if (this.through(arc) != null) {
                    flow.arc(i, arc.to == GROUND ? sink : arc.to, arc.link == Link.REST ? UNBREAKABLE * weightScale : arc.strength * strengthScale);
                }
            }
        }
        flow.run(source, sink);
        return Arrays.copyOf(flow.reached(source), count);
    }

    private static final class Flow {
        private final int[] first;
        private final int[] depth;
        private final int[] cursor;
        private int[] next = new int[64];
        private int[] to = new int[64];
        private int[] room = new int[64];
        private int arcs;

        Flow(int nodes) {
            this.first = new int[nodes];
            this.depth = new int[nodes];
            this.cursor = new int[nodes];
            Arrays.fill(this.first, -1);
        }

        void arc(int from, int to, int room) {
            this.half(from, to, room);
            this.half(to, from, 0);
        }

        private void half(int from, int to, int room) {
            if (this.arcs == this.to.length) {
                this.next = Arrays.copyOf(this.next, this.arcs * 2);
                this.to = Arrays.copyOf(this.to, this.arcs * 2);
                this.room = Arrays.copyOf(this.room, this.arcs * 2);
            }
            this.to[this.arcs] = to;
            this.room[this.arcs] = room;
            this.next[this.arcs] = this.first[from];
            this.first[from] = this.arcs++;
        }

        void run(int source, int sink) {
            this.measure(source);
            while (this.depth[sink] >= 0) {
                System.arraycopy(this.first, 0, this.cursor, 0, this.first.length);
                while (this.push(source, sink, Integer.MAX_VALUE) > 0) {
                }
                this.measure(source);
            }
        }

        private void measure(int source) {
            Arrays.fill(this.depth, -1);
            this.depth[source] = 0;
            int[] queue = new int[this.first.length];
            int head = 0;
            int tail = 0;
            queue[tail++] = source;
            while (head < tail) {
                int node = queue[head++];
                for (int arc = this.first[node]; arc >= 0; arc = this.next[arc]) {
                    if (this.room[arc] > 0 && this.depth[this.to[arc]] < 0) {
                        this.depth[this.to[arc]] = this.depth[node] + 1;
                        queue[tail++] = this.to[arc];
                    }
                }
            }
        }

        private int push(int node, int sink, int amount) {
            if (node == sink) {
                return amount;
            }
            for (; this.cursor[node] >= 0; this.cursor[node] = this.next[this.cursor[node]]) {
                int arc = this.cursor[node];
                int target = this.to[arc];
                if (this.room[arc] <= 0 || this.depth[target] != this.depth[node] + 1) {
                    continue;
                }
                int pushed = this.push(target, sink, Math.min(amount, this.room[arc]));
                if (pushed > 0) {
                    this.room[arc] -= pushed;
                    this.room[arc ^ 1] += pushed;
                    return pushed;
                }
            }
            return 0;
        }

        boolean[] reached(int source) {
            this.measure(source);
            boolean[] reached = new boolean[this.depth.length];
            for (int i = 0; i < reached.length; i++) {
                reached[i] = this.depth[i] >= 0;
            }
            return reached;
        }
    }
}
