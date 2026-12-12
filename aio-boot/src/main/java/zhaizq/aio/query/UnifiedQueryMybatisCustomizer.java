package zhaizq.aio.query;

import com.baomidou.mybatisplus.autoconfigure.MybatisPlusProperties;
import com.baomidou.mybatisplus.autoconfigure.SqlSessionFactoryBeanCustomizer;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import lombok.RequiredArgsConstructor;
import org.apache.ibatis.mapping.MappedStatement;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class UnifiedQueryMybatisCustomizer implements SqlSessionFactoryBeanCustomizer {
    private final MybatisPlusProperties properties;

    @Override
    public void customize(MybatisSqlSessionFactoryBean factory) {
        var configuration = new MybatisConfiguration() {
            private static final String NAMESPACE_PREFIX = UnifiedQueryMapper.class.getName() + ".";

            @Override
            public void addMappedStatement(MappedStatement statement) {
                String id = statement.getId();
                if (id.startsWith(NAMESPACE_PREFIX) && hasStatement(id, false)) {
                    String previousResource = getMappedStatement(id, false).getResource();
                    throw new IllegalStateException("重复的 MyBatis statement ID " + id
                            + "，定义位置为 " + previousResource + " 和 " + statement.getResource());
                }
                super.addMappedStatement(statement);
            }
        };
        if (properties.getConfiguration() != null) {
            properties.getConfiguration().applyTo(configuration);
        }
        factory.setConfiguration(configuration);
    }
}
