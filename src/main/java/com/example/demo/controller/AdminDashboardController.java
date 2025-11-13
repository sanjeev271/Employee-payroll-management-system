package com.example.demo.controller;

import com.example.demo.model.Employee;
import com.example.demo.model.Attendance;
import com.example.demo.model.Admin;
import com.example.demo.repository.AdminRepository;
import com.example.demo.service.EmployeeService;
import com.example.demo.service.AdminService;
import com.example.demo.service.AttendanceService;
import com.example.demo.service.PayrollService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;
import org.springframework.web.multipart.MultipartFile;

@Controller
@RequestMapping("/admin")
public class AdminDashboardController {

    @Autowired
    private EmployeeService employeeService;

    @Autowired
    private AdminService adminService;

    @Autowired
    private AttendanceService attendanceService;

    @Autowired
    private PayrollService payrollService;

    @Autowired
    private AdminRepository adminRepository;

    // Helper method to get current admin
    private Admin getCurrentAdmin(org.springframework.security.core.Authentication authentication) {
        if (authentication != null && authentication.isAuthenticated()) {
            String email = authentication.getName();
            return adminRepository.findByEmail(email).orElse(null);
        }
        return null;
    }

    @GetMapping("/dashboard")
    public String adminDashboard(@RequestParam(required = false) String success, 
                                 Model model,
                                 org.springframework.security.core.Authentication authentication) {
        // Get current admin user
        Admin admin = getCurrentAdmin(authentication);
        if (admin != null) {
            model.addAttribute("admin", admin);
        }
        
        model.addAttribute("employees", employeeService.getAllEmployees());
        model.addAttribute("employee", new Employee());
        if (success != null) {
            Employee emp = employeeService.findById(Long.parseLong(success));
            if (emp != null) {
                model.addAttribute("successMessage", "Employee created successfully! Employee ID: " + emp.getId() + 
                                  " | Email: " + emp.getEmail() + " | Use email to login.");
            }
        }
        return "admin-dashboard";
    }

    @PostMapping("/add-employee")
    public String addEmployee(@RequestParam String name,
                                 @RequestParam String email,
                                 @RequestParam(required = false) String department,
                                 @RequestParam String password,
                                 @RequestParam(required = false) Double baseSalary,
                                 @RequestParam(required = false) Double allowance,
                                 @RequestParam(required = false) MultipartFile image,
                                 Model model) {
        try {
            // Check if employee with same email already exists
            Employee existingEmployeeByEmail = employeeService.getAllEmployees().stream()
                .filter(e -> e.getEmail() != null && e.getEmail().equalsIgnoreCase(email))
                .findFirst()
                .orElse(null);
            
            if (existingEmployeeByEmail != null) {
                model.addAttribute("error", "Employee with this email already exists");
                model.addAttribute("employees", employeeService.getAllEmployees());
                model.addAttribute("employee", new Employee());
                return "admin-dashboard";
            }

            Employee employee = new Employee();
            employee.setName(name);
            employee.setEmail(email);
            employee.setRole("ROLE_EMPLOYEE");
            employee.setPassword(adminService.getPasswordEncoder().encode(password));
            
            // Set department if provided
            if (department != null && !department.trim().isEmpty()) {
                employee.setDepartment(department);
            }
            
            // Set salary information if provided
            if (baseSalary != null) {
                employee.setBaseSalary(baseSalary);
                // Calculate tax as 18% of base salary (store in deduction field)
                double tax = baseSalary * 0.18;
                employee.setDeduction(tax);
            }
            if (allowance != null) {
                employee.setAllowance(allowance);
            }
            
            // Handle image upload
            if (image != null && !image.isEmpty()) {
                String imagePath = saveEmployeeImage(image);
                if (imagePath != null) {
                    employee.setImagePath(imagePath);
                }
            }
            
            // Save employee to get auto-generated ID
            Employee savedEmployee = employeeService.saveEmployee(employee);
            
            // Add success message with employee ID
            model.addAttribute("success", "Employee created successfully! Employee ID: " + savedEmployee.getId() + 
                              " (Use this ID or email: " + savedEmployee.getEmail() + " for login)");
            
            return "redirect:/admin/dashboard?success=" + savedEmployee.getId();
        } catch (Exception e) {
            model.addAttribute("error", "Failed to create employee: " + e.getMessage());
            model.addAttribute("employees", employeeService.getAllEmployees());
            model.addAttribute("employee", new Employee());
            return "admin-dashboard";
        }
    }

