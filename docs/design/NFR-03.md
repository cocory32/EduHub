# 설계 스펙: NFR-03 인증 기반 (JWT 로그인, 토큰으로 사용자 확인)

교육 5회차 Step 9-1. FR-07(내 신청 내역)과 FR-08(관리자 명단·수료)의 전제 작업이다.
기준 브랜치: `feature/fr-07-my-enrollments` (FR-04~06 + 품질 훅 반영).

## 1. 배경과 목표
- 지금은 신청·조회·취소 API가 `X-Employee-Id` 헤더를 그대로 믿는다. 누구나 남의 사번을 넣을 수 있다.
- 과정 등록·수정·회차 추가·종료(FR-03, `CourseAdminController`)는 아무나 호출할 수 있다.
- 목표 (NFR-03): 로그인한 사용자만 신청할 수 있고, 본인 신청만 조회·취소할 수 있으며, 관리자 API는 관리자만 쓴다. 사용자는 **토큰에서만** 꺼낸다.

## 2. 사람이 정할 결정 (교재 제안을 이 프로젝트에 맞춤)
| 결정 | 제안 | 이유 |
|---|---|---|
| 인증 방식 | JWT Bearer, 세션 없음(STATELESS) | 6회차 여러 앱이 같은 API를 부른다 |
| 로그인 | 교육용 개발 로그인: 사번 + 비밀번호(BCrypt) | 실제로는 사내 SSO. 토큰 이후 구조는 같다 |
| 서명 | HS256, 비밀키는 환경 변수 `EDUHUB_JWT_SECRET`(32바이트 이상), 만료 60분 | 비밀은 저장소에 두지 않는다 |
| 검증 구현 | Spring Security 리소스 서버(`oauth2ResourceServer().jwt()`). 직접 만든 토큰 필터 금지 | 서명·만료 검사 누락 방지 |
| 사용자 꺼내기 | `CurrentUser.from(Jwt)` 한 곳 | 요청 값(헤더·본문)의 사번을 믿지 않는다 |

## 3. API
경로는 팀 규칙(`backend/CLAUDE.md`)대로 `/api/v1/...`을 쓴다. 교재 예시의 `/api/auth/login`, `/api/me`와 다르다.

| 메서드·경로 | 권한 | 요청 | 응답 | 오류 |
|---|---|---|---|---|
| `POST /api/v1/auth/login` | 공개 | `LoginRequest(employeeNo @NotBlank, password @NotBlank)` | 200 `LoginResponse(accessToken, expiresIn, user: CurrentUserResponse)` | 400 `VALIDATION_FAILED`, 401 `INVALID_CREDENTIALS` (사번 없음·비밀번호 틀림 구분 없이 같은 메시지) |
| `GET /api/v1/me` | 로그인 | - | 200 `CurrentUserResponse(employeeId, name, role)` | 401 `UNAUTHENTICATED` |

### 권한 규칙 (SecurityFilterChain, 위에서부터)
| 대상 | 권한 |
|---|---|
| `POST /api/v1/auth/login` | 공개 |
| `GET /api/v1/courses/**` | 공개 (FR-01·02 둘러보기) |
| `/v3/api-docs/**`, `/swagger-ui/**`, `/swagger-ui.html`, `/api/health` | 공개 |
| `/api/v1/courses/**` (GET 외: FR-03 등록·수정·회차 추가·종료) | `ADMIN` |
| `/api/v1/admin/**` (FR-08에서 추가) | `ADMIN` |
| 그 밖 (신청·조회·취소, `/api/v1/me`, FR-07) | 로그인 |

- CSRF 끔(쿠키가 아니라 헤더 토큰), 세션 STATELESS, httpBasic·formLogin 끔.
- **401·403도 `ErrorResponse(code, message)` 형식으로** 응답한다. 기본 동작은 본문이 비어 있으므로 `AuthenticationEntryPoint`(401 `UNAUTHENTICATED`)와 `AccessDeniedHandler`(403 `FORBIDDEN`)를 둔다. API 계약(NFR-04)을 유지하기 위해서다.
- OpenAPI에 Bearer 보안 스키마를 등록해 Swagger UI에서 토큰을 넣고 호출할 수 있게 한다 (NFR-04).

