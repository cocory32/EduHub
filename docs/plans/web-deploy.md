# 구현 계획: 한 주소 배포 (6회차 ① Step 4)

설계: `docs/design/web-deploy.md`. 브랜치: `chore/web-deploy`.
T1·T2·T3는 서로 의존하지 않는다. T4는 T1~T3의 명령과 경로를 문서에 적는다.

## T1. 프론트 배포 빌드 모드 (frontend 계층)
- 바꿀 파일
  - `frontend/apps/{shell,course-mfe,enrollment-mfe}/package.json`: `scripts`에 `"build:deploy": "tsc --noEmit && vite build --mode deploy"`
  - `frontend/apps/shell/vite.config.ts`: `defineConfig(({ mode }) => ...)`
    - `const deploy = mode === 'deploy'`, 헬퍼 `entry(port, path)` → deploy면 `/mfe/${path}/remoteEntry.js`, 아니면 `http://localhost:${port}/remoteEntry.js`
    - `courseMfe: entry(3001, 'course')`, `enrollmentMfe: entry(3002, 'enrollment')`
  - `frontend/apps/course-mfe/vite.config.ts`: `base: mode === 'deploy' ? '/mfe/course/' : '/'`
  - `frontend/apps/enrollment-mfe/vite.config.ts`: `base: mode === 'deploy' ? '/mfe/enrollment/' : '/'`
  - `shared`, `exposes`, `server`, `preview`, 프록시, 주석은 그대로
- 테스트: 새 단위 테스트 없음 (빌드 설정). 완료 확인으로 대신한다
- 완료 확인 (`frontend`에서)
  - `npm test` 전체 통과 (api-client 6, shell 15, course-mfe 21, enrollment-mfe 21)
  - `npm run build:deploy -w apps/course-mfe`, `-w apps/enrollment-mfe`, `-w apps/shell` 성공
  - `apps/course-mfe/dist/remoteEntry.js`가 있다. 그 안의 asset import는 `./assets/...` 상대 경로라서 `/mfe/course/remoteEntry.js` 기준으로 `/mfe/course/assets/...`로 풀린다 (구현 중 확인해 고침)
  - `apps/shell/dist` 안에서 `/mfe/course/remoteEntry.js`와 `/mfe/enrollment/remoteEntry.js` 문자열이 검색되고, `localhost:3001`은 검색되지 않는다
  - 기존 `npm run build -w apps/shell` 결과에는 지금처럼 `localhost:3001`이 들어 있다

## T2. 백엔드 화면 서비스 (backend 계층)
- 먼저 작성할 테스트: `backend/src/test/java/com/example/eduhub/web/FrontendDeployIntegrationTest.java`
  - `@SpringBootTest` + `@AutoConfigureMockMvc` + `@ActiveProfiles("test")`
  - `@TempDir`(static)에 `shell/index.html`, `shell/assets/app-abc.js`, `shell/hostInit.js`, `mfe/course/remoteEntry.js`, `mfe/course/assets/page-def.js`를 만들고 `@DynamicPropertySource`로 `eduhub.web-root`에 넣는다
  - `GET /`, `/login`, `/courses/1`, `/admin/courses/new` → 200, 본문이 index.html, `Cache-Control`에 `no-cache`
  - `GET /hostInit.js`, `/mfe/course/remoteEntry.js` → 200, `no-cache`
  - `GET /assets/app-abc.js`, `/mfe/course/assets/page-def.js` → 200, `max-age=31536000`, `public`, `immutable`
  - `GET /api/v1/enrollments/me` (토큰 없음) → 401
  - `GET /api/v1/courses` → 200, JSON (forward되지 않음)
  - `GET /mfe/course/missing.js` → 404
  - 별도 클래스 `FrontendDisabledTest`: `eduhub.web-root=` (빈 값) → `FrontendResourceConfig`, `SpaForwardController` 빈이 없음, `GET /courses` → 401 또는 404 (화면 서비스 없음)
