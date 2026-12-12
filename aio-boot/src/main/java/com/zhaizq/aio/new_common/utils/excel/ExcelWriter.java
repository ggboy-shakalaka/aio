package com.zhaizq.aio.new_common.utils.excel;

import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Objects;

/**
 * 通用 XLSX 导出工具，数据列顺序与表头保持一致。
 */
public class ExcelWriter implements AutoCloseable {
    protected final Workbook workbook;
    protected Sheet sheet;
    protected int currentRowIndex = 1;

    public ExcelWriter() {
        this(null);
    }

    public ExcelWriter(Workbook workbook) {
        this.workbook = Objects.requireNonNullElseGet(workbook, SXSSFWorkbook::new);
    }

    public void selectSheet(String sheetName) {
        this.sheet = Objects.requireNonNullElseGet(workbook.getSheet(sheetName), () -> workbook.createSheet(sheetName));
        this.currentRowIndex = sheet.getLastRowNum() + 1;
    }

    public Sheet getSheet() {
        if (sheet == null)
            selectSheet("Sheet1");
        return sheet;
    }

    public Row getNextRow() {
        return getRow(currentRowIndex++);
    }

    public Row getRow(int rowIndex) {
        Sheet sheet = getSheet();
        return Objects.requireNonNullElseGet(sheet.getRow(rowIndex), () -> sheet.createRow(rowIndex));
    }

    public Cell getCell(int rowIndex, int cellIndex) {
        return getCell(getRow(rowIndex), cellIndex);
    }

    public Cell getCell(Row row, int cellIndex) {
        return Objects.requireNonNullElseGet(row.getCell(cellIndex), () -> row.createCell(cellIndex));
    }

    public void setCellValue(int rowIndex, int cellIndex, Object cellValue) {
        setCellValue(getRow(rowIndex), cellIndex, cellValue);
    }

    public void setCellValue(Row row, int cellIndex, Object cellValue) {
        setCellValue(getCell(row, cellIndex), cellValue);
    }

    public void setCellValue(Cell cell, Object obj) {
        if (obj == null)
            return;

        if (obj instanceof CellSetter cellSetter) {
            cellSetter.accept(cell, cellSetter.data);
            return;
        }

        cell.setCellValue(obj.toString());
    }

    /**
     * 将 Excel 内容写入输出流，输出流由调用方关闭。
     */
    protected void write(OutputStream outputStream) throws IOException {
        workbook.write(outputStream);
    }

    /**
     * 关闭工作簿并释放资源。
     */
    @Override
    public void close() throws IOException {
        workbook.close();
    }

    @RequiredArgsConstructor
    public abstract static class CellSetter {
        final Object data;

        void accept(Cell cell, Object data) {
        }
        abstract void getStyle();
    }
}