### 기존 API 변경
| API | 변경 |
|---|---|
| `POST /api/v1/sessions/{id}/enrollments`, `GET /api/v1/enrollments/{id}`, `POST /api/v1/enrollments/{id}/cancel` | `@RequestHeader("X-Employee-Id")` 삭제 → `@AuthenticationPrincipal Jwt`에서 `CurrentUser.from(jwt).employeeId()` |
| `CourseAdminController`의 쓰기 API | 코드 변경 없음. 권한 규칙으로 `ADMIN`만 |
| `GlobalExceptionHandler` | `MissingRequestHeaderException` 처리(헤더 없으면 401) 삭제. 인증 실패는 Security가 처리 |
| 남의 신청 조회·취소 | 지금 403 `ENROLLMENT_ACCESS_DENIED` → **404 `ENROLLMENT_NOT_FOUND`로 변경 제안** (열린 질문 1) |

## 4. 엔티티·스키마 변경
교재는 `employee` 테이블이 이미 있다고 가정하지만, 이 프로젝트에는 없다. 새로 만든다.

```sql
-- V3__create_employee.sql
CREATE TABLE employee (
    id            BIGSERIAL PRIMARY KEY,
    employee_no   VARCHAR(20)  NOT NULL,
    name          VARCHAR(50)  NOT NULL,
    department    VARCHAR(50),
    password_hash VARCHAR(100),
    role          VARCHAR(20)  NOT NULL DEFAULT 'EMPLOYEE' CHECK (role IN ('EMPLOYEE', 'ADMIN'))
);
CREATE UNIQUE INDEX ux_employee_employee_no ON employee (employee_no);
```

- 새 도메인 패키지 `employee`: `employee/domain/Employee`(setter 없음, `Role` enum), `EmployeeRepository.findByEmployeeNo`.
- 새 패키지 `auth`: `auth/api/AuthController`, `auth/api/dto/*`, `auth/application/AuthService`(로그인 판정, 토큰 발급), `auth/config/SecurityConfig`·`JwtConfig`, `auth/CurrentUser`.
  - 교재 예시는 `AuthController`가 Repository를 직접 부르지만, 팀 규칙에 따라 `AuthService`를 거친다.
- 의존 방향: `auth → employee`, `enrollment → auth`(CurrentUser만). `common`은 아무 도메인도 참조하지 않는다.
- `enrollment.employee_id → employee.id` 외래 키는 이번에 추가하지 않는다 (열린 질문 2).
- 설정: `application.yml`에 `eduhub.jwt.secret: ${EDUHUB_JWT_SECRET}`, `eduhub.jwt.ttl-minutes: 60`. 값은 환경 변수(.env)로만. `.env.example`에 `EDUHUB_JWT_SECRET=` 이름만 추가 (개발자가 직접).
- 의존성: `spring-boot-starter-security`, `spring-boot-starter-oauth2-resource-server`, 테스트용 `spring-security-test`.
- 토큰 발급 시각은 주입받은 `Clock`으로 계산한다 (팀 규칙).

## 5. 트랜잭션과 동시성
- 로그인과 토큰 검증은 수량을 바꾸지 않는다. 락이 필요 없다. `AuthService.login`은 `@Transactional(readOnly = true)`.
- 사번 중복은 `ux_employee_employee_no` 유니크 인덱스로 막는다.
- 신청·취소의 회차 비관적 락과 부분 유니크 인덱스(NFR-01)는 그대로다. 사용자 ID를 꺼내는 곳만 바뀐다.

