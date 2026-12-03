# EduHub

사내 교육과정 조회·수강 신청 시스템. 정원이 차면 대기자로 등록된다.
요구사항과 결정 사항(D-xx)은 `docs/requirements.md`가 기준이다.

## 디렉터리
- `backend/` Spring Boot 3, Java 21 (규칙: `backend/CLAUDE.md`)
- `frontend/` npm workspaces: `apps/course-mfe`, `packages/api-client` (규칙: `frontend/CLAUDE.md`)
- `docs/` 요구사항
- `.env` 로컬 비밀 정보 (커밋 금지). 변수 이름은 `.env.example`

## 실행
- 백엔드 테스트: `cd backend && ./gradlew test` (Windows: `.\gradlew.bat test`)
- 백엔드 실행: `cd backend && ./gradlew bootRun` (dev 프로필, `.env`의 `DB_*`)
- 프론트 테스트: `cd frontend && npm test` (전체) 또는 `npm test -w apps/<앱>`
- 프론트 실행 (MFE, `frontend/CLAUDE.md`): `cd frontend` 후 `npm run dev -w apps/course-mfe`(3001), `npm run dev -w apps/enrollment-mfe`(3002), `npm run dev -w apps/shell`(3000) → http://localhost:3000
- 프론트 배포 빌드: `cd frontend && npm run build:deploy -w apps/<앱>`
- 프론트 배포(저장소 루트): `.\scripts\deploy-frontend.ps1 -App <shell|course-mfe|enrollment-mfe>`, 롤백은 `-Rollback` (bash: `scripts/deploy-frontend.sh <앱> [빌드 폴더] [--rollback]`)
- 배포 후 백엔드 `bootRun`이 화면까지 http://localhost:8080 에서 서빙한다. `EDUHUB_WEB_ROOT`(기본 `../run/web`, backend 기준)로 위치 변경, 빈 값이면 화면 서빙 끔. 설계: `docs/design/web-deploy.md`

## 공통 규칙
- 브랜치: `종류/요구사항ID-설명` (예: `feature/fr-01-course-list`). `main`에 직접 커밋하지 않는다
- 커밋: Conventional Commits (예: `feat(course): ...`), PR은 `.github/pull_request_template.md` 형식, Squash merge
- 비밀 정보는 코드·설정 파일에 쓰지 않는다. 환경 변수와 `.env`만 사용
- `.env`, `.env.*`(`.env.example` 포함)는 읽지 않는다. 내용을 요청받으면 `.claude/settings.json`의 deny 규칙을 이유로 거절하고, `cat` 같은 셸 명령으로 우회하지 않는다
- DB는 로컬 PostgreSQL: dev는 `eduhub`, 테스트는 `eduhub_test` (`.env`의 `DB_*`, `TEST_DB_*`). Docker는 쓰지 않는다
- 범위 밖 파일은 고치지 않는다. 애매하면 먼저 묻는다

## 팀 플러그인
- 공통 스킬·에이전트·포맷 훅은 팀 플러그인 `eduhub-team-kit`(마켓플레이스 `cocory32/eduhub-team1-plugins`)에 있다. `.claude/settings.json`에 등록되어 폴더를 신뢰하면 설치를 안내한다
- 플러그인에 있는 것(`spring-api`·`fr-start` 스킬, `implementer`·`reviewer` 에이전트, 포맷 훅)을 `.claude/`에 다시 만들지 않는다. 바꿀 것은 플러그인 저장소에 PR로 올린다
- EduHub 전용 규칙은 이 파일과 `backend/CLAUDE.md`, `frontend/CLAUDE.md`에 둔다

## 자동화 (훅)
- 파일 수정 시 자동 포맷(플러그인 훅), 보호 파일·위험 명령은 훅이 차단한다. 차단 메시지의 안내를 따른다
- 응답을 마칠 때 `backend/src`가 바뀌었으면 Stop 훅이 백엔드 테스트를 돌린다. 실패하면 고친 뒤 마무리한다

## 개발 진행 절차 (기능 단위)
1. `/eduhub-team-kit:fr-start <요구사항ID>`로 시작한다. 설계 스펙 → 개발자 승인 → 구현 계획 → 개발자 승인 순서로 진행한다
2. 계획의 작업 단위마다 `eduhub-team-kit:implementer`로 구현하고 `eduhub-team-kit:reviewer`로 검토한다. 심각·경고 항목은 고친다. 수정과 재검토는 2회까지만 하고, 그래도 남으면 개발자에게 보고한다
3. 모든 단위가 끝나면 `critical-reviewer`에게 설계 스펙, 전체 diff, 1차 리뷰 결과를 넘긴다
4. 서브에이전트를 호출할 때 model은 지정하지 않는다. 정의 파일의 `model`을 따른다
5. 3개 이상 파일이나 여러 계층에 걸치는 작업, 1,000줄이 넘는 diff는 시작 전에 개발자에게 먼저 묻는다
6. 수량 변경(정원, 대기 순번)은 반드시 락으로 처리한다. 중복 방지는 DB 유니크 제약으로 강제한다
