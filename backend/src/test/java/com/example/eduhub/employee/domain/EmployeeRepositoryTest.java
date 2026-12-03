package com.example.eduhub.employee.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.eduhub.employee.domain.Employee.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

/** 실제 PostgreSQL(.env의 TEST_DB_*)에서 사번 조회와 유니크 인덱스를 확인한다. 각 테스트는 끝나면 롤백된다. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class EmployeeRepositoryTest {

  @Autowired private EmployeeRepository employeeRepository;

  @Test
  @DisplayName("NFR-03: 저장한 사원을 사번으로 찾는다")
  void findByEmployeeNo() {
    employeeRepository.saveAndFlush(new Employee("E1001", "김사원", "개발팀", "hash", Role.EMPLOYEE));

    Employee found = employeeRepository.findByEmployeeNo("E1001").orElseThrow();

    assertThat(found.getId()).isNotNull();
    assertThat(found.getName()).isEqualTo("김사원");
    assertThat(found.getRole()).isEqualTo(Role.EMPLOYEE);
    assertThat(found.hasPassword()).isTrue();
    assertThat(employeeRepository.findByEmployeeNo("NONE")).isEmpty();
  }

  @Test
  @DisplayName("NFR-03: 비밀번호 해시가 없는 사원은 hasPassword가 false다")
  void hasPassword_false() {
    Employee saved =
        employeeRepository.saveAndFlush(new Employee("E1002", "이사원", null, null, Role.ADMIN));

    assertThat(saved.hasPassword()).isFalse();
  }

  @Test
  @DisplayName("NFR-03: 같은 사번을 두 번 저장하면 유니크 인덱스가 막는다")
  void duplicateEmployeeNo_rejectedByIndex() {
    employeeRepository.saveAndFlush(new Employee("E1001", "김사원", null, "hash", Role.EMPLOYEE));

    assertThatThrownBy(
            () ->
                employeeRepository.saveAndFlush(
                    new Employee("E1001", "다른사람", null, "hash", Role.EMPLOYEE)))
        .isInstanceOf(DataIntegrityViolationException.class);
  }
}
