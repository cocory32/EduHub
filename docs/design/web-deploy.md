# 설계 스펙: 한 주소 배포 (6회차 ① Step 4)

## 목표
shell, course-mfe, enrollment-mfe의 빌드 결과를 **주소 하나**(`http://localhost:8080`)에서 제공한다.
- 화면 파일은 jar 밖 폴더 `run/web/`에 두고, Spring Boot가 그 폴더를 서비스한다
- 화면 하나를 고치면 그 앱만 다시 빌드해 폴더를 바꾸면 되고, 백엔드는 재시작하지 않는다
- `/api`는 지금처럼 Spring Boot가 처리한다
- 7회차 자동 배포가 이 구성을 그대로 쓴다

## 배치

| 주소 | 폴더 | 캐시 |
|---|---|---|
| `/`, `/index.html`, `/*.js` (shell 진입 파일) | `run/web/shell/` | `no-cache` |
| `/assets/**` (shell 해시 파일) | `run/web/shell/assets/` | 1년, `public, immutable` |
| `/mfe/course/remoteEntry.js`, `/mfe/enrollment/remoteEntry.js` | `run/web/mfe/{course,enrollment}/` | `no-cache` |
| `/mfe/*/assets/**` (remote 해시 파일) | `run/web/mfe/*/assets/` | 1년, `public, immutable` |
| 화면 주소 `/login`, `/courses/**`, `/my/**`, `/admin/**` | `forward:/index.html` | (index.html 규칙) |
| `/api/**` | 기존 컨트롤러 | 바뀌지 않음 |

진입 파일은 `no-cache`로 매번 확인하고, 이름에 해시가 붙은 파일만 오래 캐시한다. 그래서 배포 직후에도 예전 화면이 남지 않는다.

진입 파일은 `Last-Modified`로 검증하지 않고 내용 해시 ETag로만 검증한다. 롤백은 예전 mtime의 파일을 복원하므로, `If-Modified-Since`로 검증하면 304가 나와 브라우저가 롤백 전 파일을 계속 쓰기 때문이다.

## 프론트엔드
- 세 앱 `package.json`에 `"build:deploy": "tsc --noEmit && vite build --mode deploy"`를 추가한다. 기존 `build`와 `dev`는 그대로 둔다
- `vite.config.ts`를 `defineConfig(({ mode }) => ...)`로 바꾼다
  - shell: `deploy` 모드면 remote 주소를 같은 출처 경로(`/mfe/course/remoteEntry.js`, `/mfe/enrollment/remoteEntry.js`)로 쓴다. 그 밖의 모드는 지금처럼 `http://localhost:3001|3002/remoteEntry.js`
  - course-mfe: `base: mode === 'deploy' ? '/mfe/course/' : '/'`
  - enrollment-mfe: `base: mode === 'deploy' ? '/mfe/enrollment/' : '/'`
- remote 주소를 환경 변수로 받지 않는다. 배포는 항상 같은 출처 경로라서 모드 하나로 충분하다 (교재와 같음)
- `shared`, `exposes`, 포트, 프록시는 바꾸지 않는다

## 백엔드 (`com.example.eduhub.web`, 새 패키지)
- `application.yml`: `eduhub.web-root: ${EDUHUB_WEB_ROOT:../run/web}`
  - 기본값은 `backend` 폴더에서 실행할 때 저장소 루트의 `run/web`이다. `.env`를 `../.env`로 읽는 기존 규칙과 같은 기준이다
  - 빈 값이면 화면 서비스를 끈다 (API 서버만 따로 띄울 때)
- `FrontendResourceConfig` (`WebMvcConfigurer`): `eduhub.web-root`가 비어 있지 않을 때만 등록. 위 표의 리소스 매핑과 캐시 규칙
- `SpaForwardController`: 같은 조건. `GET /`, `/login`, `/courses`, `/courses/**`, `/my/**`, `/admin/**` → `forward:/index.html`
  - 브라우저에서 `/courses/1`을 새로고침해도 404가 나지 않게 한다
- `SecurityConfig`: 마지막 규칙 `anyRequest().authenticated()`를 `requestMatchers("/api/**").authenticated()` + `anyRequest().permitAll()`로 바꾼다
  - 없으면 첫 화면부터 401이 난다
  - `/api/**` 규칙(로그인, 과정 조회 공개, 관리자 전용, 나머지 인증)은 그대로다
  - 교재의 `!r.getRequestURI().startsWith("/api/")`는 쓰지 않는다. 디코딩 전 주소를 보므로 `/%61pi/...`처럼 인코딩한 요청이 인증 없이 통과한다 (T2 리뷰에서 발견)
- 패키지 규칙: `web`은 어떤 도메인도 참조하지 않는다. `backend/CLAUDE.md` 패키지 목록에 추가한다

## 배포·롤백 스크립트 (`scripts/`, 새 폴더)
- `deploy-frontend.ps1` (Windows PowerShell 5.1): `-App shell|course-mfe|enrollment-mfe`, `-Source`(기본 `frontend/apps/<App>/dist`), `-WebRoot`(기본 `run/web`), `-Rollback`
- `deploy-frontend.sh` (macOS·Linux): `deploy-frontend.sh <앱> [빌드 폴더] [--rollback]`, 대상은 환경 변수 `WEB_ROOT`(기본 `run/web`)
- 교체 방식
  1. 새 빌드를 `<대상>.new`에 복사한다
  2. 지금 버전을 `<대상>.prev`로, `.new`를 지금 버전으로 이름을 바꾼다
  3. 중간에 실패하면 `.prev`를 되돌린다
