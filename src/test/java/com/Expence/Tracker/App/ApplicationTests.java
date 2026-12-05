package com.Expence.Tracker.App;

import com.expencetracker.App.ExpenseTrackerApplication;
import com.expencetracker.model.Expence;
import com.expencetracker.model.User;
import com.expencetracker.repository.ExpenceRepository;
import com.expencetracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = ExpenseTrackerApplication.class)
class ApplicationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ExpenceRepository expenceRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;
    private User testUser;
    private User otherUser;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        expenceRepository.deleteAll();
        userRepository.deleteAll();

        testUser = userRepository.save(User.builder()
                .name("Test Developer")
                .email("dev@example.com")
                .password(passwordEncoder.encode("secret123"))
                .createdAt(Date.valueOf(LocalDate.now()))
                .build());

        otherUser = userRepository.save(User.builder()
                .name("Other User")
                .email("other@example.com")
                .password(passwordEncoder.encode("secret123"))
                .createdAt(Date.valueOf(LocalDate.now()))
                .build());
    }

    @Test
    void contextLoads() {
        assertNotNull(context);
    }

    @Test
    void publicAuthPagesRenderAndProtectedPagesRedirectToLogin() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Welcome back")));

        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Create an account")));

        mockMvc.perform(get("/home"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void registrationCreatesEncryptedUserAndEnforcesCsrf() throws Exception {
        mockMvc.perform(post("/register")
                        .param("name", "New User")
                        .param("email", "newuser@example.com")
                        .param("password", "password123")
                        .param("confirmPassword", "password123"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("name", "New User")
                        .param("email", "newuser@example.com")
                        .param("password", "password123")
                        .param("confirmPassword", "password123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?registered=true"));

        User created = userRepository.findByEmail("newuser@example.com");
        assertNotNull(created);
        assertTrue(passwordEncoder.matches("password123", created.getPassword()));
    }

    @Test
    @WithMockUser(username = "dev@example.com")
    void fullFinanceWorkflowDashboardTransactionsCategoriesReportsProfile() throws Exception {
        LocalDate today = LocalDate.now();

        // Add Income
        mockMvc.perform(post("/transactions/new")
                        .with(csrf())
                        .param("type", "INCOME")
                        .param("title", "Monthly Salary")
                        .param("amount", "50000")
                        .param("category", "Salary")
                        .param("date", today.toString())
                        .param("description", "Tech Corp"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/transactions?success=added"));

        // Add Expense
        mockMvc.perform(post("/transactions/new")
                        .with(csrf())
                        .param("type", "EXPENSE")
                        .param("title", "Weekly Groceries")
                        .param("amount", "2500")
                        .param("category", "Groceries")
                        .param("date", today.toString())
                        .param("description", "Fresh produce"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/transactions?success=added"));

        // Verify Dashboard renders real DB totals (50,000 income, 2,500 expense, 47,500 balance)
        mockMvc.perform(get("/home"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalIncome", 50000.0))
                .andExpect(model().attribute("totalExpenses", 2500.0))
                .andExpect(model().attribute("totalBalance", 47500.0))
                .andExpect(model().attribute("monthlySavings", 47500.0))
                .andExpect(content().string(containsString("Weekly Groceries")));

        // Verify Transactions page & filter
        mockMvc.perform(get("/transactions").param("type", "EXPENSE"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("filteredCount", 1))
                .andExpect(content().string(containsString("Weekly Groceries")));

        // Verify Categories page
        mockMvc.perform(get("/categories"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalSpending", 2500.0))
                .andExpect(content().string(containsString("Groceries")));

        // Verify Reports page and PDF/Excel downloads
        mockMvc.perform(get("/reports"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalIncome", 50000.0))
                .andExpect(model().attribute("totalExpense", 2500.0))
                .andExpect(model().attribute("netSavings", 47500.0));

        byte[] pdfBytes = mockMvc.perform(get("/download/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();
        assertTrue(pdfBytes.length > 100);

        byte[] excelBytes = mockMvc.perform(get("/download/excel"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        assertTrue(excelBytes.length > 100);

        // Verify Edit and Delete ownership checks
        List<Expence> userTxs = expenceRepository.findByUser(testUser);
        assertEquals(2, userTxs.size());
        Long expenseId = userTxs.stream().filter(e -> !e.isIncome()).findFirst().orElseThrow().getId();

        Expence otherTx = expenceRepository.save(Expence.builder()
                .title("Other Secret")
                .amount(999.0)
                .category("Others")
                .type("EXPENSE")
                .date(Date.valueOf(today))
                .user(otherUser)
                .build());

        // Cannot edit or delete other user's transaction
        mockMvc.perform(get("/transactions/edit/" + otherTx.getId()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/transactions?error=not-found"));

        mockMvc.perform(post("/transactions/delete/" + otherTx.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/transactions?error=not-found"));
        assertTrue(expenceRepository.findById(otherTx.getId()).isPresent());

        // Can edit and delete own transaction
        mockMvc.perform(post("/transactions/edit/" + expenseId)
                        .with(csrf())
                        .param("type", "EXPENSE")
                        .param("title", "Updated Groceries")
                        .param("amount", "3000")
                        .param("category", "Groceries")
                        .param("date", today.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/transactions?success=updated"));
        assertEquals(3000.0, expenceRepository.findById(expenseId).orElseThrow().getAmount());

        mockMvc.perform(post("/transactions/delete/" + expenseId).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/transactions?success=deleted"));
        assertTrue(expenceRepository.findById(expenseId).isEmpty());

        // Verify Profile page & update
        mockMvc.perform(get("/profile"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Test Developer")));

        mockMvc.perform(post("/profile/update")
                        .with(csrf())
                        .param("name", "Updated Developer")
                        .param("pfpUrl", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile?updated=true"));
        assertEquals("Updated Developer", userRepository.findByEmail("dev@example.com").getName());
    }

    @Test
    void duplicateRegistrationAndFormLoginLogoutWork() throws Exception {
        // Duplicate email returns register view with error message
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("name", "Duplicate")
                        .param("email", "dev@example.com")
                        .param("password", "secret123")
                        .param("confirmPassword", "secret123"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("errorMessage"));

        // Mismatched passwords returns register view with error message
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("name", "Mismatch")
                        .param("email", "mismatch@example.com")
                        .param("password", "secret123")
                        .param("confirmPassword", "different"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("errorMessage"));

        // Form login with valid credentials redirects to /home
        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "dev@example.com")
                        .param("password", "secret123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/home"));

        // Logout with CSRF redirects to /login?logout=true
        mockMvc.perform(post("/logout").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?logout=true"));
    }
}
