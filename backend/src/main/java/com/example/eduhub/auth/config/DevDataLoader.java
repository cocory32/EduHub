package com.example.eduhub.auth.config;

import com.example.eduhub.employee.domain.Employee;
import com.example.eduhub.employee.domain.EmployeeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** dev 프로필에서 사원이 없을 때 개발용 계정을 만든다. 비밀번호는 환경 변수로만 받는다. */
@Component
@Profile("dev")
public class DevDataLoader implements CommandLineRunner {

  private static final Logger log = LoggerFactory.getLogger(DevDataLoader.class);

  private final EmployeeRepository employeeRepository;
  private final PasswordEncoder passwordEncoder;
  private final String devPassword;

  public DevDataLoader(
      EmployeeRepository employeeRepository,
      PasswordEncoder passwordEncoder,
      @Value("${EDUHUB_DEV_PASSWORD:}") String devPassword) {
    this.employeeRepository = employeeRepository;
    this.passwordEncoder = passwordEncoder;
    this.devPassword = devPassword;
  }

  @Override
  @Transactional
  public void run(String... args) {
    if (employeeRepository.count() > 0) {
      return;
    }
    if (devPassword == null || devPassword.isBlank()) {
      log.warn("개발용 계정을 만들지 않았다. 환경 변수 EDUHUB_DEV_PASSWORD를 설정한 뒤 다시 실행한다.");
      return;
    }
    String hash = passwordEncoder.encode(devPassword);
    employeeRepository.save(new Employee("E1001", "김사원", "개발1팀", hash, Employee.Role.EMPLOYEE));
    employeeRepository.save(new Employee("E1002", "이사원", "개발2팀", hash, Employee.Role.EMPLOYEE));
    employeeRepository.save(new Employee("A0001", "박관리", "인사팀", hash, Employee.Role.ADMIN));
    log.info("개발용 계정 3개를 만들었다.");
  }
}
