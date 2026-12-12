package com.zhaizq.aio.new_common.utils.excel;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;

import javax.swing.filechooser.FileSystemView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Slf4j
@RequiredArgsConstructor
public class ListExcelWriter extends SheetExcelWriter {
    CellStyle headCellStyle;
    ValueHandler valueHandler;

    public void writeSheetList(List<Object> headList, DataGetter<List<Object>> dataGetter) {
        writeSheetList("Sheet1", headList, dataGetter);
    }

    public void writeSheetList(String sheetName, List<Object> headList, DataGetter<List<Object>> dataGetter) {
        int index = 0;

        List<CellHandler<List<Object>>> handlerList = new ArrayList<>();
        for (Object head : headList) {
            if (head == null || head.toString().isEmpty()){
                return;
            }

            handlerList.add(new ListCellHandler(index++, head));
        }

        writeSheet(sheetName, handlerList, dataGetter);
    }

    public static void export(OutputStream outputStream, List<Object> headList, DataGetter<List<Object>> dataGetter) {
        try (ListExcelWriter excelWriter = new ListExcelWriter()) {
            excelWriter.writeSheetList(headList, dataGetter);
            excelWriter.write(outputStream);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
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

    public ValueHandler getValueHandler() {
        return valueHandler = Objects.requireNonNullElseGet(valueHandler, ValueHandler::new);
    }

    public class ListCellHandler implements CellHandler<List<Object>> {
        final int index;
        final Object head;
        final ValueHandler valueHandler;

        public ListCellHandler(int index, Object head) {
            this.index = index;
            this.head = head;
            this.valueHandler = getValueHandler();
        }

        @Override
        public void handlerHead(Cell cell) {
            cell.setCellStyle(getHeadCellStyle());
            cell.setCellValue(head.toString());
        }

        @Override
        public void handlerData(Cell cell, List<Object> data) {
            Object value = data.get(index);
            valueHandler.handler(cell, value);
        }
    }

    public static void main(String[] args) throws Exception {
        List<Object> headList = List.of("姓名", "性别", "年龄", "身高");
        List<List<Object>> dataList = List.of(
                List.of("张三", "男", 18, BigDecimal.valueOf(172.999)),
                List.of("李四", "女", 18, BigDecimal.valueOf(168.666)),
                List.of("王五", "男", 18, BigDecimal.valueOf(157.333))
        );

        File desktop = FileSystemView.getFileSystemView().getHomeDirectory();
        FileOutputStream fileOutputStream = new FileOutputStream(new File(desktop, "1.xlsx"));
        ListExcelWriter.export(fileOutputStream, headList, pageIndex -> pageIndex == 0 ? dataList : null);
    }
}
