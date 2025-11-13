package com.example.demo.controller;

import com.example.demo.model.Admin;
import com.example.demo.service.AdminService;
import com.example.demo.service.EmployeeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Controller
public class AuthController {

    @Autowired
    private AdminService adminService;

    @Autowired
    private EmployeeService employeeService;

    @Autowired
    private AuthenticationManager authenticationManager;

    // ----- HOME PAGE -----
    @GetMapping("/")
    public String root() {
        return "redirect:/home";
    }

    @GetMapping("/home")
    public String home() {
        return "home";
    }

    // ----- ABOUT PAGE -----
    @GetMapping("/about")
    public String about() {
        return "about";
    }

    // ----- LOGIN -----
    @GetMapping("/login")
    public String loginPage(@RequestParam(required = false) String error, Model model) {
        if (error != null) {
            model.addAttribute("error", "Invalid credentials. Please try again.");
        }
        return "login";
    }

    @PostMapping("/login")
    public String login(@RequestParam String email,
                        @RequestParam String password,
                        @RequestParam String role,
                        Model model,
                        HttpServletRequest request,
                        HttpServletResponse response) {

        if ("admin".equalsIgnoreCase(role)) {
            try {
                // Authenticate through Spring Security
                Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, password)
                );
                // Set authentication in security context
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(authentication);
                SecurityContextHolder.setContext(context);
                
                // Save security context to session
                SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();
                securityContextRepository.saveContext(context, request, response);
                
                return "redirect:/admin/dashboard";
            } catch (BadCredentialsException e) {
                model.addAttribute("error", "Invalid Admin credentials");
                return "login";
            } catch (Exception e) {
                model.addAttribute("error", "Authentication failed: " + e.getMessage());
                return "login";
            }
        } else if ("employee".equalsIgnoreCase(role)) {
            try {
                // Authenticate employee through Spring Security
                Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, password)
                );
                // Set authentication in security context
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(authentication);
                SecurityContextHolder.setContext(context);
                
                // Save security context to session
                SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();
                securityContextRepository.saveContext(context, request, response);
                
                return "redirect:/employee-payroll/dashboard";
            } catch (BadCredentialsException e) {
                model.addAttribute("error", "Invalid Employee credentials");
                return "login";
            } catch (Exception e) {
                model.addAttribute("error", "Authentication failed: " + e.getMessage());
                return "login";
            }
        }
        model.addAttribute("error", "Invalid role");
        return "login";
    }

    // ----- SIGNUP -----
    @GetMapping("/signup")
    public String signupPage() {
        return "signup";
    }

    @PostMapping("/signup")
    public String signup(@RequestParam String username,
                        @RequestParam String email,
                        @RequestParam String password,
                        Model model) {
        try {
            // Check if admin already exists
            if (adminService.findByEmail(email).isPresent()) {
                model.addAttribute("error", "Admin with this email already exists");
                return "signup";
            }
            
            Admin admin = new Admin();
            admin.setUsername(username);
            admin.setEmail(email);
            admin.setPassword(password);
            admin.setRole("ROLE_ADMIN");
            adminService.signup(admin);
            return "redirect:/login";
        } catch (Exception e) {
            model.addAttribute("error", "Signup failed: " + e.getMessage());
            return "signup";
        }
    }

    @GetMapping("/redirectBasedOnRole")
    public String redirectBasedOnRole(Authentication authentication) {
        if (authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))) {
            return "redirect:/admin/dashboard";
        } else if (authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_EMPLOYEE"))) {
            return "redirect:/employee-payroll/dashboard";
        }
        return "redirect:/login";
    }
}
