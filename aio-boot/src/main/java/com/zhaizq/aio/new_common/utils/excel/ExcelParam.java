package com.zhaizq.aio.new_common.utils.excel;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface ExcelParam {
    String value();
    Class<? extends ValueHandler> cellSetter() default ValueHandler.class;
}
