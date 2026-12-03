package com.example.eduhub.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** 알림 기록 (FR-09). 같은 신청의 같은 종류 알림은 한 번만 저장된다. */
@Entity
@Table(name = "notification")
public class Notification {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "employee_id", nullable = false)
  private Long employeeId;

  @Column(name = "enrollment_id", nullable = false)
  private Long enrollmentId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private NotificationType type;

  @Column(nullable = false, length = 200)
  private String message;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected Notification() {}

  private Notification(
      Long employeeId,
      Long enrollmentId,
      NotificationType type,
      String message,
      Instant createdAt) {
    this.employeeId = employeeId;
    this.enrollmentId = enrollmentId;
    this.type = type;
    this.message = message;
    this.createdAt = createdAt;
  }

  public static Notification of(
      Long employeeId,
      Long enrollmentId,
      NotificationType type,
      String message,
      Instant createdAt) {
    return new Notification(employeeId, enrollmentId, type, message, createdAt);
  }

  public Long getId() {
    return id;
  }

  public Long getEmployeeId() {
    return employeeId;
  }

  public Long getEnrollmentId() {
    return enrollmentId;
  }

  public NotificationType getType() {
    return type;
  }

  public String getMessage() {
    return message;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
