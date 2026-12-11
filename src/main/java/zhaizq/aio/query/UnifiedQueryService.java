package zhaizq.aio.query;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.github.pagehelper.IPage;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class UnifiedQueryService {
    private final SqlSessionTemplate sqlSessionTemplate;

    @DS("#dataSource")
    @Transactional(readOnly = true, propagation = Propagation.NOT_SUPPORTED)
    public Map<String, Object> queryOne(String dataSource, String id, Map<String, Object> params) {
        return sqlSessionTemplate.selectOne(UnifiedQueryMapper.class.getName() + "." + id, params);
    }

    @DS("#dataSource")
    @Transactional(readOnly = true, propagation = Propagation.NOT_SUPPORTED)
    public Page<Map<String, Object>> queryPage(String dataSource, String id, Map<String, Object> params, IPage pageParam) {
        // 若 statement ID 无效，查询会在进入分页拦截器前失败，由 close() 清除当前线程的分页状态。
        try (Page<Map<String, Object>> page = PageHelper.startPage(pageParam.getPageNum(), pageParam.getPageSize())) {
            sqlSessionTemplate.selectList(UnifiedQueryMapper.class.getName() + "." + id, params);
            return page;
        }
    }
}
