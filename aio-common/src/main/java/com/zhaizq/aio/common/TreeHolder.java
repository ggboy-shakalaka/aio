package com.zhaizq.aio.common;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import lombok.*;

import java.util.*;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class TreeHolder<T> {
    final List<TreeNode<T>> list;
    final Map<Object, TreeNode<T>> map;

    public TreeHolder(Function<T, Object> getId, Function<T, Object> getPid, List<T> data) {
        this(data.stream().map(v -> new TreeNode<>(getId.apply(v), getPid.apply(v), v)).collect(Collectors.toList()));
    }

    public TreeHolder(List<TreeNode<T>> list) {
        Map<Object, List<TreeNode<T>>> childrenMap = new HashMap<>();
        list.forEach(v -> childrenMap.computeIfAbsent(v.getPid(), k -> new LinkedList<>()).add(v));
        list.forEach(v -> v.setChildren(childrenMap.getOrDefault(v.getId(), Collections.emptyList())));
        list.forEach(v -> v.getChildren().forEach(child -> child.setParent(v)));

        this.list = Collections.unmodifiableList(list);
        this.map = Collections.unmodifiableMap(list.stream().collect(Collectors.toMap(TreeNode::getId, v -> v)));
    }

    public T getById(Object id) {
        TreeNode<T> tTreeNode = map.get(id);
        return tTreeNode == null ? null : tTreeNode.getData();
    }

    public List<T> getParentsById(Object id) {
        LinkedList<T> objects = new LinkedList<>();
        for (TreeNode<T> tTreeNode = map.get(id); tTreeNode != null; tTreeNode = tTreeNode.getParent())
            objects.addFirst(tTreeNode.getData());
        return objects;
    }

    public Object parse(List<TreeNode<T>> asd) {
        return asd.stream().map(v -> {
            JSONObject jsonObject = new JSONObject();
            jsonObject.put("id", v.getId());
            jsonObject.put("label", "");
            jsonObject.put("projectId", "");
            jsonObject.put("children", this.parse(v.getChildren()));
            return jsonObject;
        }).collect(Collectors.toList());
    }

    public Object convert(List<TreeNode<T>> nodes, Function<TreeNode<T>, List<Object>> function) {
        return nodes.stream().map(function).collect(Collectors.toList());
    }

    public List<Map<String, Object>> convert0(Function<T, Map<String, Object>> converter) {
        Map<TreeNode<T>, Map<String, Object>> collect = this.list.stream().collect(Collectors.toMap(v -> v, v -> converter.apply(v.getData())));

        Map<Object, List<Map<String, Object>>> childrenMap = new HashMap<>();
        collect.forEach((k, v) -> childrenMap.computeIfAbsent(k.getPid(), i -> new LinkedList<>()).add(v));
        collect.forEach((k, v) -> v.put("children", childrenMap.getOrDefault(k.getId(), Collections.emptyList())));
        return new ArrayList<>(collect.values());
    }

    public <E> List<E> convert1(BiFunction<T, List<E>, E> converter) {
        Set<Object> parents = new HashSet<>();
        Map<Object, List<E>> childrenMap = new HashMap<>();

        for (TreeNode<T> tTreeNode : this.list) {
            if (!tTreeNode.getChildren().isEmpty())
                continue;

            E data = converter.apply(tTreeNode.getData(), childrenMap.get(tTreeNode.getId()));
            childrenMap.computeIfAbsent(tTreeNode.getPid(), k -> new LinkedList<>()).add(data);

            if (tTreeNode.getPid() != null)
                parents.add(tTreeNode.getPid());
        }

        while (!parents.isEmpty()) {
            Set<Object> pids = new HashSet<>();
            for (TreeNode<T> tTreeNode : this.list) {
                if (!parents.contains(tTreeNode.getId()))
                    continue;

                E data = converter.apply(tTreeNode.getData(), childrenMap.get(tTreeNode.getId()));
                childrenMap.computeIfAbsent(tTreeNode.getPid(), k -> new LinkedList<>()).add(data);

                if (tTreeNode.getPid() != null)
                    pids.add(tTreeNode.getPid());
            }

            parents = pids;
        }

        return childrenMap.get(null);
    }

    public <E> List<E> convert2(BiFunction<T, List<E>, E> converter) {
        Set<Object> ids = this.list.stream().filter(v -> v.getChildren().isEmpty()).map(TreeNode::getId).collect(Collectors.toSet());

        Map<Object, List<E>> childrenMap = new HashMap<>();
        while (!ids.isEmpty()) {
            Set<Object> _ids = new HashSet<>();
            for (Object id : ids) {
                TreeNode<T> tTreeNode = this.map.get(id);
                if (tTreeNode == null) continue;

                E data = converter.apply(tTreeNode.getData(), childrenMap.get(tTreeNode.getId()));
                childrenMap.computeIfAbsent(tTreeNode.getPid(), k -> new LinkedList<>()).add(data);
                _ids.add(tTreeNode.getPid());
            }

            ids = _ids;
        }

        return childrenMap.get(null);
    }

    public <E> List<E> convert3(List<TreeNode<T>> tTreeNode, BiFunction<T, List<E>, E> converter) {
        return tTreeNode.stream().flatMap(
                v -> Stream.of(converter.apply(v.getData(), this.convert3(v.getChildren(), converter)))
        ).collect(Collectors.toList());
    }

    public static void main(String[] args) {
        List<Group> groups = Arrays.asList(
                new Group(1, null, 1, "1"),
                new Group(6, null, 1, "6"),
                new Group(2, 1, 1, "1.1"),
                new Group(3, 1, 1, "1.2"),
                new Group(7, 2, 1, "1.1.2"),
                new Group(4, 2, 1, "1.1.1"),
                new Group(5, 3, 1, "1.2.1")
        );

        TreeHolder<Group> treeHolder = new TreeHolder<>(Group::getId, Group::getPid, groups);
        List<TreeNode<Group>> collect = treeHolder.list.stream().filter(v -> v.getPid() == null).collect(Collectors.toList());
        List<Object> objects = treeHolder.convert3(collect, (data, children) -> {
            JSONObject jsonObject = new JSONObject();
            jsonObject.put("id", data.getId());
            jsonObject.put("label", data.getName());
            jsonObject.put("projectId", data.getProjectId());
            jsonObject.put("children", children);
            return jsonObject;
        });

        System.out.println(JSON.toJSONString(objects));
    }

    @Data
    @AllArgsConstructor
    public static class Group {
        private Integer id;
        private Integer pid;
        private Integer projectId;
        private String name;
    }

    public List<LabelNode> labelTree(Function<T, Object> getLabel) {
        List<LabelNode> nodes = new LinkedList<>();
        Map<Object, LabelNode> map = new HashMap<>();
        for (TreeNode<T> item : list) {
            Object label = getLabel.apply(item.getData());
            if (label == null) continue;

            LabelNode labelNode = new LabelNode(item.getId(), label);
            if (item.getParent() == null)
                nodes.add(labelNode);

            LabelNode parent = map.get(item.getPid());
            if (parent != null)
                parent.getChildren().add(labelNode);
            map.put(item.getId(), labelNode);
        }

        return nodes;
    }

    @Getter @Setter
    @RequiredArgsConstructor
    public static class TreeNode<T> {
        private final Object id;
        private final Object pid;
        private final T data;
        private TreeNode<T> parent;
        private List<TreeNode<T>> children;
    }

    @Getter @Setter
    @RequiredArgsConstructor
    public static class LabelNode {
        private final Object id;
        private final Object label;
        private final List<LabelNode> children = new LinkedList<>();
    }
}