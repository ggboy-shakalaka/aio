package com.zhaizq.aio.new_common.utils.excel;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.RichTextString;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Calendar;
import java.util.Date;

public class ValueHandler {
    public void handler(Cell cell, Object data) {
        if (data == null)
            return;

        if (data instanceof Integer intData) {
            cell.setCellValue(intData);
            return;
        }

        if (data instanceof Number numberData) {
            cell.setCellValue(numberData.doubleValue());
            return;
        }

        if (data instanceof Date dateData) {
            cell.setCellValue(dateData);
            return;
        }

        if (data instanceof LocalDate localDateData) {
            cell.setCellValue(localDateData);
            return;
        }

        if (data instanceof LocalDateTime localDateTimeData) {
            cell.setCellValue(localDateTimeData);
            return;
        }

        if (data instanceof Calendar calendarData) {
            cell.setCellValue(calendarData);
            return;
        }

        if (data instanceof RichTextString richTextStringData) {
            cell.setCellValue(richTextStringData);
            return;
        }

        cell.setCellValue(data.toString());
    }
}