## 6. 테스트 시나리오
| 구분 | 시나리오 | 기대 |
|---|---|---|
| 정상 | 맞는 사번·비밀번호로 로그인 → 토큰으로 `GET /api/v1/me` | 200, 이름·역할 일치 |
| 예외 | 비밀번호 틀림 / 없는 사번 | 둘 다 401 `INVALID_CREDENTIALS`, 같은 메시지 |
| 예외 | 토큰 없음 / 위조 토큰 / 만료 토큰 | 401 `UNAUTHENTICATED` (`ErrorResponse` 본문) |
| 공개 | 토큰 없이 `GET /api/v1/courses` | 200 |
| 권한 | 과정 등록: 토큰 없음 / 사원 / 관리자 | 401 / 403 / 201 |
| 권한 | 회차 추가·종료·수정도 사원이면 | 403 |
| 신청 | 신청자 = 토큰의 사원 (헤더로 다른 사번을 보내도 무시) | 저장된 employee_id = 토큰 sub |
| 신청 | 토큰 없이 신청 | 401 |
| 본인 확인 | 남의 신청 조회·취소 | 404 (열린 질문 1 확정 시) |
| 회귀 | 대기 등록, 취소 시 대기 1순위 승급, 동시성 테스트 | 기존과 같다 |
| 경계 | 비밀키 32바이트 미만 | 애플리케이션 시작 실패(명확한 메시지) |
| 경계 | `password_hash`가 없는 계정으로 로그인 | 401 |

- 컨트롤러 테스트(`@WebMvcTest`)는 `SecurityConfig`를 불러오고, `spring-security-test`의 `jwt()`로 "이 사람으로 로그인한 요청"을 만든다 (`TestAuth.as(id, role)` 도우미).
- 통합 테스트는 기존처럼 실제 PostgreSQL `eduhub_test`(`.env`의 `TEST_DB_*`)를 쓴다. Docker·Testcontainers는 쓰지 않는다.

## 7. 열린 질문과 제안하는 답
1. **남의 신청 조회·취소 시 403 대신 404?** → 제안: **404**. 존재 여부를 숨긴다(교재 8회차 보안 점검 규칙). FR-05/06에서 만든 `EnrollmentAccessDeniedException`(403)은 `EnrollmentNotFoundException`(404)으로 바꾸고, 관련 테스트 기대값도 바꾼다.
2. **`enrollment.employee_id`에 외래 키?** → 제안: **이번에는 넣지 않는다.** 기존 동시성 테스트가 임의의 사번(1~100)으로 신청하므로, 외래 키를 넣으면 테스트 데이터 준비를 크게 바꿔야 한다. FR-08(명단에 이름 표시) 때 다시 판단한다.
3. **개발용 계정 비밀번호를 코드에 둘까?** → 제안: dev 프로필 전용 `DevDataLoader`가 계정 3개(사원 E1001·E1002, 관리자 A0001)를 만들되, 비밀번호는 **환경 변수 `EDUHUB_DEV_PASSWORD`**에서 읽는다. 값이 없으면 계정을 만들지 않고 경고 로그만 남긴다. CLAUDE.md의 "비밀 정보는 코드·설정 파일에 쓰지 않는다"를 지키기 위해서다. 교재는 `dev-password`를 코드에 둔다.
4. **테스트용 JWT 비밀키는?** → 제안: `application-test.yml`에 `test-only-` 로 시작하는 **테스트 전용 고정값**(32바이트 이상)을 둔다. 운영 비밀이 아니고, 테스트가 환경 변수 없이도 돌게 하기 위해서다. 이것도 허용하지 않으려면 `.env`의 `TEST_JWT_SECRET`으로 받는다.
5. **dev 샘플 과정·회차 데이터도 넣을까?** → 제안: 이번에는 **계정만** 넣는다. 과정·회차 샘플은 FR-08(이미 시작한 회차와 수료 처리 확인)에서 필요할 때 추가한다.

## 8. 하지 않는 것
회원가입, 비밀번호 변경, 리프레시 토큰, FR-07·08 API(Step 10·11), 프론트 로그인 화면(Step 13~14).

## 9. 완료 기준
- `cd backend && ./gradlew spotlessApply test` 통과 (기존 테스트 포함).
- dev 프로필로 실행한 뒤: 로그인 → 토큰 발급, 토큰 없이 `/api/v1/me` 401, 사원 토큰으로 과정 등록 403, 관리자 토큰으로 201.
