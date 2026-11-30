# 구현 계획: NFR-03 인증 기반

설계: `docs/design/NFR-03.md` (2026-11-26 승인, 열린 질문 1~5 제안대로).
브랜치: `feature/fr-07-my-enrollments`. 단위마다 `implementer`로 구현하고 `reviewer`로 검토한다.
기본 패키지 `com.example.eduhub` (아래 경로는 그 아래 기준). 테스트 경로는 `backend/src/test/java/com/example/eduhub/...`.

> 주의: T2에서 Spring Security 의존성이 들어가면, T3·T4가 끝날 때까지 기존 `@WebMvcTest` 테스트는 401로 실패한다. 그래서 T2·T3의 완료 확인은 해당 단위 테스트만 돌린다. **T4부터는 전체 테스트가 통과해야 한다.**

## T1. employee 테이블과 엔티티 (schema·domain)
- 새 파일
  - `db/migration/V3__create_employee.sql`: 설계 4절 SQL 그대로 (`employee`, CHECK role, `ux_employee_employee_no`)
  - `employee/domain/Employee.java`: 필드 id, employeeNo, name, department, passwordHash, role(`Role` enum: EMPLOYEE, ADMIN, `@Enumerated(STRING)`). setter 없음. 생성자 `Employee(employeeNo, name, department, passwordHash, role)`, `hasPassword()`
  - `employee/domain/EmployeeRepository.java`: `Optional<Employee> findByEmployeeNo(String)`
  - `employee/package-info.java`: 도메인 설명 한 줄
- 먼저 쓸 테스트: `employee/domain/EmployeeRepositoryTest` (`@DataJpaTest` + `replace = NONE` + `@ActiveProfiles("test")`)
  - 저장 후 `findByEmployeeNo`로 찾는다
  - 같은 사번 두 번 저장 → `DataIntegrityViolationException` (유니크 인덱스)
- 완료 확인: `cd backend && ./gradlew test --tests "*EmployeeRepositoryTest"` (기존 테스트도 전부 통과)
- 의존: 없음

## T2. 의존성과 JWT 설정 (build·config)
- 바꿀 파일
  - `backend/build.gradle.kts`: `spring-boot-starter-security`, `spring-boot-starter-oauth2-resource-server`, 테스트 `spring-security-test` 추가
  - `application.yml`: `eduhub.jwt.secret: ${EDUHUB_JWT_SECRET}`, `eduhub.jwt.ttl-minutes: 60` (값을 쓰지 않는다)
  - `application-test.yml`: `eduhub.jwt.secret: test-only-…`(32바이트 이상, 테스트 전용임을 주석으로)
- 새 파일: `auth/config/JwtConfig.java`: 비밀키 32바이트 미만이면 `IllegalStateException`(메시지에 `EDUHUB_JWT_SECRET`), `JwtEncoder`(Nimbus, HS256)·`JwtDecoder`(HS256 고정) 빈
- 먼저 쓸 테스트: `auth/config/JwtConfigTest` (스프링 없이 단위 테스트)
  - 31바이트 비밀키 → 생성자에서 예외
  - 인코더로 만든 토큰을 디코더가 읽고 sub·role이 같다
  - 다른 비밀키로 서명한 토큰은 디코더가 거부(`JwtException`)
- 완료 확인: `./gradlew test --tests "*JwtConfigTest" --tests "*EmployeeRepositoryTest"`
- 의존: 없음 (T1과 독립)

## T3. 보안 필터 체인과 401·403 응답 (config)
- 새 파일
  - `auth/config/SecurityConfig.java`: 설계 3절의 권한 규칙을 순서대로. CSRF·httpBasic·formLogin 끔, STATELESS, `oauth2ResourceServer().jwt()`에 role 클레임 → `ROLE_` 변환. `PasswordEncoder`(BCrypt) 빈
  - `auth/config/RestAuthErrorHandlers.java`: `AuthenticationEntryPoint`(401 `ErrorResponse("UNAUTHENTICATED", …)`), `AccessDeniedHandler`(403 `ErrorResponse("FORBIDDEN", …)`). JSON은 `ObjectMapper`로
  - `auth/config/OpenApiConfig.java`: springdoc에 `bearerAuth`(HTTP bearer, JWT) 보안 스키마 등록
