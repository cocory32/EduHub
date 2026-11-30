package com.example.eduhub.auth.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.eduhub.employee.domain.Employee;
import com.example.eduhub.employee.domain.EmployeeRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class DevDataLoaderTest {

  private final EmployeeRepository repository = mock(EmployeeRepository.class);
  private final PasswordEncoder encoder = mock(PasswordEncoder.class);

  @Test
  @DisplayName("비밀번호가 비어 있으면 아무것도 만들지 않는다")
  void blankPassword_savesNothing() {
    new DevDataLoader(repository, encoder, " ").run();
    verify(repository, never()).save(any());
  }

  @Test
  @DisplayName("사원이 없고 비밀번호가 있으면 3명을 만든다")
  void emptyTable_savesThree() {
    when(repository.count()).thenReturn(0L);
    when(encoder.encode("pw")).thenReturn("hash");
    new DevDataLoader(repository, encoder, "pw").run();
    verify(repository, times(3)).save(any(Employee.class));
  }

  @Test
  @DisplayName("사원이 이미 있으면 만들지 않는다")
  void nonEmptyTable_savesNothing() {
    when(repository.count()).thenReturn(1L);
    new DevDataLoader(repository, encoder, "pw").run();
    verify(repository, never()).save(any());
  }
}
