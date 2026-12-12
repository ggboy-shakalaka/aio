package com.zhaizq.aio.new_common.utils.excel;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@AllArgsConstructor
public class ExcelWriterDemo {
    @ExcelParam("姓名")
    private String name;
    @ExcelParam("性别")
    private String gender;
    @ExcelParam("年龄")
    private Integer age;
    @ExcelParam(value = "身高", cellSetter = BigDecimalValueHandler.class)
    private BigDecimal height;
}