    @GetMapping("/view/{id}")
    public String viewEmployee(@PathVariable Long id, 
                               @RequestParam(required = false) String updated, 
                               Model model,
                               org.springframework.security.core.Authentication authentication) {
        Employee employee = employeeService.findById(id);
        if (employee == null) {
            return "redirect:/admin/dashboard";
        }
        model.addAttribute("employee", employee);
        
        // Get current admin user
        Admin admin = getCurrentAdmin(authentication);
        if (admin != null) {
            model.addAttribute("admin", admin);
        }
        
        // Get payroll information to show net salary
        com.example.demo.model.Payroll payroll = payrollService.getOrCreatePayroll(employee);
        model.addAttribute("payroll", payroll);
        
        if ("true".equals(updated)) {
            model.addAttribute("successMessage", "Employee details updated successfully!");
        }
        return "employee-details";
    }

    @GetMapping("/delete/{id}")
    public String deleteEmployee(@PathVariable Long id) {
        employeeService.deleteEmployee(id);
        return "redirect:/admin/dashboard";
    }


    @PostMapping("/update/{id}")
    public String updateEmployee(@PathVariable Long id,
                                 @RequestParam String name,
                                 @RequestParam String email,
                                 @RequestParam(required = false) String department,
                                 @RequestParam(required = false) String password,
                                 @RequestParam(required = false) Double baseSalary,
                                 @RequestParam(required = false) Double allowance,
                                 @RequestParam(required = false) MultipartFile image,
                                 Model model) {
        try {
            Employee employee = employeeService.findById(id);
            if (employee == null) {
                return "redirect:/admin/dashboard";
            }

            // Check if email is being changed and if new email already exists
            if (!email.equalsIgnoreCase(employee.getEmail())) {
                Employee existingEmployeeByEmail = employeeService.getAllEmployees().stream()
                    .filter(e -> e.getId() != id && e.getEmail() != null && e.getEmail().equalsIgnoreCase(email))
                    .findFirst()
                    .orElse(null);
                
                if (existingEmployeeByEmail != null) {
                    model.addAttribute("error", "Employee with this email already exists");
                    model.addAttribute("employee", employee);
                    return "employee-edit";
                }
            }

            // Update employee details
            employee.setName(name);
            employee.setEmail(email);
            
            if (department != null && !department.trim().isEmpty()) {
                employee.setDepartment(department);
            } else {
                employee.setDepartment(null);
            }
            
            // Update password only if provided
            if (password != null && !password.trim().isEmpty()) {
                employee.setPassword(adminService.getPasswordEncoder().encode(password));
            }
            
            // Update salary information
            if (baseSalary != null) {
                employee.setBaseSalary(baseSalary);
                // Calculate tax as 18% of base salary (store in deduction field)
                double tax = baseSalary * 0.18;
                employee.setDeduction(tax);
            } else {
                employee.setBaseSalary(null);
                employee.setDeduction(null);
            }
            
            if (allowance != null) {
                employee.setAllowance(allowance);
            } else {
                employee.setAllowance(null);
            }
            
            // Handle image upload
            if (image != null && !image.isEmpty()) {
                // Delete old image if exists
                if (employee.getImagePath() != null) {
                    deleteEmployeeImage(employee.getImagePath());
                }
                String imagePath = saveEmployeeImage(image);
                if (imagePath != null) {
                    employee.setImagePath(imagePath);
                }
            }
            
            // Save updated employee
            employeeService.saveEmployee(employee);
            
            return "redirect:/admin/view/" + id + "?updated=true";
        } catch (Exception e) {
            Employee employee = employeeService.findById(id);
            model.addAttribute("error", "Failed to update employee: " + e.getMessage());
            model.addAttribute("employee", employee);
            return "employee-edit";
        }
    }

    // Employee Management Pages
    @GetMapping("/employees")
    public String viewEmployees(Model model, org.springframework.security.core.Authentication authentication) {
        Admin admin = getCurrentAdmin(authentication);
        if (admin != null) {
            model.addAttribute("admin", admin);
        }
        model.addAttribute("employees", employeeService.getAllEmployees());
        return "admin-employees";
    }

    @GetMapping("/add-employee-page")
    public String addEmployeePage(Model model, org.springframework.security.core.Authentication authentication) {
        Admin admin = getCurrentAdmin(authentication);
        if (admin != null) {
            model.addAttribute("admin", admin);
        }
        model.addAttribute("employee", new Employee());
        return "admin-add-employee";
    }

    // Attendance Management
    @GetMapping("/attendance/mark")
    public String markAttendancePage(Model model) {
        model.addAttribute("employees", employeeService.getAllEmployees());
        model.addAttribute("today", LocalDate.now());
        return "admin-mark-attendance";
    }

