package com.example.demo.service;

import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.example.demo.model.Employee;
import com.example.demo.model.Payroll;
import com.example.demo.model.Attendance;
import com.example.demo.repository.PayrollRepository;
import com.example.demo.repository.AttendanceRepository;
import com.example.demo.util.QrCodeGenerator;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.time.YearMonth;
import java.util.List;

@Service
public class PayrollService {

    @Autowired
    private PayrollRepository payrollRepository;

    @Autowired
    private AttendanceRepository attendanceRepository;

    public Payroll generatePayroll(Employee employee) throws Exception {
        // Look for existing payroll for this employee
        Optional<Payroll> optionalPayroll = payrollRepository.findByEmployeeId(employee.getId());
        Payroll payroll = optionalPayroll.orElse(new Payroll());
        payroll.setEmployee(employee);

        Double baseSalary = employee.getBaseSalary() != null ? employee.getBaseSalary() : 0.0;
        Double allowance = employee.getAllowance() != null ? employee.getAllowance() : 0.0;
        Double employeeDeduction = employee.getDeduction() != null ? employee.getDeduction() : 0.0;
        
        // Calculate attendance-based deductions for current month
        YearMonth currentMonth = YearMonth.now();
        LocalDate start = currentMonth.atDay(1);
        LocalDate end = currentMonth.atEndOfMonth();
        
        List<Attendance> attendanceRecords = attendanceRepository.findByEmployee(employee)
            .stream()
            .filter(a -> !a.getDate().isBefore(start) && !a.getDate().isAfter(end))
            .collect(java.util.stream.Collectors.toList());
        
        int absentDays = 0;
        int halfDays = 0;
        for (Attendance att : attendanceRecords) {
            if ("ABSENT".equalsIgnoreCase(att.getStatus())) {
                absentDays++;
            } else if ("HALF_DAY".equalsIgnoreCase(att.getStatus())) {
                halfDays++;
            }
        }
        
        double totalAbsentDays = absentDays + (halfDays * 0.5);
        double attendanceDeduction = totalAbsentDays * 5.0;
        
        // Total deductions = employee deductions + attendance deductions
        Double totalDeductions = employeeDeduction + attendanceDeduction;

        payroll.setBasicSalary(baseSalary);
        payroll.setAllowances(allowance);
        payroll.setDeductions(totalDeductions);
        payroll.setNetSalary((baseSalary + allowance) - totalDeductions);
        payroll.setPayDate(LocalDate.now());

        // Create JSON data with payroll information for QR code
        String qrData = createPayrollJsonData(employee, payroll);
        
        // Use project-relative path for QR codes
        String qrPath = System.getProperty("user.dir") + File.separator + "qrcodes" + File.separator + employee.getId() + ".png";

        QrCodeGenerator.generateQRCode(qrData, qrPath);
        payroll.setQrCodePath(qrPath);

        return payrollRepository.save(payroll);
    }

    private String createPayrollJsonData(Employee employee, Payroll payroll) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            ObjectNode jsonData = mapper.createObjectNode();
            
            // Employee information
            jsonData.put("employeeId", employee.getId());
            jsonData.put("employeeName", employee.getName() != null ? employee.getName() : "");
            jsonData.put("employeeEmail", employee.getEmail() != null ? employee.getEmail() : "");
            jsonData.put("department", employee.getDepartment() != null ? employee.getDepartment() : "");
            
            // Payroll information
            jsonData.put("basicSalary", payroll.getBasicSalary() != null ? payroll.getBasicSalary() : 0.0);
            jsonData.put("allowances", payroll.getAllowances() != null ? payroll.getAllowances() : 0.0);
            jsonData.put("deductions", payroll.getDeductions() != null ? payroll.getDeductions() : 0.0);
            jsonData.put("netSalary", payroll.getNetSalary() != null ? payroll.getNetSalary() : 0.0);
            jsonData.put("payDate", payroll.getPayDate() != null ? 
                        payroll.getPayDate().format(DateTimeFormatter.ISO_LOCAL_DATE) : "");
            
            // Also include URL for web access
            jsonData.put("url", "http://localhost:8080/employee-payroll/qr-salary/" + employee.getId());
            
            return mapper.writeValueAsString(jsonData);
        } catch (Exception e) {
            // Fallback to simple text format if JSON creation fails
            return "Employee: " + employee.getName() + "\n" +
                   "Basic Salary: $" + payroll.getBasicSalary() + "\n" +
                   "Allowances: $" + payroll.getAllowances() + "\n" +
                   "Deductions: $" + payroll.getDeductions() + "\n" +
                   "Net Salary: $" + payroll.getNetSalary() + "\n" +
                   "Pay Date: " + payroll.getPayDate();
        }
    }

    public Payroll updatePayrollWithAttendanceDeduction(Employee employee, Double attendanceDeduction) {
        Optional<Payroll> optionalPayroll = payrollRepository.findByEmployeeId(employee.getId());
        Payroll payroll = optionalPayroll.orElse(new Payroll());
        payroll.setEmployee(employee);

        Double baseSalary = employee.getBaseSalary() != null ? employee.getBaseSalary() : 0.0;
        Double allowance = employee.getAllowance() != null ? employee.getAllowance() : 0.0;
        Double employeeDeduction = employee.getDeduction() != null ? employee.getDeduction() : 0.0;
        
        // Total deductions = employee deductions + attendance deductions
        Double totalDeductions = employeeDeduction + (attendanceDeduction != null ? attendanceDeduction : 0.0);

        payroll.setBasicSalary(baseSalary);
        payroll.setAllowances(allowance);
        payroll.setDeductions(totalDeductions);
        payroll.setNetSalary((baseSalary + allowance) - totalDeductions);
        payroll.setPayDate(LocalDate.now());

        return payrollRepository.save(payroll);
    }

    public Payroll getOrCreatePayroll(Employee employee) {
        Optional<Payroll> optionalPayroll = payrollRepository.findByEmployeeId(employee.getId());
        if (optionalPayroll.isPresent()) {
            return optionalPayroll.get();
        }
        // If no payroll exists, create a basic one
        try {
            return generatePayroll(employee);
        } catch (Exception e) {
            Payroll payroll = new Payroll();
            payroll.setEmployee(employee);
            Double baseSalary = employee.getBaseSalary() != null ? employee.getBaseSalary() : 0.0;
            Double allowance = employee.getAllowance() != null ? employee.getAllowance() : 0.0;
            Double deduction = employee.getDeduction() != null ? employee.getDeduction() : 0.0;
            payroll.setBasicSalary(baseSalary);
            payroll.setAllowances(allowance);
            payroll.setDeductions(deduction);
            payroll.setNetSalary((baseSalary + allowance) - deduction);
            payroll.setPayDate(LocalDate.now());
            return payrollRepository.save(payroll);
        }
    }
}
