package com.zhaizq.aio.new_common.utils.excel;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;

import javax.swing.filechooser.FileSystemView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

@Slf4j
public abstract class ClassExcelWriter1 extends ExcelWriter {
    public abstract List<CellHandler> getHeads();
    public abstract List<?> getNextValues(int pageIndex);

    public void export(OutputStream outputStream) throws Exception {
        List<CellHandler> cellHandlerList = getHeads();

        int headIndex = 0;
        Row headRow = getNextRow();
        for (CellHandler cellHandler : cellHandlerList) {
            Cell cell = getCell(headRow, headIndex++);
            cellHandler.handlerHead(cell);
        }

        int pageIndex = 0;
        while (true) {
            List<?> nextData = getNextValues(pageIndex++);
            if (nextData == null || nextData.isEmpty())
                break;

            for (Object data : nextData) {
                Row row = getNextRow();

                int cellIndex = 0;
                for (CellHandler cellHandler : cellHandlerList) {
                    Cell cell = getCell(row, cellIndex++);
                    cellHandler.handlerData(cell, data);
                }
            }
        }

        write(outputStream);
    }

    public interface CellHandler {
        void handlerHead(Cell cell);
        void handlerData(Cell cell, Object data);
    }

    @RequiredArgsConstructor
    public static class ClassExcelWriter1_1<T> extends ClassExcelWriter1 {
        final Class<T> clazz;
        final Function<Integer, List<T>> function;

        @Override
        public List<?> getNextValues(int pageIndex) {
            return function.apply(pageIndex);
        }

        @Override
        public List<CellHandler> getHeads() {
            var headList = new ArrayList<CellHandler>();

            for (Field field : clazz.getDeclaredFields()) {
                ExcelParam annotation = field.getAnnotation(ExcelParam.class);
                if (annotation == null)
                    continue;

                headList.add(new ClassCellHandler(field, annotation));
            }

            return headList;
        }

        @RequiredArgsConstructor
        public class ClassCellHandler implements CellHandler {
            final Field field;
            final ExcelParam annotation;
            CellStyle headCellStyle;
            Map<Class<? extends ValueHandler>, ValueHandler> ValueHandlerMap = new HashMap<>();

            @Override
            public void handlerHead(Cell cell) {
                cell.setCellStyle(getHeadCellStyle());
                cell.setCellValue(annotation.value());
            }

            @Override
            public void handlerData(Cell cell, Object data) {
                ValueHandler valueHandler = ValueHandlerMap.computeIfAbsent(annotation.cellSetter(), v -> {
                    try {
                        return v.getDeclaredConstructor().newInstance();
                    } catch (Exception e) {
                        throw new RuntimeException("class: " + v.getName() + ", instance error!");
                    }
                });

                Object value = getFieldValue(field, data);
                valueHandler.handler(cell, value);
            }

            public CellStyle getHeadCellStyle() {
                if (headCellStyle != null)
                    return headCellStyle;

                headCellStyle = workbook.createCellStyle();
                headCellStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                headCellStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());

                // 1. 字体：加粗
                Font font = workbook.createFont();
                font.setBold(true);
                font.setFontHeightInPoints((short) 11);          // 字号
                font.setFontName("微软雅黑");                      // 字体，中文建议显式指定
                headCellStyle.setFont(font);

                // 2. 对齐：水平 + 垂直居中
                headCellStyle.setAlignment(HorizontalAlignment.CENTER);
                headCellStyle.setVerticalAlignment(VerticalAlignment.CENTER);

                // 3. 边框：四边细实线 + 黑色
                headCellStyle.setBorderTop(BorderStyle.THIN);
                headCellStyle.setBorderBottom(BorderStyle.THIN);
                headCellStyle.setBorderLeft(BorderStyle.THIN);
                headCellStyle.setBorderRight(BorderStyle.THIN);
                headCellStyle.setTopBorderColor(IndexedColors.BLACK.getIndex());
                headCellStyle.setBottomBorderColor(IndexedColors.BLACK.getIndex());
                headCellStyle.setLeftBorderColor(IndexedColors.BLACK.getIndex());
                headCellStyle.setRightBorderColor(IndexedColors.BLACK.getIndex());

                // 4. 换行（边框居中时常一起用）
                headCellStyle.setWrapText(true);
                return headCellStyle;
            }

            public Object getFieldValue(Field field, Object obj) {
                try {
                    String name = field.getName();
                    String methodName = "get" + name.substring(0, 1).toUpperCase() + name.substring(1);
                    return field.getDeclaringClass().getMethod(methodName).invoke(obj);
                } catch (Exception e) {
                    log.warn("get field error", e);
                    return null;
                }
            }
        }
    }

    public static void main(String[] args) throws Exception {
        List<ExcelWriterDemo> excelWriterDemos = List.of(
                new ExcelWriterDemo("张三", "男", 18, BigDecimal.valueOf(172.999)),
                new ExcelWriterDemo("李四", "女", 18, BigDecimal.valueOf(168.666)),
                new ExcelWriterDemo("王五", "男", 18, BigDecimal.valueOf(157.333)));

        Class<ExcelWriterDemo> clazz = ExcelWriterDemo.class;
        Function<Integer, List<ExcelWriterDemo>> dataGetter = pageIndex -> pageIndex == 0 ? excelWriterDemos : null;
        try (ClassExcelWriter1_1<ExcelWriterDemo> excelWriter = new ClassExcelWriter1_1<>(clazz, dataGetter)) {
            File desktop = FileSystemView.getFileSystemView().getHomeDirectory();
            excelWriter.export(new FileOutputStream(new File(desktop, "1.xlsx")));
        }
    }

    @Getter
    @Setter
    @AllArgsConstructor
    public static class ExcelWriterDemo {
        @ExcelParam("姓名")
        private String name;
        @ExcelParam("性别")
        private String gender;
        @ExcelParam("年龄")
        private Integer age;
        @ExcelParam(value = "身高", cellSetter = BigDecimalValueHandler.class)
        private BigDecimal height;
    }
}
