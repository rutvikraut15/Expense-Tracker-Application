package com.expencetracker.controller;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.expencetracker.model.Expence;
import com.expencetracker.model.User;
import com.expencetracker.repository.ExpenceRepository;

@Controller
public class CategorySummaryController {

    @Autowired
    private ExpenceRepository expenceRepository;

    @Autowired
    private AuthUserHelper authUserHelper;

    @GetMapping("/categories")
    public String showCategorySummary(Model model, Authentication authentication) {
        User user = authUserHelper.getLoggedInUser(authentication);
        if (user == null) {
            return "redirect:/login?error=user-not-found";
        }

        List<Expence> allTransactions = expenceRepository.findByUserId(user.getId());

        // Focus category breakdown on expense transactions
        List<Expence> expenses = allTransactions.stream()
                .filter(e -> !e.isIncome())
                .filter(e -> e.getCategory() != null && !e.getCategory().isBlank())
                .collect(Collectors.toList());

        double grandTotal = expenses.stream()
                .mapToDouble(Expence::getAmount)
                .sum();

        Map<String, List<Expence>> grouped = expenses.stream()
                .collect(Collectors.groupingBy(Expence::getCategory));

        List<Map<String, Object>> summary = new ArrayList<>();

        for (Map.Entry<String, List<Expence>> entry : grouped.entrySet()) {
            String category = entry.getKey();
            List<Expence> list = entry.getValue();

            list.sort(
                Comparator.comparing(
                    Expence::getDate,
                    Comparator.nullsLast(Comparator.naturalOrder())
                ).reversed()
            );

            Expence last = list.get(0);
            double total = list.stream().mapToDouble(Expence::getAmount).sum();
            double percentage = grandTotal > 0 ? Math.round((total * 1000.0) / grandTotal) / 10.0 : 0.0;

            Map<String, Object> row = new HashMap<>();
            row.put("category", category);
            row.put("lastExpenseTitle", last.getTitle());
            row.put("lastExpenseDate", last.getDate());
            row.put("total", total);
            row.put("count", list.size());
            row.put("percentage", percentage);
            row.put("icon", resolveCategoryIcon(category));
            row.put("accentColor", resolveCategoryColor(category));

            summary.add(row);
        }

        // Highest spending categories first
        summary.sort((a, b) -> Double.compare((Double) b.get("total"), (Double) a.get("total")));

        List<String> categoryLabels = summary.stream()
                .map(r -> (String) r.get("category"))
                .collect(Collectors.toList());
        List<Double> categoryTotals = summary.stream()
                .map(r -> (Double) r.get("total"))
                .collect(Collectors.toList());

        model.addAttribute("name", user.getName());
        model.addAttribute("email", user.getEmail());
        model.addAttribute("pfpUrl", user.getPfpUrl());
        model.addAttribute("activePage", "categories");
        model.addAttribute("summary", summary);
        model.addAttribute("totalSpending", grandTotal);
        model.addAttribute("categoryCount", summary.size());
        model.addAttribute("topCategoryName", summary.isEmpty() ? "No Expense Yet" : summary.get(0).get("category"));
        model.addAttribute("categoryLabels", categoryLabels);
        model.addAttribute("categoryTotals", categoryTotals);

        return "category";
    }

    private String resolveCategoryIcon(String category) {
        if (category == null) return "bi-tag";
        return switch (category.trim().toLowerCase(Locale.ENGLISH)) {
            case "groceries" -> "bi-cart3";
            case "food", "dining" -> "bi-cup-hot";
            case "drink", "drinks" -> "bi-cup-straw";
            case "utilities", "bills" -> "bi-lightning-charge";
            case "transport", "travel" -> "bi-car-front";
            case "entertainment" -> "bi-film";
            case "health", "medical" -> "bi-heart-pulse";
            case "rent", "housing" -> "bi-house-door";
            case "shopping" -> "bi-bag";
            case "education" -> "bi-book";
            default -> "bi-grid";
        };
    }

    private String resolveCategoryColor(String category) {
        if (category == null) return "#4F46E5";
        return switch (category.trim().toLowerCase(Locale.ENGLISH)) {
            case "groceries" -> "#10B981";
            case "food", "dining" -> "#F59E0B";
            case "drink", "drinks" -> "#06B6D4";
            case "utilities", "bills" -> "#6366F1";
            case "transport", "travel" -> "#3B82F6";
            case "entertainment" -> "#EC4899";
            case "health", "medical" -> "#EF4444";
            case "rent", "housing" -> "#8B5CF6";
            case "shopping" -> "#F97316";
            default -> "#4F46E5";
        };
    }
}
