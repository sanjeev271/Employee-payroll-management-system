package com.example.demo.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.example.demo.model.Employee;
import com.example.demo.model.Payroll;
import com.example.demo.repository.EmployeeRepository;
import com.example.demo.repository.PayrollRepository;
import com.example.demo.service.EmployeeService;
import com.example.demo.service.PayrollService;
import com.example.demo.service.AdminService;
import com.example.demo.service.AttendanceService;
import org.springframework.ui.Model;

import java.time.YearMonth;
import java.util.Map;
import java.util.List;

import java.io.File;

@Controller
@RequestMapping("/employee-payroll")
public class EmployeePayrollController {

    @Autowired
    private EmployeeService employeeService;

    @Autowired
    private PayrollService payrollService;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private PayrollRepository payrollRepository;

    @Autowired
    private AdminService adminService;

    @Autowired
    private AttendanceService attendanceService;

    @GetMapping("/employees")
    public String getAllEmployees(Model model) {
        model.addAttribute("employees", employeeService.getAllEmployees());
        return "employee-list";
    }

    @GetMapping("/dashboard")
    public String employeeDashboard(@RequestParam(required = false) String updated, 
                                    Model model, 
                                    org.springframework.security.core.Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return "redirect:/login";
        }
        
        String email = authentication.getName();
        Employee employee = employeeRepository.findByEmail(email);
        
        if (employee == null) {
            // User is authenticated but not found as employee
            return "redirect:/login";
        }
        
        model.addAttribute("employee", employee);
        if ("true".equals(updated)) {
            model.addAttribute("successMessage", "Profile updated successfully!");
        }
        
        // Calculate attendance-based deductions for current month
        YearMonth currentMonth = YearMonth.now();
        java.time.LocalDate start = currentMonth.atDay(1);
        java.time.LocalDate end = currentMonth.atEndOfMonth();
        
        Map<String, Object> wageCalculation = attendanceService.calculateWageForEmployee(employee, start, end);
        model.addAttribute("wageCalculation", wageCalculation);
        
        // Get or create payroll to show current deductions
        com.example.demo.model.Payroll payroll = payrollService.getOrCreatePayroll(employee);
        model.addAttribute("payroll", payroll);
        
        // Get attendance records for the employee (sorted by date descending, limit to last 30 records)
        List<com.example.demo.model.Attendance> attendanceRecords = attendanceService.getAttendanceByEmployee(employee);
        // Sort by date descending and limit to last 30 records
        attendanceRecords = attendanceRecords.stream()
            .sorted((a1, a2) -> a2.getDate().compareTo(a1.getDate()))
            .limit(30)
            .collect(java.util.stream.Collectors.toList());
        model.addAttribute("attendanceRecords", attendanceRecords);
        
