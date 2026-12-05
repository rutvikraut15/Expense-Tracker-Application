package com.expencetracker.controller;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.expencetracker.App.Service.ExpenceService;
import com.expencetracker.App.Service.UserService;
import com.expencetracker.model.Expence;
import com.expencetracker.model.User;

@Controller
public class controller {

    @Autowired
    ExpenceService expenceService;

    @Autowired
    UserService userService;

    @Autowired
    AuthUserHelper authUserHelper;

    @Value("${spring.security.oauth2.client.registration.google.client-id:not-configured}")
    private String googleClientId;

    @Value("${spring.security.oauth2.client.registration.apple.client-id:not-configured}")
    private String appleClientId;

    private void addAuthConfigAttributes(Model model) {
        boolean googleEnabled = googleClientId != null && !googleClientId.isBlank() && !"not-configured".equals(googleClientId);
        boolean appleEnabled = appleClientId != null && !appleClientId.isBlank() && !"not-configured".equals(appleClientId);
        model.addAttribute("googleEnabled", googleEnabled);
        model.addAttribute("appleEnabled", appleEnabled);
    }

    private void addCommonUserAttributes(Model model, User user, String activePage) {
        model.addAttribute("name", user.getName());
        model.addAttribute("email", user.getEmail());
        model.addAttribute("pfpUrl", user.getPfpUrl());
        model.addAttribute("activePage", activePage);
    }

    @GetMapping({ "/register", "/" })
    public String showRegistrationForm(Model model, Authentication authentication) {
        if (authUserHelper.getLoggedInUser(authentication) != null) {
            return "redirect:/home";
        }
        model.addAttribute("user", new User());
        addAuthConfigAttributes(model);
        return "register";
    }

    @PostMapping("/register")
    public String registerUser(
            @ModelAttribute("user") User user,
            @RequestParam(value = "confirmPassword", required = false) String confirmPassword,
            Model model) {

        addAuthConfigAttributes(model);

        if (user.getName() == null || user.getName().isBlank()) {
            model.addAttribute("errorMessage", "Please enter your full name.");
            return "register";
        }
        if (user.getEmail() == null || user.getEmail().isBlank()) {
            model.addAttribute("errorMessage", "Please enter a valid email address.");
            return "register";
        }

        String normalizedEmail = user.getEmail().trim().toLowerCase(Locale.ENGLISH);
        user.setEmail(normalizedEmail);
        user.setName(user.getName().trim());

        if (userService.findByEmail(normalizedEmail) != null) {
            model.addAttribute("errorMessage", "An account with this email already exists. Please sign in.");
            return "register";
        }
        if (user.getPassword() == null || user.getPassword().length() < 6) {
            model.addAttribute("errorMessage", "Password must be at least 6 characters long.");
            return "register";
        }
        if (confirmPassword != null && !user.getPassword().equals(confirmPassword)) {
            model.addAttribute("errorMessage", "Passwords do not match.");
            return "register";
        }

        userService.saveNewUser(user);
        return "redirect:/login?registered=true";
    }

    @GetMapping("/login")
    public String loginPage(Model model, Authentication authentication) {
        if (authUserHelper.getLoggedInUser(authentication) != null) {
            return "redirect:/home";
        }
        model.addAttribute("user", new User());
        addAuthConfigAttributes(model);
        return "login";
    }

