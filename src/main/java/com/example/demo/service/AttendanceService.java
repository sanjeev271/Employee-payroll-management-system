package com.example.demo.service;

import com.example.demo.model.Attendance;
import com.example.demo.model.Employee;
import com.example.demo.repository.AttendanceRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AttendanceService {

    @Autowired
    private AttendanceRepository attendanceRepository;

    public Attendance saveAttendance(Attendance attendance) {
        return attendanceRepository.save(attendance);
    }

    public List<Attendance> getAllAttendance() {
        return attendanceRepository.findAllByOrderByDateDesc();
    }

    public List<Attendance> getAttendanceByEmployee(Employee employee) {
        return attendanceRepository.findByEmployee(employee);
    }

    public Optional<Attendance> getAttendanceByEmployeeAndDate(Employee employee, LocalDate date) {
        return attendanceRepository.findByEmployeeAndDate(employee, date);
    }

    public List<Attendance> getAttendanceByDate(LocalDate date) {
        return attendanceRepository.findByDate(date);
    }

    public Attendance findById(Long id) {
        return attendanceRepository.findById(id).orElse(null);
    }

    public void deleteAttendance(Long id) {
        attendanceRepository.deleteById(id);
    }

    // Wage calculation methods
    public Map<String, Object> calculateWageForEmployee(Employee employee, LocalDate startDate, LocalDate endDate) {
        Map<String, Object> result = new HashMap<>();
        
        List<Attendance> attendanceRecords = attendanceRepository.findByEmployee(employee)
            .stream()
            .filter(a -> !a.getDate().isBefore(startDate) && !a.getDate().isAfter(endDate))
            .collect(Collectors.toList());
        
        int absentDays = 0;
        int halfDays = 0;
        
        for (Attendance att : attendanceRecords) {
            if ("ABSENT".equalsIgnoreCase(att.getStatus())) {
                absentDays++;
            } else if ("HALF_DAY".equalsIgnoreCase(att.getStatus())) {
                halfDays++;
            }
        }
        
        // Calculate total absence days (half day = 0.5)
        double totalAbsentDays = absentDays + (halfDays * 0.5);
        
        // Deduction rate per day
        double deductionPerDay = 5.0;
        double totalDeduction = totalAbsentDays * deductionPerDay;
        
        // Get base salary
        Double baseSalary = employee.getBaseSalary() != null ? employee.getBaseSalary() : 0.0;
        
        // Calculate final wage
        double finalWage = baseSalary - totalDeduction;
        if (finalWage < 0) {
            finalWage = 0;
        }
        
        result.put("employee", employee);
        result.put("baseSalary", baseSalary);
        result.put("absentDays", absentDays);
        result.put("halfDays", halfDays);
        result.put("totalAbsentDays", totalAbsentDays);
        result.put("deductionPerDay", deductionPerDay);
        result.put("totalDeduction", totalDeduction);
        result.put("finalWage", finalWage);
        result.put("startDate", startDate);
        result.put("endDate", endDate);
        result.put("totalDays", attendanceRecords.size());
        
        return result;
    }

    public List<Map<String, Object>> calculateWagesForAllEmployees(LocalDate startDate, LocalDate endDate, List<Employee> employees) {
        return employees.stream()
            .map(emp -> calculateWageForEmployee(emp, startDate, endDate))
            .collect(Collectors.toList());
    }
}

