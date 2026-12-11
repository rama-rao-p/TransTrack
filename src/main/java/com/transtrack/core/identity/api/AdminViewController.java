package com.transtrack.core.identity.api;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Routes clean {@code /admin} and {@code /admin/login} requests to static Admin pages.
 */
@Controller
public class AdminViewController {

    @GetMapping("/admin")
    public String adminDashboardPage() {
        return "forward:/admin/dashboard.html";
    }

    @GetMapping("/admin/login")
    public String adminLoginPage() {
        return "forward:/admin/login.html";
    }
}
