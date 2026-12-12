package com.zhaizq.aio.new_common.utils.excel;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Workbook;

public class BigDecimalValueHandler extends ValueHandler {
    private CellStyle cellStyle;

    public BigDecimalValueHandler() {
    }

    public void handler(Cell cell, Object data) {
        if (!(data instanceof Number number))
            return;

        cell.setCellStyle(getCellStyle(cell));
        cell.setCellValue(number.doubleValue());
    }

    public CellStyle getCellStyle(Cell cell) {
        if (cellStyle != null)
            return cellStyle;

        Workbook workbook = cell.getSheet().getWorkbook();
        cellStyle = workbook.createCellStyle();
        cellStyle.setDataFormat(workbook.createDataFormat().getFormat("#,##0.00"));
        return cellStyle;
    }
}
