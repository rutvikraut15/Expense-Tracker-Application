package com.expencetracker.App.Service;

import com.expencetracker.dto.ReportView;
import com.expencetracker.dto.TopCategoryRow;
import com.expencetracker.model.Expence;
import com.expencetracker.model.User;
import com.expencetracker.repository.ExpenceRepository;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.IOException;
import java.io.OutputStream;
import java.sql.Date;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class ReportsServiceImpl implements ReportsService {

    private final ExpenceRepository repo;

    public ReportsServiceImpl(ExpenceRepository repo) {
        this.repo = repo;
    }

    @Override
    public ReportView buildReport(User user,
            LocalDate from,
            LocalDate to,
            String category,
            Double minAmt,
            Double maxAmt,
            String granularity) {

        LocalDate today = LocalDate.now();
        if (to == null) {
            to = today;
        }
        if (from == null) {
            YearMonth ym = YearMonth.from(to);
            from = ym.atDay(1);
        }
        if (from.isAfter(to)) {
            LocalDate tmp = from;
            from = to;
            to = tmp;
        }
        if (granularity == null || granularity.isBlank()) {
            granularity = "daily";
        }

        List<String> categories = repo.findDistinctCategories(user);

        Date fromDateSql = Date.valueOf(from);
        Date toDateSql = Date.valueOf(to);

        Double totalExpense = repo.sumTotal(user, fromDateSql, toDateSql, category, minAmt, maxAmt);
        if (totalExpense == null) totalExpense = 0.0;

        Double totalIncome = repo.sumIncomeTotal(user, fromDateSql, toDateSql, category, minAmt, maxAmt);
        if (totalIncome == null) totalIncome = 0.0;

        double netSavings = totalIncome - totalExpense;

        // Category sums (real category labels & amounts)
        List<Object[]> catRows = repo.sumByCategory(user, fromDateSql, toDateSql, category, minAmt, maxAmt);
        List<String> chartCategoryLabels = new ArrayList<>();
        List<Double> chartCategoryData = new ArrayList<>();
        for (Object[] row : catRows) {
            String cat = row[0] != null ? row[0].toString() : "Uncategorized";
            double amt = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;
            chartCategoryLabels.add(cat);
            chartCategoryData.add(round2(amt));
        }

        double denom = totalExpense <= 0 ? 1.0 : totalExpense;
        List<TopCategoryRow> top5 = new ArrayList<>();
        for (int i = 0; i < Math.min(5, catRows.size()); i++) {
            Object[] r = catRows.get(i);
            String cat = r[0] != null ? r[0].toString() : "Uncategorized";
            double amt = r[1] != null ? ((Number) r[1]).doubleValue() : 0.0;
            double pct = round2((amt * 100.0) / denom);
            top5.add(new TopCategoryRow(i + 1, cat, round2(amt), pct));
        }

        // Daily / Monthly / Yearly spending trend
        List<Object[]> dayRows = repo.sumByDate(user, fromDateSql, toDateSql, category, minAmt, maxAmt);
        Map<LocalDate, Double> byDate = new HashMap<>();
        for (Object[] r : dayRows) {
            if (r[0] instanceof Date sqlD && r[1] != null) {
                byDate.put(sqlD.toLocalDate(), ((Number) r[1]).doubleValue());
            }
        }

        List<String> trendLabels = new ArrayList<>();
        List<Double> trendData = new ArrayList<>();
        long days = ChronoUnit.DAYS.between(from, to) + 1;

        if ("monthly".equalsIgnoreCase(granularity)) {
            Map<YearMonth, Double> byMonth = new LinkedHashMap<>();
            YearMonth ymStart = YearMonth.from(from);
            YearMonth ymEnd = YearMonth.from(to);
            YearMonth cursor = ymStart;
            while (!cursor.isAfter(ymEnd)) {
                byMonth.put(cursor, 0.0);
                cursor = cursor.plusMonths(1);
            }
            for (Map.Entry<LocalDate, Double> entry : byDate.entrySet()) {
                YearMonth ym = YearMonth.from(entry.getKey());
                byMonth.merge(ym, entry.getValue(), Double::sum);
            }
            DateTimeFormatter ymFmt = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);
            for (Map.Entry<YearMonth, Double> entry : byMonth.entrySet()) {
                trendLabels.add(entry.getKey().format(ymFmt));
                trendData.add(round2(entry.getValue()));
            }
        } else if ("yearly".equalsIgnoreCase(granularity)) {
            Map<Integer, Double> byYear = new LinkedHashMap<>();
            for (int y = from.getYear(); y <= to.getYear(); y++) {
                byYear.put(y, 0.0);
            }
            for (Map.Entry<LocalDate, Double> entry : byDate.entrySet()) {
                byYear.merge(entry.getKey().getYear(), entry.getValue(), Double::sum);
            }
            for (Map.Entry<Integer, Double> entry : byYear.entrySet()) {
                trendLabels.add(String.valueOf(entry.getKey()));
                trendData.add(round2(entry.getValue()));
            }
        } else {
            DateTimeFormatter dayFmt = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);
            for (int i = 0; i < days; i++) {
                LocalDate d = from.plusDays(i);
                trendLabels.add(dayFmt.format(d));
                trendData.add(round2(byDate.getOrDefault(d, 0.0)));
            }
        }

        double avgPerDay = days > 0 ? (totalExpense / days) : 0.0;

        // Peak weekday over selected range
        double[] weekdaySums = new double[7];
        for (int i = 0; i < days; i++) {
            LocalDate d = from.plusDays(i);
            DayOfWeek dow = d.getDayOfWeek();
            weekdaySums[dow.getValue() - 1] += byDate.getOrDefault(d, 0.0);
        }
        int peakIdx = 0;
        for (int i = 1; i < 7; i++) {
            if (weekdaySums[i] > weekdaySums[peakIdx]) {
                peakIdx = i;
            }
        }
        String peakDay = totalExpense > 0
                ? DayOfWeek.of(peakIdx + 1).name().substring(0, 1).toUpperCase()
                        + DayOfWeek.of(peakIdx + 1).name().substring(1).toLowerCase()
                : "N/A";
        double peakDayAmount = weekdaySums[peakIdx];

        // Change vs previous equal-length period
        LocalDate prevTo = from.minusDays(1);
        LocalDate prevFrom = from.minusDays(days);
        Double prevTotal = repo.sumTotal(user, Date.valueOf(prevFrom), Date.valueOf(prevTo), category, minAmt, maxAmt);
        if (prevTotal == null) prevTotal = 0.0;

        double changePctNum;
        if (prevTotal == 0.0 && totalExpense == 0.0) {
            changePctNum = 0.0;
        } else if (prevTotal == 0.0) {
            changePctNum = 100.0;
        } else {
            changePctNum = ((totalExpense - prevTotal) / prevTotal) * 100.0;
        }
        String monthChangePercent = (changePctNum >= 0 ? "+" : "") +
                String.format(Locale.US, "%.0f%%", changePctNum);

        // Monthly Income vs Expense comparison (last 6 months up to `to`)
        YearMonth endMonth = YearMonth.from(to);
        DateTimeFormatter mFmt = DateTimeFormatter.ofPattern("MMM yy", Locale.ENGLISH);
        List<String> monthlyLabels = new ArrayList<>();
        List<Double> monthlyIncomeData = new ArrayList<>();
        List<Double> monthlyExpenseData = new ArrayList<>();
        for (int i = 5; i >= 0; i--) {
            YearMonth ym = endMonth.minusMonths(i);
            monthlyLabels.add(ym.format(mFmt));
            Double inc = repo.findMonthlyIncomeByUser(user.getId(), ym.getMonthValue(), ym.getYear());
            Double exp = repo.findMonthlyTotalByUser(user.getId(), ym.getMonthValue(), ym.getYear());
            monthlyIncomeData.add(round2(inc != null ? inc : 0.0));
            monthlyExpenseData.add(round2(exp != null ? exp : 0.0));
        }

        String currentRangeLabel = from.format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH))
                + " – "
                + to.format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH));
        String totalInRangeLabel = "Total Expenses: ₹" + formatAmount(totalExpense);

        return new ReportView(
                round2(totalIncome),
                round2(totalExpense),
                round2(netSavings),
                round2(avgPerDay),
                monthChangePercent,
                round2(changePctNum),
                peakDay,
                round2(peakDayAmount),
                currentRangeLabel,
                totalInRangeLabel,
                chartCategoryLabels,
                chartCategoryData,
                trendLabels,
                trendData,
                monthlyLabels,
                monthlyIncomeData,
                monthlyExpenseData,
                top5,
                categories);
    }

    private static String formatAmount(double v) {
        return String.format(Locale.US, "%,.2f", v);
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    @Override
    public void generatePdf(List<Expence> expenses, OutputStream os) {
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        try {
            PdfWriter.getInstance(document, os);
            document.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, new Color(30, 41, 59));
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 10, new Color(100, 116, 139));
            Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 9.5f, new Color(30, 41, 59));

            Paragraph title = new Paragraph("Personal Finance Statement", titleFont);
            title.setSpacingAfter(4);
            document.add(title);

            Paragraph generated = new Paragraph("Generated on " + LocalDate.now(), subFont);
            generated.setSpacingAfter(14);
            document.add(generated);

            PdfPTable table = new PdfPTable(new float[]{1.6f, 2.2f, 1.3f, 1.8f, 2.5f, 1.5f});
            table.setWidthPercentage(100);

            String[] headers = {"Date", "Title", "Type", "Category", "Description", "Amount (INR)"};
            for (String h : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(h, headerFont));
                cell.setBackgroundColor(new Color(79, 70, 229));
                cell.setPadding(7);
                cell.setHorizontalAlignment(Element.ALIGN_LEFT);
                table.addCell(cell);
            }

            double totalIncome = 0.0;
            double totalExpense = 0.0;

            for (Expence e : expenses) {
                boolean income = e.isIncome();
                if (income) {
                    totalIncome += e.getAmount();
                } else {
                    totalExpense += e.getAmount();
                }

                addBodyCell(table, e.getDate() != null ? e.getDate().toString() : "-", bodyFont);
                addBodyCell(table, safeText(e.getTitle()), bodyFont);
                addBodyCell(table, income ? "INCOME" : "EXPENSE", bodyFont);
                addBodyCell(table, safeText(e.getCategory()), bodyFont);
                addBodyCell(table, safeText(e.getDescription()), bodyFont);
                addBodyCell(table, String.format(Locale.US, "%.2f", e.getAmount()), bodyFont);
            }

            document.add(table);

            Paragraph summary = new Paragraph(
                    String.format(Locale.US,
                            "%nSummary — Total Income: INR %.2f   |   Total Expenses: INR %.2f   |   Net Balance: INR %.2f",
                            totalIncome, totalExpense, (totalIncome - totalExpense)),
                    FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, new Color(30, 41, 59)));
            summary.setSpacingBefore(12);
            document.add(summary);
        } catch (Exception ex) {
            ex.printStackTrace();
        } finally {
            document.close();
        }
    }

    private void addBodyCell(PdfPTable table, String value, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(value, font));
        cell.setPadding(6);
        table.addCell(cell);
    }

    @Override
    public void generateExcel(List<Expence> expenses, OutputStream os) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Transactions");

            CellStyle headerStyle = workbook.createCellStyle();
            org.apache.poi.ss.usermodel.Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.INDIGO.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            Row header = sheet.createRow(0);
            String[] cols = {"Date", "Title", "Type", "Category", "Description", "Amount"};
            for (int i = 0; i < cols.length; i++) {
                org.apache.poi.ss.usermodel.Cell cell = header.createCell(i);
                cell.setCellValue(cols[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowNum = 1;
            for (Expence e : expenses) {
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue(e.getDate() != null ? e.getDate().toString() : "");
                row.createCell(1).setCellValue(safeText(e.getTitle()));
                row.createCell(2).setCellValue(e.isIncome() ? "INCOME" : "EXPENSE");
                row.createCell(3).setCellValue(safeText(e.getCategory()));
                row.createCell(4).setCellValue(safeText(e.getDescription()));
                row.createCell(5).setCellValue(e.getAmount());
            }

            for (int i = 0; i < cols.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(os);
        }
    }

    private static String safeText(String val) {
        return val != null ? val : "";
    }
}