- 롤백: 지금 버전을 `<대상>.broken`으로 옮기고 `.prev`를 되돌린다
- Windows에서 서버가 파일을 읽는 중이면 이름 변경이 거부될 수 있어 몇 번 재시도한다
- 앱별 대상: shell → `run/web/shell`, course-mfe → `run/web/mfe/course`, enrollment-mfe → `run/web/mfe/enrollment`

## 기타
- 루트 `.gitignore`에 `run/` 추가
- 루트 `CLAUDE.md` "실행"에 배포 빌드·배포·실행 명령을 추가하고, `EDUHUB_WEB_ROOT`를 적는다
- `.env.example`은 읽고 고치지 않는 파일이라 건드리지 않는다. 필요하면 개발자가 `EDUHUB_WEB_ROOT=`를 추가한다
- nginx(교재 4-7)는 선택이다. 이 PC에 설치되어 있지 않고 실행 파일을 내려받아야 하므로 이번 범위에서 뺀다

## 테스트
- 백엔드 `FrontendDeployIntegrationTest` (`@SpringBootTest` + MockMvc, 임시 폴더를 `eduhub.web-root`로 지정)
  - `/` 와 `/courses/1` → index.html 내용, `Cache-Control: no-cache`
  - `/assets/x-abc.js`, `/mfe/course/assets/y.js` → 1년 immutable
  - `/mfe/course/remoteEntry.js` → `no-cache`
  - 토큰 없이 `/api/v1/enrollments/me` → 401 그대로 (보안 회귀 방지)
  - `/api/v1/courses` → 지금처럼 200 (화면 forward에 잡히지 않음)
- 백엔드: `eduhub.web-root`가 빈 값이면 두 빈이 등록되지 않음
- 프론트: 기존 테스트(shell 15, course-mfe 21, enrollment-mfe 21, api-client 6)가 그대로 통과
- 세 앱 `build:deploy` 성공. shell 빌드 결과에 `/mfe/course/remoteEntry.js` 주소가 들어 있음
- 수동 확인 (교재 N1~N6, 개발 서버 3000~3002는 끈 상태)
  - N1: 8080에서 로그인, 목록, 상세, 신청, 내 신청, 관리 화면
  - N2: `/courses/1` 새로고침
  - N3: Network 탭에서 모든 파일이 8080, remote는 `/mfe/...`
  - N4: 캐시 헤더
  - N5: 화면 문구 하나를 바꿔 course-mfe만 빌드·배포하면 백엔드 재시작 없이 반영
  - N6: `-Rollback` 후 이전 화면, `run/web/mfe/course.broken`에 문제 버전

## 열린 질문과 제안
1. `/swagger-ui.html`, `/v3/api-docs`: 지금처럼 공개로 둔다 (기존 규칙). 화면 forward 목록에 넣지 않는다
2. `/` 요청: shell 라우터가 `/courses`로 보내므로 서버는 index.html만 준다
3. `build.gradle.kts`에서 `static/`을 jar에서 빼는 설정(교재 선택 항목): 지금 `static/` 폴더가 없으므로 하지 않는다

## 알려진 한계 (critical-reviewer 참고 항목, 이번에 고치지 않음)
- **Windows 폴더 교체와 서비스 중인 파일**: 백엔드가 파일을 내려보내는 동안에는 상위 폴더 이름을 바꿀 수 없다. 스크립트가 몇 번 재시도하고, 그래도 실패하면 원래 상태로 되돌린다. 두 번의 이름 변경 사이에 진입 파일이 잠깐(최대 몇 초) 404가 될 수 있다. 무중단이 필요해지면 버전 폴더와 포인터 방식으로 바꾼다
- **이미 열려 있던 탭**: 배포 직후 예전 `remoteEntry.js`를 들고 있는 탭에서 아직 열지 않은 화면으로 가면, 이전 해시의 파일이 `.prev`로 옮겨져 404가 난다. shell의 `Remote` 경계가 "새로고침" 안내를 보여 준다. 필요하면 이전 버전 assets를 한 세대 남기는 방식을 검토한다
- **`eduhub.web-root`의 작은따옴표**: `@ConditionalOnExpression`에 값을 끼워 넣으므로 경로에 `'`가 있으면 기동에 실패한다. 운영자가 정하는 값이라 위험은 낮다
- **`/api` 밖 GET은 기본 허용**: 화면·정적 파일 때문에 `/api` 밖은 GET·HEAD를 허용하고 나머지 메서드는 막는다. 앞으로 `/api` 밖에 GET 엔드포인트(actuator 등)를 추가하면 공개되므로, 그때는 허용 목록을 정적 파일과 화면 경로로 좁힌다
- **Windows 경로 길이**: shell 빌드에는 이름이 128자인 파일이 있다. 지금 `run\web\...\shell.new\assets\...`의 가장 긴 경로는 약 210자로 260자 한도 안이지만, 저장소를 더 깊은 폴더에 두거나 `EDUHUB_WEB_ROOT`를 깊은 경로로 잡으면 복사가 실패할 수 있다
- **중단된 배포**: 폴더 교체 도중 중단되면 잠금 폴더(`<대상>.lock`)가 남고, 현재 폴더 없이 `.prev`만 남으면 다음 배포·롤백이 멈춘다. 둘 다 사람이 상태를 보고 정리한다(스크립트가 안내 문구를 출력)
- **서버 여러 대**: 배포 잠금은 폴더 안의 잠금 폴더라서 한 서버 안에서만 동시 배포를 막는다. 서버를 늘리면 배포 도구 쪽에서 직렬화한다
- **jar 실행(7회차)**: 기본값 `../run/web`은 `backend` 폴더에서 실행할 때 기준이다. jar로 배포할 때는 `EDUHUB_WEB_ROOT`를 절대 경로로 지정한다. 기동 로그에 실제 경로가 찍힌다
