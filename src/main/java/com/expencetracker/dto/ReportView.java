package com.expencetracker.dto;

import java.util.List;

// dto = data transfer object
public record ReportView(
        // summary cards
        double totalIncome,
        double totalExpense,
        double netSavings,
        double avgPerDay,
        String monthChangePercent,
        Double monthChangePercentNumeric,
        String peakDay,
        double peakDayAmount,
        String currentRangeLabel,
        String totalInRangeLabel,

        // charts
        List<String> chartCategoryLabels,
        List<Double> chartCategoryData,
        List<String> dailyTrendLabels,
        List<Double> dailyTrendData,
        List<String> monthlyLabels,
        List<Double> monthlyIncomeData,
        List<Double> monthlyExpenseData,

        // lists
        List<TopCategoryRow> top5,

        // dropdown
        List<String> categories
) {}
