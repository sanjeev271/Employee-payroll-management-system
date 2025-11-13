package com.example.demo.security;

import com.example.demo.model.Admin;
import com.example.demo.model.Employee;
import com.example.demo.repository.AdminRepository;
import com.example.demo.repository.EmployeeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    @Autowired
    private AdminRepository adminRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Override
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        // Try to find admin first (admin always uses email)
        Optional<Admin> adminOpt = adminRepository.findByEmail(identifier);
        if (adminOpt.isPresent()) {
            Admin admin = adminOpt.get();
            return new CustomUserDetails(
                admin.getEmail(),
                admin.getPassword(),
                admin.getRole(),
                true
            );
        }

        // For employee: try to find by ID first (if identifier is numeric)
        Employee employee = null;
        try {
            Long employeeId = Long.parseLong(identifier);
            Optional<Employee> employeeOpt = employeeRepository.findById(employeeId);
            if (employeeOpt.isPresent()) {
                employee = employeeOpt.get();
            }
        } catch (NumberFormatException e) {
            // Not a number, continue to email lookup
        }

        // If not found by ID, try to find by email
        if (employee == null) {
            employee = employeeRepository.findByEmail(identifier);
        }

        if (employee != null) {
            // Employee must have a password set
            if (employee.getPassword() == null || employee.getPassword().isEmpty()) {
                throw new UsernameNotFoundException("Employee account not properly set up");
            }
            return new CustomUserDetails(
                employee.getEmail(),
                employee.getPassword(),
                employee.getRole(),
                true
            );
        }

        throw new UsernameNotFoundException("User not found: " + identifier);
    }
}

