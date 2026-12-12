package zhaizq.aio.query;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.pagehelper.IPage;
import com.github.pagehelper.PageParam;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.stereotype.Service;
import zhaizq.aio.message.MessageService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@SpringBootTest
public class UnifiedQueryTest {
    @Autowired
    UnifiedQueryService unifiedQueryService;

    @Test
    void action() {
        Map<String, Object> params = new HashMap<>();
        params.put("messageId", 2130923306734444545L);
        Map<String, Object> unifiedMessageInfoA = unifiedQueryService.queryOne("zhaizq01", "UNIFIED_MESSAGE_INFO_B", params);
        System.out.println(JSON.toJSONString(unifiedMessageInfoA));
        Map<String, Object> unifiedMessageInfoB = unifiedQueryService.queryOne("zhaizq02", "UNIFIED_MESSAGE_INFO_B", params);
        System.out.println(JSON.toJSONString(unifiedMessageInfoB));
    }

    @Test
    void action01() {
        PageParam pageParam = new PageParam();
        pageParam.setPageNum(1);
        pageParam.setPageSize(100);

        Map<String, Object> params = new HashMap<>();
        params.put("messageId", 2130923306734444545L);
        var unifiedMessageInfoA = unifiedQueryService.queryPage("zhaizq01", "UNIFIED_MESSAGE_INFO_A", params, pageParam);
        System.out.println(JSON.toJSONString(unifiedMessageInfoA));
    }
}