    @PostMapping("/attendance/mark")
    public String markAttendance(@RequestParam Long employeeId,
                                @RequestParam LocalDate date,
                                @RequestParam(required = false) String checkIn,
                                @RequestParam(required = false) String checkOut,
                                @RequestParam(required = false) String status,
                                @RequestParam(required = false) String remarks,
                                Model model) {
        try {
            Employee employee = employeeService.findById(employeeId);
            if (employee == null) {
                model.addAttribute("error", "Employee not found");
                model.addAttribute("employees", employeeService.getAllEmployees());
                model.addAttribute("today", LocalDate.now());
                return "admin-mark-attendance";
            }

            // Check if attendance already exists for this date
            Optional<Attendance> existingAttendance = attendanceService.getAttendanceByEmployeeAndDate(employee, date);
            if (existingAttendance.isPresent()) {
                model.addAttribute("error", "Attendance already marked for this date. Please use edit option.");
                model.addAttribute("employees", employeeService.getAllEmployees());
                model.addAttribute("today", LocalDate.now());
                return "admin-mark-attendance";
            }

            Attendance attendance = new Attendance();
            attendance.setEmployee(employee);
            attendance.setDate(date);
            
            if (checkIn != null && !checkIn.trim().isEmpty()) {
                attendance.setCheckIn(LocalTime.parse(checkIn));
            }
            if (checkOut != null && !checkOut.trim().isEmpty()) {
                attendance.setCheckOut(LocalTime.parse(checkOut));
            }
            
            if (status != null && !status.trim().isEmpty()) {
                attendance.setStatus(status);
            } else {
                attendance.setStatus("PRESENT");
            }
            
            attendance.setRemarks(remarks);

            attendanceService.saveAttendance(attendance);
            return "redirect:/admin/attendance/view?success=true";
        } catch (Exception e) {
            model.addAttribute("error", "Failed to mark attendance: " + e.getMessage());
            model.addAttribute("employees", employeeService.getAllEmployees());
            model.addAttribute("today", LocalDate.now());
            return "admin-mark-attendance";
        }
    }

    @GetMapping("/attendance/view")
    public String viewAttendance(@RequestParam(required = false) String success,
                                @RequestParam(required = false) String updated,
                                Model model) {
        model.addAttribute("attendanceList", attendanceService.getAllAttendance());
        if (success != null) {
            model.addAttribute("successMessage", "Attendance marked successfully!");
        }
        if (updated != null) {
            model.addAttribute("successMessage", "Attendance updated successfully!");
        }
        return "admin-view-attendance";
    }

    @GetMapping("/attendance/edit/{id}")
    public String editAttendancePage(@PathVariable Long id, Model model) {
        Attendance attendance = attendanceService.findById(id);
        if (attendance == null) {
            return "redirect:/admin/attendance/view";
        }
        model.addAttribute("attendance", attendance);
        model.addAttribute("employees", employeeService.getAllEmployees());
        return "admin-edit-attendance";
    }

    @PostMapping("/attendance/update/{id}")
    public String updateAttendance(@PathVariable Long id,
                                  @RequestParam LocalDate date,
                                  @RequestParam(required = false) String checkIn,
                                  @RequestParam(required = false) String checkOut,
                                  @RequestParam(required = false) String status,
                                  @RequestParam(required = false) String remarks,
                                  Model model) {
        try {
            Attendance attendance = attendanceService.findById(id);
            if (attendance == null) {
                return "redirect:/admin/attendance/view";
            }

            attendance.setDate(date);
            
            if (checkIn != null && !checkIn.trim().isEmpty()) {
                attendance.setCheckIn(LocalTime.parse(checkIn));
            } else {
                attendance.setCheckIn(null);
            }
            
            if (checkOut != null && !checkOut.trim().isEmpty()) {
                attendance.setCheckOut(LocalTime.parse(checkOut));
            } else {
                attendance.setCheckOut(null);
            }
            
            if (status != null && !status.trim().isEmpty()) {
                attendance.setStatus(status);
            }
            
            attendance.setRemarks(remarks);

            attendanceService.saveAttendance(attendance);
            return "redirect:/admin/attendance/view?updated=true";
        } catch (Exception e) {
            Attendance attendance = attendanceService.findById(id);
            model.addAttribute("error", "Failed to update attendance: " + e.getMessage());
            model.addAttribute("attendance", attendance);
            model.addAttribute("employees", employeeService.getAllEmployees());
            return "admin-edit-attendance";
        }
    }