- 테스트 도우미(새 파일): `TestAuth.java` (`src/test/.../eduhub/TestAuth.java`): `as(Long employeeId, String role)` = `jwt().jwt(sub, role).authorities(ROLE_role)`
- 완료 확인: `./gradlew compileJava compileTestJava` (규칙 동작은 T4·T8·T9 테스트로 확인)
- 의존: T2

## T4. 기존 과정·헬스 컨트롤러 테스트를 보안에 맞춤 (api 테스트)
- 바꿀 파일: `course/api/CourseControllerTest`, `course/api/CourseAdminControllerTest`, `common/health/HealthControllerTest`
  - `@Import({SecurityConfig.class, RestAuthErrorHandlers.class, JwtConfig.class})` 추가
  - 관리자 API 호출에 `.with(TestAuth.as(1L, "ADMIN"))`
  - 추가 시나리오 (CourseAdminControllerTest): 과정 등록을 토큰 없이 → 401 `UNAUTHENTICATED`, 사원 → 403 `FORBIDDEN`, 관리자 → 201. 회차 추가·종료·수정을 사원이 → 403
  - 추가 시나리오 (CourseControllerTest): 토큰 없이 목록·상세 조회 → 200
- 완료 확인: `./gradlew test --tests "*CourseControllerTest" --tests "*CourseAdminControllerTest" --tests "*HealthControllerTest"`
- 의존: T3

## T5. 로그인과 현재 사용자 (application)
- 새 파일
  - `auth/CurrentUser.java`: record(employeeId, name, role), `static from(Jwt)`(sub → Long), `isAdmin()`
  - `auth/application/AuthService.java`: `@Transactional(readOnly = true) LoginResult login(employeeNo, password)`. 사번 없음·비밀번호 없음·불일치는 모두 `InvalidCredentialsException`. 토큰 클레임 iss=eduhub, sub=사원 ID, name, role, iat·exp는 **주입받은 `Clock`** 기준, 만료 `eduhub.jwt.ttl-minutes`
  - `auth/application/InvalidCredentialsException.java`: `BusinessException`(401, `INVALID_CREDENTIALS`, "사번 또는 비밀번호가 올바르지 않습니다")
- 먼저 쓸 테스트: `auth/application/AuthServiceTest` (Mockito, 고정 Clock)
  - 맞는 비밀번호 → 토큰과 만료 초(3600), 토큰의 sub·role·exp가 기대값
  - 없는 사번 / 틀린 비밀번호 / passwordHash 없음 → 같은 예외, 같은 메시지
  - `CurrentUser.from`이 sub·name·role을 꺼낸다
- 완료 확인: `./gradlew test --tests "*AuthServiceTest"`
- 의존: T1, T2

## T6. 로그인·내 정보 API (api)
- 새 파일
  - `auth/api/AuthController.java`: `POST /api/v1/auth/login`(`@Valid LoginRequest`) → `LoginResponse`, `GET /api/v1/me`(`@AuthenticationPrincipal Jwt`) → `CurrentUserResponse`. `@Tag`, `@Operation`, 오류 `@ApiResponse`(400·401). `/me`에 `@SecurityRequirement(name = "bearerAuth")`
  - `auth/api/dto/LoginRequest.java`, `LoginResponse.java`, `CurrentUserResponse.java` (record)
- 먼저 쓸 테스트: `auth/api/AuthControllerTest` (`@SpringBootTest` + `@AutoConfigureMockMvc` + `@ActiveProfiles("test")` + `@Transactional`, 실제 eduhub_test)
  - 저장한 사원으로 로그인 → 200, `$.user.role` → 그 토큰으로 `/api/v1/me` 200
  - 비밀번호 틀림·없는 사번 → 401 `INVALID_CREDENTIALS`, 메시지 같음
  - 빈 사번 → 400 `VALIDATION_FAILED`
  - 토큰 없음·위조 토큰 → 401 `UNAUTHENTICATED`