        // Don't show QR code on initial dashboard load - only show after clicking "Generate Payroll"
        return "employee-dashboard";
    }

    @PostMapping("/employee")
    @ResponseBody
    public ResponseEntity<?> createEmployee(@RequestBody Employee employee) {
        return ResponseEntity.ok(employeeService.saveEmployee(employee));
    }

    @PostMapping("/generate/{employeeId}")
    @ResponseBody
    public ResponseEntity<?> generatePayroll(@PathVariable Long employeeId) throws Exception {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new RuntimeException("Employee not found"));
        return ResponseEntity.ok(payrollService.generatePayroll(employee));
    }

    @PostMapping("/generate-payroll/{employeeId}")
    public String generatePayrollAndShow(Model model, @PathVariable Long employeeId) {
        try {
            Employee employee = employeeRepository.findById(employeeId)
                    .orElseThrow(() -> new RuntimeException("Employee not found"));
            
            Payroll payroll = payrollService.generatePayroll(employee);
            model.addAttribute("employee", employee);
            
            // Extract just the filename from the full path
            String qrPath = payroll.getQrCodePath();
            String fileName = qrPath.substring(qrPath.lastIndexOf(File.separator) + 1);
            model.addAttribute("qrCodePath", payroll.getQrCodePath());
            model.addAttribute("qrCodeFileName", fileName);
            
            return "employee-dashboard";
        } catch (Exception e) {
            model.addAttribute("error", "Failed to generate payroll: " + e.getMessage());
            Employee employee = employeeRepository.findById(employeeId).orElse(null);
            if (employee != null) {
                model.addAttribute("employee", employee);
            }
            return "employee-dashboard";
        }
    }

    @GetMapping("/view-salary/{employeeId}")
    public String viewSalary(@PathVariable Long employeeId, Model model, 
                             org.springframework.security.core.Authentication authentication) {
        try {
            // Verify employee exists
            Employee employee = employeeRepository.findById(employeeId)
                    .orElseThrow(() -> new RuntimeException("Employee not found"));
            
            // Check if user has permission (must be the employee themselves or admin)
            if (authentication != null && authentication.isAuthenticated()) {
                String email = authentication.getName();
                boolean isEmployee = employee.getEmail() != null && employee.getEmail().equals(email);
                boolean isAdmin = authentication.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
                
                if (!isEmployee && !isAdmin) {
                    model.addAttribute("error", "You don't have permission to view this salary.");
                    return "redirect:/employee-payroll/dashboard";
                }
            }
            
            // Get payroll or create a basic one if it doesn't exist
            Payroll payroll = payrollRepository.findByEmployeeId(employeeId).orElse(null);
            
            if (payroll == null) {
                // If payroll doesn't exist, generate it automatically
                payroll = payrollService.generatePayroll(employee);
            }
            
            // Extract QR code filename if it exists
            if (payroll.getQrCodePath() != null) {
                String qrPath = payroll.getQrCodePath();
                String fileName = qrPath.substring(qrPath.lastIndexOf(File.separator) + 1);
                model.addAttribute("qrCodeFileName", fileName);
            }
            
            model.addAttribute("payroll", payroll);
            model.addAttribute("employee", employee);
            return "employee-salary";
        } catch (Exception e) {
            model.addAttribute("error", "Unable to load salary details: " + e.getMessage());
            return "redirect:/employee-payroll/dashboard";
        }
    }

    @GetMapping("/qr-salary/{employeeId}")
    public String qrViewSalary(@PathVariable Long employeeId, Model model) {
        Payroll payroll = payrollRepository.findByEmployeeId(employeeId)
                .orElseThrow(() -> new RuntimeException("Payroll not found"));
        model.addAttribute("payroll", payroll);
        return "qr-salary-view";
    }

    @GetMapping("/api/salary/{employeeId}")
    @ResponseBody
    public ResponseEntity<?> getSalaryData(@PathVariable Long employeeId) {
        try {
            Payroll payroll = payrollRepository.findByEmployeeId(employeeId)
                    .orElseThrow(() -> new RuntimeException("Payroll not found"));
            
            java.util.Map<String, Object> data = new java.util.HashMap<>();
            data.put("employeeId", payroll.getEmployee().getId());
            data.put("employeeName", payroll.getEmployee().getName());
            data.put("employeeEmail", payroll.getEmployee().getEmail());
            data.put("department", payroll.getEmployee().getDepartment());
            data.put("basicSalary", payroll.getBasicSalary());
            data.put("allowances", payroll.getAllowances());
            data.put("deductions", payroll.getDeductions());
            data.put("netSalary", payroll.getNetSalary());
            data.put("payDate", payroll.getPayDate() != null ? payroll.getPayDate().toString() : null);
            
            return ResponseEntity.ok(data);
        } catch (Exception e) {
            return ResponseEntity.status(404).body("Payroll not found");
        }
    }

    @PostMapping("/update-profile")
    public String updateProfile(@RequestParam String email,
                               @RequestParam(required = false) String password,
                               Model model,
                               org.springframework.security.core.Authentication authentication) {
        try {
            if (authentication == null || !authentication.isAuthenticated()) {
                return "redirect:/login";
            }
            
            String currentEmail = authentication.getName();
            Employee employee = employeeRepository.findByEmail(currentEmail);
            
            if (employee == null) {
                model.addAttribute("error", "Employee not found");
                model.addAttribute("employee", employee);
                return "employee-dashboard";
            }
            
            // Check if email is being changed and if new email already exists
            if (!email.equalsIgnoreCase(employee.getEmail())) {
                Employee existingEmployeeByEmail = employeeRepository.findByEmail(email);
                if (existingEmployeeByEmail != null && !existingEmployeeByEmail.getId().equals(employee.getId())) {
                    model.addAttribute("error", "Email already exists. Please use a different email.");
                    model.addAttribute("employee", employee);
                    return "employee-dashboard";
                }
            }
            
            // Update email
            employee.setEmail(email);
            
            // Update password only if provided
            if (password != null && !password.trim().isEmpty()) {
                employee.setPassword(adminService.getPasswordEncoder().encode(password));
            }
            
            // Save updated employee
            employeeRepository.save(employee);
            
            return "redirect:/employee-payroll/dashboard?updated=true";
        } catch (Exception e) {
            String currentEmail = authentication.getName();
            Employee employee = employeeRepository.findByEmail(currentEmail);
            model.addAttribute("error", "Failed to update profile: " + e.getMessage());
            model.addAttribute("employee", employee);
            return "employee-dashboard";
        }
    }
}