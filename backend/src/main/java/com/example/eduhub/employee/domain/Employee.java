package com.example.eduhub.employee.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** 사원. 비밀번호는 해시로만 저장하며, 해시가 없는 사원은 로그인할 수 없다. */
@Entity
@Table(name = "employee")
public class Employee {

  /** 사원 역할. 관리자(ADMIN)만 과정을 등록·수정한다. */
  public enum Role {
    EMPLOYEE,
    ADMIN
  }

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "employee_no", nullable = false, length = 20)
  private String employeeNo;

  @Column(nullable = false, length = 50)
  private String name;

  @Column(length = 50)
  private String department;

  @Column(name = "password_hash", length = 100)
  private String passwordHash;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private Role role;

  protected Employee() {}

  public Employee(
      String employeeNo, String name, String department, String passwordHash, Role role) {
    this.employeeNo = employeeNo;
    this.name = name;
    this.department = department;
    this.passwordHash = passwordHash;
    this.role = role;
  }

  public boolean hasPassword() {
    return passwordHash != null && !passwordHash.isBlank();
  }

  public Long getId() {
    return id;
  }

  public String getEmployeeNo() {
    return employeeNo;
  }

  public String getName() {
    return name;
  }

  public String getDepartment() {
    return department;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public Role getRole() {
    return role;
  }
}
