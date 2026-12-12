package com.zhaizq.aio.new_common.utils.excel;

import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;

import java.util.List;

@Slf4j
public abstract class SheetExcelWriter extends ExcelWriter {
    public <T> void writeSheet(String sheetName, List<CellHandler<T>> cellHandlerList, DataGetter<T> dataGetter) {
        selectSheet(sheetName);

        int headIndex = 0;
        Row headRow = getNextRow();
        for (CellHandler<T> cellHandler : cellHandlerList) {
            Cell cell = getCell(headRow, headIndex++);
            cellHandler.handlerHead(cell);
        }

        int pageIndex = 0;
        while (true) {
            List<T> nextData = dataGetter.getDataList(pageIndex++);
            if (nextData == null || nextData.isEmpty())
                break;

            for (T data : nextData) {
                Row row = getNextRow();

                int cellIndex = 0;
                for (CellHandler<T> cellHandler : cellHandlerList) {
                    Cell cell = getCell(row, cellIndex++);
                    cellHandler.handlerData(cell, data);
                }
            }
        }
    }

    public interface CellHandler<T> {
        void handlerHead(Cell cell);
        void handlerData(Cell cell, T data);
    }

    public interface DataGetter<T> {
        List<T> getDataList(Integer pageIndex);
    }
}
