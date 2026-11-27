package ua.edu.nuos.termwork7.service;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.edu.nuos.termwork7.entity.Work;
import ua.edu.nuos.termwork7.repository.WorkRepository;
import ua.edu.nuos.termwork7.util.ExportRow;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
public class ExportService {

    private static final String[] HEADERS = {
        "Студент", "Група", "Тема роботи", "Науковий керівник", "Тип роботи", "Статус"
    };

    private final WorkRepository workRepository;

    public ExportService(WorkRepository workRepository) {
        this.workRepository = workRepository;
    }

    @PreAuthorize("hasAnyRole('TEACHER', 'CURATOR')")
    @Transactional(readOnly = true)
    public List<ExportRow> getRowsForPeriod(Long periodId) {
        return workRepository.findByPeriodId(periodId).stream()
            .map(this::toRow)
            .toList();
    }

    public byte[] exportToCsv(List<ExportRow> rows) {
        StringBuilder sb = new StringBuilder();
        // UTF-8 BOM для коректного відкриття кирилиці в Excel
        sb.append('\uFEFF');
        sb.append(String.join(";", HEADERS)).append("\n");

        for (ExportRow row : rows) {
            sb.append(escapeCsv(row.studentFullName())).append(';')
              .append(escapeCsv(row.groupName())).append(';')
              .append(escapeCsv(row.topicTitle())).append(';')
              .append(escapeCsv(row.supervisorFullName())).append(';')
              .append(escapeCsv(row.workType())).append(';')
              .append(escapeCsv(row.status())).append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] exportToXlsx(List<ExportRow> rows) throws IOException {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Розподіл");

            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < HEADERS.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(HEADERS[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowIdx = 1;
            for (ExportRow r : rows) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(r.studentFullName());
                row.createCell(1).setCellValue(r.groupName());
                row.createCell(2).setCellValue(r.topicTitle());
                row.createCell(3).setCellValue(r.supervisorFullName());
                row.createCell(4).setCellValue(r.workType());
                row.createCell(5).setCellValue(r.status());
            }

            for (int i = 0; i < HEADERS.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
            return out.toByteArray();
        }
    }

    private ExportRow toRow(Work work) {
        String topicTitle = (work.getTopic() != null)
            ? work.getTopic().getTitle()
            : "Тема на узгодженні";

        return new ExportRow(
            work.getStudent().getUser().getFullName(),
            work.getStudent().getGroup().getName(),
            topicTitle,
            work.getTeacher().getUser().getFullName(),
            work.getPeriod().getWorkType(),
            work.getStatus()
        );
    }

    private String escapeCsv(String value) {
        if (value == null) return "";
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
