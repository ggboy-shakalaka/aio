package zhaizq.aio.common.utils;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

public class TreeHolder<ID, V> {
    private final List<Node<ID, V>> nodes;
    private final Map<ID, Node<ID, V>> nodesMap;

    public TreeHolder(Function<V, ID> idGetter, Function<V, ID> pidGetter, List<V> dataList) {
        this(dataList.stream().map(d -> new Node<>(idGetter.apply(d), pidGetter.apply(d), d)).toList());
    }

    public TreeHolder(List<Node<ID, V>> nodes) {
        this.nodes = Collections.unmodifiableList(nodes);
        this.nodesMap = nodes.stream().collect(Collectors.toMap(n -> n.id, n -> n, (a, b) -> a));
        nodes.forEach(v -> Optional.ofNullable(nodesMap.get(v.pid)).ifPresent(p -> p.addChildren(v)));
        checkCycle();
    }

    public List<Node<ID, V>> roots() {
        return nodes.stream().filter(v -> v.parent == null).toList();
    }

    private void checkCycle() {
        Set<Node<ID, V>> visited = new HashSet<>();

        for (Node<ID, V> item : nodes) {
            if (item.parent == null || visited.contains(item))
                continue;

            Set<Node<ID, V>> temp_visited = new HashSet<>(8);
            temp_visited.add(item);

            var curr = item;
            while ((curr = curr.parent) != null) {
                if (!temp_visited.add(curr))
                    throw new IllegalArgumentException("检测到循环引用，节点ID:" + curr.getId());
            }

            visited.addAll(temp_visited);
        }
    }

    @Getter
    @RequiredArgsConstructor
    public static class Node<ID, V> {
        private final ID id;
        private final ID pid;
        private final V data;
        private Node<ID, V> parent;
        private List<Node<ID, V>> children = Collections.emptyList();

        public void addChildren(Node<ID, V> data) {
            data.parent = this;
            if (this.children == Collections.EMPTY_LIST)
                this.children = new ArrayList<>();
            this.children.add(data);
        }

        public List<V> findParents(boolean self) {
            ArrayList<V> objects = new ArrayList<>();

            var item = self ? this : this.parent;
            for (; item != null; item = item.parent) {
                objects.add(item.data);
            }

            return objects;
        }

        public List<V> findChildren(boolean self) {
            var result = new ArrayList<V>();

            var queue = new ArrayDeque<>(self ? List.of(this) : this.children);
            for (var item = queue.poll(); item != null; item = queue.poll()) {
                result.add(item.data);
                queue.addAll(item.children);
            }

            return result;
        }
    }
}