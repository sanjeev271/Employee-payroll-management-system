package com.example.demo.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;

@Entity
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String email;
    private String password;
    private String department;
    private String role = "ROLE_EMPLOYEE";

    private Double baseSalary;
    public Employee(Long id, String name, String email, String department, String role, Double baseSalary,
			Double allowance, Double deduction, Payroll payroll) {
		super();
		this.id = id;
		this.name = name;
		this.email = email;
		this.department = department;
		this.role = role;
		this.baseSalary = baseSalary;
		this.allowance = allowance;
		this.deduction = deduction;
		this.payroll = payroll;
	}

	public String getRole() {
		return role;
	}

	public void setRole(String role) {
		this.role = role;
	}
    private Double allowance;
    private Double deduction;
    private String imagePath;

    @OneToOne(mappedBy = "employee", cascade = CascadeType.ALL)
    private Payroll payroll;

    public Employee() {}

    public Employee(Long id, String name, String email, String department, Double baseSalary, Double allowance, Double deduction) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.department = department;
        this.baseSalary = baseSalary;
        this.allowance = allowance;
        this.deduction = deduction;
    }

    // Getters and setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public Double getBaseSalary() { return baseSalary; }
    public void setBaseSalary(Double baseSalary) { this.baseSalary = baseSalary; }
    public Double getAllowance() { return allowance; }
    public void setAllowance(Double allowance) { this.allowance = allowance; }
    public Double getDeduction() { return deduction; }
    public void setDeduction(Double deduction) { this.deduction = deduction; }
    public Payroll getPayroll() { return payroll; }
    public void setPayroll(Payroll payroll) { this.payroll = payroll; }
    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }
}