    @GetMapping("/home")
    public String home(Model model, Authentication authentication) {
        User user = authUserHelper.getLoggedInUser(authentication);
        if (user == null) {
            return "redirect:/login?error=user-not-found";
        }

        addCommonUserAttributes(model, user, "dashboard");
        model.addAttribute("description", "Here is your financial overview.");
        model.addAttribute("currentMonth", YearMonth.now().format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)));

        // Core financial metrics from database
        double totalMonthlyExpenses = expenceService.totalMonthlyExpense(user.getId());
        double monthlyIncome = expenceService.totalMonthlyIncome(user.getId());
        double monthlySavings = monthlyIncome - totalMonthlyExpenses;

        double totalIncome = expenceService.totalIncome(user.getId());
        double totalExpenses = expenceService.totalExpence(user.getId());
        double totalBalance = totalIncome - totalExpenses;

        model.addAttribute("totalMonthlyExpenses", totalMonthlyExpenses);
        model.addAttribute("monthlyIncome", monthlyIncome);
        model.addAttribute("monthlySavings", monthlySavings);
        model.addAttribute("totalIncome", totalIncome);
        model.addAttribute("totalExpenses", totalExpenses);
        model.addAttribute("totalBalance", totalBalance);

        // Existing dashboard metrics
        long numTransaction = expenceService.numberOfTransaction(user);
        model.addAttribute("transactionCount", numTransaction);

        String topCategory = expenceService.topSpendingCategory(user);
        model.addAttribute("topCategory", topCategory);

        double lastTransaction = expenceService.lastTransaction(user);
        model.addAttribute("lastTransactionInfo", lastTransaction);

        Expence lastTransactionDetails = expenceService.lastTransactionDetails(user);
        model.addAttribute("tx", lastTransactionDetails);

        List<Expence> recentTransactions = expenceService.getRecentTransactions(user);
        model.addAttribute("recentTransactions", recentTransactions);

        // Charts from database
        Map<String, Double> categoryWise = expenceService.getCategoryWiseSpending(user);
        model.addAttribute("categoryWise", categoryWise);

        Map<String, Object> monthlyChart = expenceService.getMonthlyIncomeVsExpense(user, 6);
        model.addAttribute("monthlyLabels", monthlyChart.get("labels"));
        model.addAttribute("monthlyIncomeData", monthlyChart.get("income"));
        model.addAttribute("monthlyExpenseData", monthlyChart.get("expense"));

        Map<String, Object> trendChart = expenceService.getSpendingTrend(user, 14);
        model.addAttribute("trendLabels", trendChart.get("labels"));
        model.addAttribute("trendData", trendChart.get("values"));

        return "home";
    }

    @GetMapping("/transactions/new/show")
    public String showAddNewExpencePage(Model model, Authentication authentication) {
        User loggedInUser = authUserHelper.getLoggedInUser(authentication);
        if (loggedInUser == null) {
            return "redirect:/login";
        }

        Expence expence = new Expence();
        expence.setType("EXPENSE");
        expence.setDate(java.sql.Date.valueOf(LocalDate.now()));

        addCommonUserAttributes(model, loggedInUser, "newTransaction");
        model.addAttribute("expence", expence);
        model.addAttribute("isEdit", false);

        return "newTransactions";
    }

    @PostMapping("/transactions/new")
    public String newTransaction(
            @ModelAttribute("expence") Expence expence,
            Model model,
            Authentication authentication) {

        User user = authUserHelper.getLoggedInUser(authentication);
        if (user == null) {
            return "redirect:/login";
        }

        if (!isValidTransaction(expence, model)) {
            addCommonUserAttributes(model, user, "newTransaction");
            model.addAttribute("isEdit", false);
            return "newTransactions";
        }

        expence.setUser(user);
        expenceService.saveNewExpence(expence);

        return "redirect:/transactions?success=added";
    }

    @GetMapping("/transactions/edit/{id}")
    public String showEditTransactionPage(
            @PathVariable("id") Long id,
            Model model,
            Authentication authentication) {

        User user = authUserHelper.getLoggedInUser(authentication);
        if (user == null) {
            return "redirect:/login";
        }

        Optional<Expence> existing = expenceService.findByIdAndUser(id, user);
        if (existing.isEmpty()) {
            return "redirect:/transactions?error=not-found";
        }

        Expence tx = existing.get();
        if (tx.getType() == null || tx.getType().isBlank()) {
            tx.setType("EXPENSE");
        }

        addCommonUserAttributes(model, user, "transactions");
        model.addAttribute("expence", tx);
        model.addAttribute("isEdit", true);

        return "newTransactions";
    }

    @PostMapping("/transactions/edit/{id}")
    public String updateTransaction(
            @PathVariable("id") Long id,
            @ModelAttribute("expence") Expence formTx,
            Model model,
            Authentication authentication) {

        User user = authUserHelper.getLoggedInUser(authentication);
        if (user == null) {
            return "redirect:/login";
        }

        Optional<Expence> existingOpt = expenceService.findByIdAndUser(id, user);
        if (existingOpt.isEmpty()) {
            return "redirect:/transactions?error=not-found";
        }

        formTx.setId(id);
        if (!isValidTransaction(formTx, model)) {
            addCommonUserAttributes(model, user, "transactions");
            model.addAttribute("isEdit", true);
            return "newTransactions";
        }

        Expence existing = existingOpt.get();
        existing.setTitle(formTx.getTitle().trim());
        existing.setAmount(formTx.getAmount());
        existing.setCategory(formTx.getCategory().trim());
        existing.setType(formTx.getType());
        existing.setDate(formTx.getDate());
        existing.setDescription(formTx.getDescription() != null ? formTx.getDescription().trim() : null);

        expenceService.saveNewExpence(existing);
        return "redirect:/transactions?success=updated";
    }

    @PostMapping("/transactions/delete/{id}")
    public String deleteTransaction(
            @PathVariable("id") Long id,
            Authentication authentication) {

        User user = authUserHelper.getLoggedInUser(authentication);
        if (user == null) {
            return "redirect:/login";
        }

        boolean deleted = expenceService.deleteTransactionForUser(id, user);
        return deleted
                ? "redirect:/transactions?success=deleted"
                : "redirect:/transactions?error=not-found";
    }

    private boolean isValidTransaction(Expence expence, Model model) {
        if (expence.getTitle() == null || expence.getTitle().isBlank()) {
            model.addAttribute("errorMessage", "Please enter a transaction title.");
            return false;
        }
        if (expence.getAmount() <= 0) {
            model.addAttribute("errorMessage", "Amount must be greater than zero.");
            return false;
        }
        if (expence.getCategory() == null || expence.getCategory().isBlank()) {
            model.addAttribute("errorMessage", "Please select a category.");
            return false;
        }
        if (expence.getDate() == null) {
            model.addAttribute("errorMessage", "Please select a valid date.");
            return false;
        }
        return true;
    }

    @GetMapping("/transactions")
    public String viewTransactions(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            Model model,
            Authentication authentication) {

        User loggedInUser = authUserHelper.getLoggedInUser(authentication);
        if (loggedInUser == null) {
            return "redirect:/login";
        }

        List<Expence> expences = expenceService.searchTransactions(
                loggedInUser, keyword, type, category, from, to);

        double filteredIncome = expences.stream()
                .filter(Expence::isIncome)
                .mapToDouble(Expence::getAmount)
                .sum();
        double filteredExpense = expences.stream()
                .filter(e -> !e.isIncome())
                .mapToDouble(Expence::getAmount)
                .sum();

        addCommonUserAttributes(model, loggedInUser, "transactions");
        model.addAttribute("expences", expences);
        model.addAttribute("categories", expenceService.getDistinctCategories(loggedInUser));
        model.addAttribute("keyword", keyword);
        model.addAttribute("type", type);
        model.addAttribute("category", category);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("filteredIncome", filteredIncome);
        model.addAttribute("filteredExpense", filteredExpense);
        model.addAttribute("filteredCount", expences.size());

        return "viewTransactions";
    }

    @GetMapping("/logout")
    public String logout() {
        return "redirect:/login?logout=true";
    }

    @GetMapping("/profile")
    public String showProfile(Authentication authentication, Model model) {
        User loggedInUser = authUserHelper.getLoggedInUser(authentication);
        if (loggedInUser == null) {
            return "redirect:/login";
        }

        addCommonUserAttributes(model, loggedInUser, "profile");
        model.addAttribute("user", loggedInUser);
        model.addAttribute("createdAt", loggedInUser.getCreatedAt());

        double totalExpense = expenceService.totalExpence(loggedInUser.getId());
        double totalIncome = expenceService.totalIncome(loggedInUser.getId());
        double totalMonthlyExpense = expenceService.totalMonthlyExpense(loggedInUser.getId());
        long transactionCount = expenceService.numberOfTransaction(loggedInUser);

        model.addAttribute("totalExpenses", totalExpense);
        model.addAttribute("totalIncome", totalIncome);
        model.addAttribute("totalMonthlyExpenses", totalMonthlyExpense);
        model.addAttribute("transactionCount", transactionCount);
        model.addAttribute("authProvider",
                (loggedInUser.getPassword() == null || loggedInUser.getPassword().isBlank())
                        ? "Social Login (OAuth2)"
                        : "Email & Password");

        return "profile";
    }

    @PostMapping("/profile/update")
    public String updateProfile(
            @RequestParam("name") String name,
            @RequestParam(value = "pfpUrl", required = false) String pfpUrl,
            Authentication authentication) {

        User loggedInUser = authUserHelper.getLoggedInUser(authentication);
        if (loggedInUser == null) {
            return "redirect:/login";
        }

        if (name == null || name.isBlank()) {
            return "redirect:/profile?error=invalid-name";
        }

        userService.updateUserProfile(loggedInUser, name, pfpUrl);
        return "redirect:/profile?updated=true";
    }
}
