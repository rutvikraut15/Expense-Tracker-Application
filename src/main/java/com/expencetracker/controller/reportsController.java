package com.expencetracker.controller;

import com.expencetracker.App.Service.ExpenceService;
import com.expencetracker.App.Service.ReportsService;
import com.expencetracker.dto.ReportView;
import com.expencetracker.model.Expence;
import com.expencetracker.model.User;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.io.IOException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Controller
public class reportsController {

    private final ReportsService reportsService;
    private final ExpenceService expenceService;
    private final AuthUserHelper authUserHelper;

    public reportsController(
            ReportsService reportsService,
            ExpenceService expenceService,
            AuthUserHelper authUserHelper) {

        this.reportsService = reportsService;
        this.expenceService = expenceService;
        this.authUserHelper = authUserHelper;
    }

    @GetMapping("/reports")
    public String showReports(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Double min,
            @RequestParam(required = false) Double max,
            @RequestParam(required = false, defaultValue = "daily") String granularity,
            Model model,
            Authentication authentication) {

        User user = authUserHelper.getLoggedInUser(authentication);
        if (user == null) {
            return "redirect:/login?error=user-not-found";
        }

        LocalDate effectiveTo = to != null ? to : LocalDate.now();
        LocalDate effectiveFrom = from != null ? from : YearMonth.from(effectiveTo).atDay(1);

        ReportView view = reportsService.buildReport(user, effectiveFrom, effectiveTo, category, min, max, granularity);

        model.addAttribute("name", user.getName());
        model.addAttribute("email", user.getEmail());
        model.addAttribute("pfpUrl", user.getPfpUrl());
        model.addAttribute("activePage", "reports");

        model.addAttribute("from", effectiveFrom);
        model.addAttribute("to", effectiveTo);
        model.addAttribute("category", category);
        model.addAttribute("min", min);
        model.addAttribute("max", max);
        model.addAttribute("granularity", granularity);

        model.addAttribute("totalIncome", view.totalIncome());
        model.addAttribute("totalExpense", view.totalExpense());
        model.addAttribute("netSavings", view.netSavings());
        model.addAttribute("avgPerDay", view.avgPerDay());
        model.addAttribute("monthChangePercent", view.monthChangePercent());
        model.addAttribute("monthChangePercentNumeric", view.monthChangePercentNumeric());
        model.addAttribute("peakDay", view.peakDay());
        model.addAttribute("peakDayAmount", view.peakDayAmount());
        model.addAttribute("currentRangeLabel", view.currentRangeLabel());
        model.addAttribute("totalInRange", view.totalInRangeLabel());

        model.addAttribute("chartCategoryLabels", view.chartCategoryLabels());
        model.addAttribute("chartCategoryData", view.chartCategoryData());
        model.addAttribute("dailyTrendLabels", view.dailyTrendLabels());
        model.addAttribute("dailyTrendData", view.dailyTrendData());
        model.addAttribute("monthlyLabels", view.monthlyLabels());
        model.addAttribute("monthlyIncomeData", view.monthlyIncomeData());
        model.addAttribute("monthlyExpenseData", view.monthlyExpenseData());

        model.addAttribute("top5", view.top5());
        model.addAttribute("categories", view.categories());

        return "reports";
    }

    @GetMapping("/download/pdf")
    public void downloadPdf(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String category,
            HttpServletResponse response,
            Authentication authentication) throws IOException {

        User user = authUserHelper.getLoggedInUser(authentication);
        if (user == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Please login to download your report");
            return;
        }

        response.setContentType("application/pdf");
        response.setHeader("Content-Disposition", "attachment; filename=finance-report.pdf");

        List<Expence> expenses = (from != null || to != null || (category != null && !category.isBlank()))
                ? expenceService.searchTransactions(user, null, null, category, from, to)
                : expenceService.getExpensesByUser(user);

        reportsService.generatePdf(expenses, response.getOutputStream());
    }

    @GetMapping("/download/excel")
    public void downloadExcel(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String category,
            HttpServletResponse response,
            Authentication authentication) throws IOException {

        User user = authUserHelper.getLoggedInUser(authentication);
        if (user == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Please login to download your report");
            return;
        }

        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename=finance-report.xlsx");

        List<Expence> expenses = (from != null || to != null || (category != null && !category.isBlank()))
                ? expenceService.searchTransactions(user, null, null, category, from, to)
                : expenceService.getExpensesByUser(user);

        reportsService.generateExcel(expenses, response.getOutputStream());
    }
}
