package com.zhaizq.aio.new_common.utils;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.*;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class TreeHolder<T> {
    private final List<Node<T>> nodes;
    private final Map<Object, Node<T>> nodesMap;

    public TreeHolder(Function<T, Object> idGetter, Function<T, Object> pidGetter, List<T> dataList) {
        this(dataList.stream().map(d -> new Node<>(idGetter.apply(d), pidGetter.apply(d), d)).toList());
    }

    public TreeHolder(List<Node<T>> nodes) {
        this.nodes = Collections.unmodifiableList(nodes);
        this.nodesMap = nodes.stream().collect(Collectors.toMap(n -> n.id, n -> n, (a, b) -> a));
        nodes.forEach(v -> ZqUtil.runIfNotNull(nodesMap.get(v.pid), p -> p.addChildren(v)));
        checkCycle(nodes);
    }

    public List<Node<T>> roots() {
        return nodes.stream().filter(v -> v.parent == null).toList();
    }

    private static <T> void checkCycle(Collection<Node<T>> nodes) {
        Set<Node<T>> visited = new HashSet<>();

        for (Node<T> item : nodes) {
            if (item.parent == null || visited.contains(item))
                continue;

            Set<Node<T>> temp_visited = new HashSet<>(8);
            temp_visited.add(item);

            var curr = item;
            while ((curr = curr.parent) != null) {
                if (!temp_visited.add(curr))
                    throw new IllegalArgumentException("检测到循环引用，节点ID:" + curr.getId());
            }

            visited.addAll(temp_visited);
        }
    }

    public static <T, E> List<E> convert(List<Node<T>> tTreeNode, BiFunction<T, List<E>, E> converter) {
        return tTreeNode.stream().flatMap(
                v -> Stream.of(converter.apply(v.getData(), convert(v.getChildren(), converter)))
        ).collect(Collectors.toList());
    }

    @Getter
    @RequiredArgsConstructor
    public static class Node<T> {
        private final Object id;
        private final Object pid;
        private final T data;
        private Node<T> parent;
        private List<Node<T>> children = Collections.emptyList();

        public void addChildren(Node<T> data) {
            data.parent = this;
            if (this.children == Collections.EMPTY_LIST)
                this.children = new ArrayList<>();
            this.children.add(data);
        }

        public List<T> findParents(boolean self) {
            ArrayList<T> objects = new ArrayList<>();

            var item = self ? this : this.parent;
            for (; item != null; item = item.parent) {
                objects.add(item.data);
            }

            return objects;
        }

        public List<T> findChildren(boolean self) {
            var result = new ArrayList<T>();

            var queue = new ArrayDeque<>(self ? List.of(this) : this.children);
            for (var item = queue.poll(); item != null; item = queue.poll()) {
                result.add(item.data);
                queue.addAll(item.children);
            }

            return result;
        }
    }
}