
package com.expencetracker.App;

import java.awt.Desktop;
import java.awt.GraphicsEnvironment;
import java.net.URI;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = "com.expencetracker")

@EnableJpaRepositories(basePackages = "com.expencetracker.repository")

@EntityScan(basePackages = "com.expencetracker.model")

public class ExpenseTrackerApplication {

    public static void main(String[] args) {

        SpringApplication.run(ExpenseTrackerApplication.class, args);

        openHomePage();
    }

    private static void openHomePage() {
        try {
            if (!GraphicsEnvironment.isHeadless() && Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(
                    new URI("http://localhost:8080")
                );
            }
        } catch (Exception e) {
            // Ignore auto-open failures in restricted/headless environments
        }
    }
}