    @GetMapping("/attendance/delete/{id}")
    public String deleteAttendance(@PathVariable Long id) {
        attendanceService.deleteAttendance(id);
        return "redirect:/admin/attendance/view";
    }

    // Wage Calculation
    @GetMapping("/wages/calculate")
    public String wageCalculationPage(@RequestParam(required = false) String month,
                                     @RequestParam(required = false) String startDate,
                                     @RequestParam(required = false) String endDate,
                                     Model model) {
        LocalDate start = null;
        LocalDate end = null;
        
        if (month != null && !month.isEmpty()) {
            // Parse month in format YYYY-MM
            YearMonth yearMonth = YearMonth.parse(month);
            start = yearMonth.atDay(1);
            end = yearMonth.atEndOfMonth();
        } else if (startDate != null && endDate != null && !startDate.isEmpty() && !endDate.isEmpty()) {
            start = LocalDate.parse(startDate);
            end = LocalDate.parse(endDate);
        } else {
            // Default to current month
            YearMonth currentMonth = YearMonth.now();
            start = currentMonth.atDay(1);
            end = currentMonth.atEndOfMonth();
        }
        
        List<Employee> employees = employeeService.getAllEmployees();
        List<Map<String, Object>> wageCalculations = attendanceService.calculateWagesForAllEmployees(start, end, employees);
        
        model.addAttribute("wageCalculations", wageCalculations);
        model.addAttribute("startDate", start);
        model.addAttribute("endDate", end);
        model.addAttribute("selectedMonth", month != null ? month : YearMonth.now().toString());
        model.addAttribute("employees", employees);
        
        return "admin-wage-calculation";
    }

    @PostMapping("/wages/calculate")
    public String calculateWages(@RequestParam(required = false) String month,
                                     @RequestParam(required = false) String startDate,
                                     @RequestParam(required = false) String endDate,
                                     @RequestParam(required = false) String applyDeductions,
                                     Model model) {
        LocalDate start = null;
        LocalDate end = null;
        
        if (month != null && !month.isEmpty()) {
            YearMonth yearMonth = YearMonth.parse(month);
            start = yearMonth.atDay(1);
            end = yearMonth.atEndOfMonth();
        } else if (startDate != null && endDate != null && !startDate.isEmpty() && !endDate.isEmpty()) {
            start = LocalDate.parse(startDate);
            end = LocalDate.parse(endDate);
        } else {
            YearMonth currentMonth = YearMonth.now();
            start = currentMonth.atDay(1);
            end = currentMonth.atEndOfMonth();
        }
        
        List<Employee> employees = employeeService.getAllEmployees();
        List<Map<String, Object>> wageCalculations = attendanceService.calculateWagesForAllEmployees(start, end, employees);
        
        // Apply deductions to Payroll if requested
        if ("true".equals(applyDeductions)) {
            for (Map<String, Object> calc : wageCalculations) {
                Employee emp = (Employee) calc.get("employee");
                Double attendanceDeduction = (Double) calc.get("totalDeduction");
                payrollService.updatePayrollWithAttendanceDeduction(emp, attendanceDeduction);
            }
            model.addAttribute("successMessage", "Deductions have been applied to employee payroll records!");
        }
        
        model.addAttribute("wageCalculations", wageCalculations);
        model.addAttribute("startDate", start);
        model.addAttribute("endDate", end);
        model.addAttribute("selectedMonth", month != null ? month : "");
        model.addAttribute("employees", employees);
        
        return "admin-wage-calculation";
    }

    // Helper methods for image upload
    private String saveEmployeeImage(MultipartFile image) {
        try {
            // Create employee-images directory if it doesn't exist
            String uploadDir = System.getProperty("user.dir") + File.separator + "employee-images";
            Path uploadPath = Paths.get(uploadDir);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            // Generate unique filename
            String originalFilename = image.getOriginalFilename();
            String extension = "";
            if (originalFilename != null && originalFilename.contains(".")) {
                extension = originalFilename.substring(originalFilename.lastIndexOf("."));
            }
            String filename = UUID.randomUUID().toString() + extension;

            // Save file
            Path filePath = uploadPath.resolve(filename);
            Files.copy(image.getInputStream(), filePath);

            return filename;
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    private void deleteEmployeeImage(String imagePath) {
        try {
            if (imagePath != null && !imagePath.isEmpty()) {
                Path filePath = Paths.get(System.getProperty("user.dir") + File.separator + "employee-images" + File.separator + imagePath);
                Files.deleteIfExists(filePath);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

}
