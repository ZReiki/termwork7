package ua.edu.nuos.termwork7.service;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import ua.edu.nuos.termwork7.service.PeriodService.DistributionRow;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Вивантаження таблиці розподілу «студент – керівник – тема» у CSV і XLSX.
 */
@Service
public class ExportService {

    private static final String[] HEADERS = {"№", "Студент", "Група", "Науковий керівник", "Тема роботи", "Стан"};

    /** CSV з роздільником «;» і позначкою BOM, щоб Excel правильно показав кирилицю. */
    public byte[] toCsv(List<DistributionRow> rows) {
        StringBuilder sb = new StringBuilder("﻿");
        sb.append(String.join(";", HEADERS)).append("\r\n");
        int n = 1;
        for (DistributionRow row : rows) {
            String[] cells = cells(n++, row);
            for (int i = 0; i < cells.length; i++) {
                if (i > 0) {
                    sb.append(';');
                }
                sb.append(escapeCsv(cells[i]));
            }
            sb.append("\r\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] toXlsx(List<DistributionRow> rows) throws IOException {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Розподіл");

            CellStyle bold = workbook.createCellStyle();
            Font font = workbook.createFont();
            font.setBold(true);
            bold.setFont(font);

            Row header = sheet.createRow(0);
            for (int i = 0; i < HEADERS.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(HEADERS[i]);
                cell.setCellStyle(bold);
            }

            int n = 1;
            for (DistributionRow row : rows) {
                Row excelRow = sheet.createRow(n);
                String[] cells = cells(n, row);
                for (int i = 0; i < cells.length; i++) {
                    excelRow.createCell(i).setCellValue(cells[i]);
                }
                n++;
            }
            for (int i = 0; i < HEADERS.length; i++) {
                sheet.autoSizeColumn(i);
            }
            workbook.write(out);
            return out.toByteArray();
        }
    }

    /** Значення одного рядка таблиці в тому ж порядку, що й HEADERS. */
    private String[] cells(int number, DistributionRow row) {
        return new String[]{
                String.valueOf(number),
                row.student().getUser().getFullName(),
                row.student().getGroup().getName(),
                row.teacher() == null ? "" : row.teacher().getUser().getFullName(),
                row.topic() == null ? (row.teacher() == null ? "" : "тема на узгодженні") : row.topic().getTitle(),
                row.state()
        };
    }

    private String escapeCsv(String value) {
        if (value.contains(";") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
