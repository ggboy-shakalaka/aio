package com.zhaizq.aio.new_common;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.core.injector.AbstractMethod;
import com.baomidou.mybatisplus.core.injector.DefaultSqlInjector;
import com.baomidou.mybatisplus.core.metadata.TableFieldInfo;
import com.baomidou.mybatisplus.core.metadata.TableInfo;
import com.baomidou.mybatisplus.extension.injector.methods.AlwaysUpdateSomeColumnById;
import com.baomidou.mybatisplus.extension.injector.methods.InsertBatchSomeColumn;
import org.apache.ibatis.session.Configuration;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CommonSqlInjector extends DefaultSqlInjector {
    @Override
    public List<AbstractMethod> getMethodList(Configuration configuration, Class<?> mapperClass, TableInfo tableInfo) {
        if (!BaseMapper.class.isAssignableFrom(mapperClass)) {
            return super.getMethodList(configuration, mapperClass, tableInfo);
        }

        List<AbstractMethod> methods = super.getMethodList(configuration, mapperClass, tableInfo);
        methods.add(new InsertBatchSomeColumn("insertBatch", CommonSqlInjector::insertPredicate));
        methods.add(new AlwaysUpdateSomeColumnById("updateAllById", CommonSqlInjector::updatePredicate));
        return methods;
    }

    private static boolean insertPredicate(TableFieldInfo field) {
        return field.isWithInsertFill() || field.getInsertStrategy() != FieldStrategy.NEVER;
    }

    private static boolean updatePredicate(TableFieldInfo field) {
        return true;
    }
}