- 바꿀 파일
  - `backend/src/main/resources/application.yml`: `eduhub.web-root: ${EDUHUB_WEB_ROOT:../run/web}` (주석 포함)
  - `backend/src/main/java/com/example/eduhub/web/package-info.java`
  - `backend/src/main/java/com/example/eduhub/web/FrontendResourceConfig.java` (새 파일)
    - `@Configuration`, `@ConditionalOnExpression("!'${eduhub.web-root:}'.isBlank()")`, `WebMvcConfigurer`
    - 생성자에서 `Path.of(webRoot).toAbsolutePath().normalize().toUri()`, 끝에 `/` 보장
    - `/index.html`, `/*.js` → `shell/`, `noCache()`
    - `/assets/**` → `shell/assets/`, `maxAge(365, DAYS).cachePublic().immutable()`
    - `/mfe/*/remoteEntry.js` → `mfe/`, `noCache()`
    - `/mfe/*/assets/**` → `mfe/`, 1년 immutable
  - `backend/src/main/java/com/example/eduhub/web/SpaForwardController.java` (새 파일): 같은 조건, `@GetMapping({"/", "/login", "/courses", "/courses/**", "/my/**", "/admin/**"})` → `"forward:/index.html"`
  - `backend/src/main/java/com/example/eduhub/auth/config/SecurityConfig.java`: 마지막 `anyRequest().authenticated()`를 `.requestMatchers("/api/**").authenticated().anyRequest().permitAll()`로 (리뷰 반영: URI 문자열 접두어 검사는 인코딩 우회가 가능해 쓰지 않는다)
  - `backend/CLAUDE.md`: 패키지 목록에 `web`, "`web`은 도메인을 참조하지 않는다"
- 완료 확인 (`backend`에서)
  - `./gradlew spotlessApply`
  - `./gradlew test --tests "*Frontend*"` 통과
  - `./gradlew test` 전체 통과 (지금 155개 + 새 테스트)

## T3. 배포·롤백 스크립트 (scripts)
- 바꿀 파일
  - `scripts/deploy-frontend.ps1` (새 파일, Windows PowerShell 5.1)
    - `param([ValidateSet('shell','course-mfe','enrollment-mfe')] $App, $Source, $WebRoot, [switch]$Rollback)`
    - 저장소 루트는 스크립트 위치 기준으로 본문에서 계산한다 (5.1의 `$PSScriptRoot` 기본값 문제)
    - 대상: shell → `shell`, course-mfe → `mfe/course`, enrollment-mfe → `mfe/enrollment`
    - 배포: 원본에 `index.html` 또는 `remoteEntry.js`가 없으면 중단 → `.new`에 복사 → 지금 → `.prev`(기존 `.prev`는 지움), `.new` → 지금. 실패하면 `.prev`를 되돌림
    - 롤백: `.prev`가 없으면 중단 → 지금 → `.broken`(기존 `.broken`은 지움), `.prev` → 지금
    - 이름 변경은 5회까지 재시도
  - `scripts/deploy-frontend.sh` (새 파일, LF): 같은 동작. `deploy-frontend.sh <앱> [빌드 폴더] [--rollback]`, 대상 `WEB_ROOT`(기본 루트의 `run/web`)
- 완료 확인 (저장소 루트, 임시 폴더 `-WebRoot`로)
  - 가짜 빌드 폴더 v1 배포 → 대상에 v1
  - v2 배포 → 대상 v2, `.prev`에 v1
  - `-Rollback` → 대상 v1, `.broken`에 v2
  - 원본 폴더가 없거나 비어 있으면 대상이 바뀌지 않고 오류 종료
  - `.prev`가 없는데 `-Rollback` → 대상이 바뀌지 않고 오류 종료
  - bash 버전도 Git Bash에서 같은 시나리오

## T4. 문서와 무시 목록
- 바꿀 파일
  - `.gitignore`: `run/`
  - `CLAUDE.md` "실행"에 배포 빌드(`npm run build:deploy -w apps/<앱>`), 배포(`.\scripts\deploy-frontend.ps1 -App <앱>`, `-Rollback`), 8080 접속, `EDUHUB_WEB_ROOT` 설명
- 완료 확인: 문서의 명령이 T1~T3에서 실제로 쓴 명령과 같다

## 통합 확인 (모든 단위 후)
1. 개발 서버 3000~3002를 끈다
2. 세 앱 `build:deploy` → 스크립트로 세 앱 배포 → 백엔드 재시작(새 설정 반영)
3. 개발자 수동 확인 N1~N6 (설계 문서 "테스트")
4. critical-reviewer에 설계, 전체 diff, 단위 리뷰 결과 전달

## 커밋
- `chore(frontend): 배포 빌드 모드(build:deploy)와 remote 경로`
- `chore(backend): run/web 화면 서비스와 /api 밖 허용`
- `chore: 프론트 배포·롤백 스크립트와 실행 문서`
- `docs: 한 주소 배포 설계·계획`
