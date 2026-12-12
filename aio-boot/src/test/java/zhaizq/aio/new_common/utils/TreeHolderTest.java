package zhaizq.aio.new_common.utils;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import lombok.AllArgsConstructor;
import lombok.Data;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

public class TreeHolderTest {
    @Test
    void action() {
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
        List<TreeHolder.Node<Group>> collect = treeHolder.roots();
        List<Object> objects = TreeHolder.convert(collect, (data, children) -> {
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
}