- 완료 확인: `./gradlew test --tests "*AuthControllerTest"`
- 의존: T3, T5

## T7. 남의 신청은 404 (enrollment application)
- 바꿀 파일
  - `enrollment/application/EnrollmentService.java`: `findOwned`에서 본인이 아니면 `EnrollmentNotFoundException`
  - `enrollment/domain/EnrollmentAccessDeniedException.java`: 삭제 (다른 참조가 없음을 확인)
  - `enrollment/application/EnrollmentServiceTest.java`: 남의 신청 조회·취소 → `EnrollmentNotFoundException`
- 완료 확인: `./gradlew test --tests "*EnrollmentServiceTest"`
- 의존: 없음 (T1~T6과 독립)

## T8. 신청 API를 토큰 사용자로 (enrollment api)
- 바꿀 파일
  - `enrollment/api/EnrollmentController.java`: `EMPLOYEE_HEADER`와 `@RequestHeader` 삭제 → `@AuthenticationPrincipal Jwt jwt`, `CurrentUser.from(jwt).employeeId()`. 클래스 주석의 "인증 도입 전 임시" 문구 정리. 401 `@ApiResponse` 유지, 403 대신 404 설명, `@SecurityRequirement(name = "bearerAuth")`
  - `common/error/GlobalExceptionHandler.java`: `MissingRequestHeaderException` 처리 삭제
  - `enrollment/api/EnrollmentControllerTest.java`: 헤더 대신 `.with(TestAuth.as(1L, "EMPLOYEE"))`, `@Import`(T4와 같음). 토큰 없음 → 401 `UNAUTHENTICATED`. 남의 신청 취소 → 404 `ENROLLMENT_NOT_FOUND`
- 완료 확인: `./gradlew test --tests "*EnrollmentControllerTest"`
- 의존: T3, T5, T7

## T9. 개발용 계정과 보안 통합 테스트 (config·통합 테스트)
- 새 파일
  - `auth/config/DevDataLoader.java`: `@Profile("dev")` `CommandLineRunner`. `employee`가 비어 있을 때만 E1001 김사원·E1002 이사원(EMPLOYEE), A0001 박관리(ADMIN) 생성. 비밀번호는 `@Value("${EDUHUB_DEV_PASSWORD:}")`. 비어 있으면 만들지 않고 경고 로그
  - `enrollment/EnrollmentSecurityTest.java` (`src/test`, `@SpringBootTest` + MockMvc, 실제 eduhub_test, `@Transactional`)
    - 토큰 없이 신청 → 401
    - 신청자 = 토큰의 sub (요청에 `X-Employee-Id: 999`를 넣어도 무시)
    - 남의 신청 조회·취소 → 404, 본인 취소 → 200
    - 정원 2 회차(대기 한도 1, D-02): 세 번째 신청은 WAITING(순번 1), 첫 신청 취소 후 세 번째가 CONFIRMED (회귀). 정원 1이면 대기 한도가 0이라 대기 흐름을 확인할 수 없다
- 완료 확인: **`cd backend && ./gradlew spotlessApply test` 전체 통과**
- 의존: T6, T8

## 마무리 (개발자와 함께)
- 개발자가 `.env`에 `EDUHUB_JWT_SECRET`(32바이트 이상), `EDUHUB_DEV_PASSWORD`를 넣고, `.env.example`에 두 변수 이름을 추가한다 (Claude는 `.env*`를 읽지 않는다)
- dev 프로필로 실행해 직접 확인: 로그인 → 토큰, 토큰 없이 `/api/v1/me` 401, 사원 토큰으로 과정 등록 403, 관리자 토큰으로 201
- 모든 단위가 끝나면 `critical-reviewer`에게 설계 스펙, 전체 diff, 1차 리뷰 결과를 넘긴다
- 프론트 API 클라이언트 재생성(`npm run generate:api`)은 Step 13에서 한다
