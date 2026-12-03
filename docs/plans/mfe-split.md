# 구현 계획: 프론트엔드 MFE 분리 (6회차 ①)

근거: `docs/design/mfe-split.md`. 개발자가 2026-12-03에 승인했다.
브랜치: `feature/mfe-split`, `main`(2ea9221)에서 분기, upstream 없음.
push는 `refs/heads/feature/mfe-split:refs/heads/feature/mfe-split`로 한다.

## 공통 결정
- **플러그인**: `@module-federation/vite` `~1.24.1` (교재 검증 버전).
  - peer는 `vite ^5.1`이므로 현재 Vite 5.4를 그대로 쓴다. Vite 업그레이드는 하지 않는다.
  - shell·course-mfe·enrollment-mfe 세 앱에 같은 버전을 쓴다.
- **shared 설정**: 세 앱의 `vite.config.ts`에 같은 블록을 둔다. 교재처럼 앱마다 복사하는데, remote가 다른 앱 파일을 import하지 않게 하기 위해서다.
  ```ts
  react: { singleton: true, requiredVersion: '^18.0.0' },
  'react-dom': { singleton: true, requiredVersion: '^18.0.0' },
  'react-router-dom': { singleton: true },
  '@mui/material': { singleton: true },
  '@emotion/react': { singleton: true },
  '@eduhub/api-client': { singleton: true },
  ```
- **api-client 진입점**: `package.json`의 `main`·`types`를 `src/generated/index.ts`에서 `src/index.ts`로 바꾼다.
  - 각 앱 Jest의 `moduleNameMapper`도 `src/index.ts`를 가리킨다.
- **ESM 설정 (Step 1에서 확인)**: `@module-federation/vite`는 ESM 전용이다. 그래서 federation을 쓰는 세 앱의 `package.json`에 `"type": "module"`을 넣는다.
  - Jest 설정은 `.cjs`라 영향이 없다.
  - `build.target: 'esnext'`도 넣는다. federation 런타임이 top-level await를 쓰기 때문이다.
- **테스트**: Jest + ts-jest를 유지한다.
  - 새 앱과 패키지는 course-mfe의 `jest.config.cjs`, `jest.polyfills.cjs`, `jest.setup.ts`, `tsconfig.jest.json`을 복사해 쓴다.
- **완료 기준 중간 상태**: Step 1이 끝나면 course-mfe는 import가 깨진 상태다. 의도한 것이며, Step 2에서 고친다.
  - Step 1의 완료 기준은 api-client와 shell뿐이다.
- **규모**: `package-lock.json`을 빼고 Step 1의 diff는 약 400줄로 예상한다. 대부분 이동이고 새로 쓰는 코드는 적다.
  - lock 파일은 `npm install`이 만들므로 검토 대상에서 뺀다.

---

## Step 1 (이 세션)

### T1. 파일 이동 (`git mv`, 직접 실행)
`frontend/`에서 실행한다. 먼저 폴더를 만든다: `apps/shell/src/{auth,pages}`, `apps/enrollment-mfe/src/{components,pages,hooks}`.

| 원래 위치 | 옮길 곳 |
|---|---|
| `apps/course-mfe/src/api/http.ts` | `packages/api-client/src/auth.ts` |
| `apps/course-mfe/src/api/http.test.ts` | `packages/api-client/src/auth.test.ts` |
| `apps/course-mfe/src/api/clients.ts` | 삭제 (`git rm`) |
| `apps/course-mfe/src/auth/AuthContext.tsx`, `AuthContext.test.tsx`, `AuthFlow.test.tsx`, `RequireAuth.tsx` | `apps/shell/src/auth/` |
| `apps/course-mfe/src/auth/LoginPage.tsx` | `apps/shell/src/pages/LoginPage.tsx` |
| `apps/course-mfe/src/main.tsx`, `App.tsx`, `theme.ts` | `apps/shell/src/` |
| `apps/course-mfe/src/enrollment/EnrollButton.tsx`, `EnrollButton.test.tsx` | `apps/enrollment-mfe/src/components/` |
| `apps/course-mfe/src/enrollment/MyEnrollmentsPage.tsx`·`.test.tsx`, `RosterPage.tsx`·`.test.tsx` | `apps/enrollment-mfe/src/pages/` |
| `apps/course-mfe/src/enrollment/use*.ts` (5개) | `apps/enrollment-mfe/src/hooks/` |

- 확인: `git status`에 `renamed:`로 나와야 한다.
- 이 단위는 이동만 한다. 내용은 고치지 않는다.

### T2. api-client 패키지 (`implementer`)
- **`src/auth.ts`**: `import type { CurrentUserResponse } from '@eduhub/api-client'`를 `'./generated'`로 바꾼다. 나머지는 그대로 둔다.
- **`src/index.ts` (새 파일)**
  - 다시 내보내기: `export * from './generated'`, `export { http, tokenStore, UNAUTHORIZED_EVENT, statusOf, messageOf } from './auth'`.
  - `Configuration({ basePath: '' })`로 인스턴스 4개를 만든다: `authApi`, `courseApi`, `enrollmentApi`, `adminEnrollmentApi`. 세 번째 인자는 `http`다.
- **`src/auth.test.ts`**: import 경로를 `./auth`로 바꾼다. 테스트 6개는 그대로 둔다.
- **`package.json`**
  - `main`·`types`를 `src/index.ts`로 바꾼다. `"test": "jest"`를 추가한다.
  - devDependencies: `jest`, `jest-environment-jsdom`, `ts-jest`, `@types/jest`, `typescript`. 버전은 course-mfe와 같게 한다.
- **설정 파일**: `jest.config.cjs`(jsdom, ts-jest), `tsconfig.json`(src만, `generated/` 포함), `tsconfig.jest.json`.
- `generated/`는 고치지 않는다.
- 완료 기준: `npm test -w packages/api-client`에서 6개 통과.

### T3. shell 앱 (`implementer`)
- **`package.json`** (`name: "shell"`)
  - 스크립트 `dev`, `build`(`tsc --noEmit && vite build`), `preview`, `typecheck`, `test`.
  - 의존성은 course-mfe와 같고, `@module-federation/vite`를 추가한다. axios 직접 의존은 넣지 않는다.
- **`vite.config.ts`**: `federation({ name: 'shell', remotes, shared, dts: false })`.
  - `remotes`: courseMfe → `http://localhost:3001/remoteEntry.js`, enrollmentMfe → `http://localhost:3002/remoteEntry.js`.
  - 포트 3000, strictPort, `/api` 프록시를 server와 preview 모두에 둔다.
- **`index.html`**: 제목 "EduHub".
- **`src/remotes.d.ts`**: remote 모듈 7개의 타입을 선언한다.
  - courseMfe: `CourseListPage`(이름 있는 export), `CourseDetailPage`, `CourseFormPage`, `AdminCoursesPage`.
  - enrollmentMfe: `EnrollButton`, `MyEnrollmentsPage`, `RosterPage`.
  - `CourseDetailPage`의 props: `{ renderSessionAction?: (session: SessionResponse, reload: () => void) => ReactNode }`.
  - `EnrollButton`의 props: `{ sessionId: number; onEnrolled?: () => void }`.
- **`src/App.tsx`**
  - 화면 import를 `lazy(() => import('courseMfe/...'))`로 바꾼다.
  - `Remote` 래퍼 = `RemoteBoundary`(오류 경계) + `Suspense`. 꺼진 remote 자리에는 MUI `Alert`가 나온다.
  - `/courses/:courseId` 라우트: `renderSessionAction={(s, reload) => <EnrollButton sessionId={s.id!} onEnrolled={reload} />}`.
  - 라우트와 상단 바는 지금과 같다. "과정 관리" 메뉴와 `/admin/courses`도 그대로다.
- **`src/auth/*`, `src/pages/LoginPage.tsx`**: import를 `@eduhub/api-client`로 바꾼다. `../api/clients`와 `../api/http`는 없어진다.
- **테스트**: `AuthContext.test.tsx`와 `AuthFlow.test.tsx`의 `jest.mock('../api/clients')`를 `jest.mock('@eduhub/api-client', () => ({ ...jest.requireActual('@eduhub/api-client'), authApi: { login: jest.fn(), me: jest.fn() } }))`로 바꾼다.
  - `tokenStore`와 이벤트는 실제 것을 쓴다.
  - Jest 설정 파일은 course-mfe 것을 복사한다.
- shell에는 업무 화면 코드를 두지 않는다.
- 완료 기준
  - `npm test -w apps/shell`: 옮긴 AuthContext·AuthFlow 테스트가 모두 통과한다.
  - `npm run build -w apps/shell`이 성공한다. remote가 꺼져 있어도 빌드는 된다.

### T4. 규칙 문서 (직접)
- `frontend/CLAUDE.md`의 "인스턴스는 앱마다 `src/api/xxxApi.ts`" 규칙을 "`packages/api-client/src/index.ts` 한 곳"으로 바꾼다.
- 다음 규칙을 추가한다:
  - 앱 구성(shell, 두 remote)
  - 경계 규칙 4개(shared singleton, 테마는 shell만, API는 api-client만, remote끼리 import 금지)
  - 실행 포트
- 루트 `CLAUDE.md`의 "프론트 실행/테스트" 줄은 Step 3에서 세 앱 기준으로 고친다.

### Step 1 마무리
- T2·T3는 각각 `reviewer`로 검토하고, 심각·경고 항목을 고친다.
- `npm install`(frontend 루트) 후 확인한다: api-client 테스트, shell 테스트·빌드.
- 커밋: `refactor(frontend): 토큰 처리를 api-client로, 로그인·레이아웃을 shell로 옮김`. 그다음 push한다.
- 이 커밋이 Step 2 워크트리의 출발점이다.

---

## Step 2 (병렬 워크트리 세션 2개, `feature/mfe-split`에서 각각 분기)

### T5. course-mfe를 remote로 (세션 A, 브랜치 `feature/mfe-split-course`)
- 범위: `apps/course-mfe/`만 고친다.
- **`vite.config.ts`**: `federation({ name: 'courseMfe', filename: 'remoteEntry.js', exposes, shared, dts: false })`. 포트 3001, `/api` 프록시.
  - `exposes`: `./CourseListPage`, `./CourseDetailPage`, `./CourseFormPage`, `./AdminCoursesPage`.
- **`CourseDetailPage`**
  - `EnrollButton` import를 없애고, `renderSessionAction?: (s, reload) => ReactNode` prop을 받는다.
  - 관리자 확인은 `useAuth` 대신 `tokenStore.user()?.role === 'ADMIN'`으로 한다.
- 다른 화면이 쓰는 `useAuth`도 `tokenStore`로 바꾼다.
- **`src/api/courseApi.ts`**: `export { courseApi } from '@eduhub/api-client'`. 다른 화면이 쓰는 `statusOf`·`messageOf`도 `@eduhub/api-client`에서 가져온다.
- **단독 실행용 `src/main.tsx`, `src/App.tsx`를 새로 만든다**: ThemeProvider(같은 색), BrowserRouter, 과정 화면 라우트만.
  - 이 파일들은 shell에서 쓰지 않는다.
- Jest `moduleNameMapper`를 `src/index.ts`로 바꾸고, 테스트의 mock 경로를 맞춘다.
- 완료 기준: `npm test -w apps/course-mfe` 통과, `npm run build -w apps/course-mfe` 성공, `dist/remoteEntry.js` 생성.

### T6. enrollment-mfe를 remote로 (세션 B, 브랜치 `feature/mfe-split-enrollment`)
- 범위: `apps/enrollment-mfe/`만 고친다.
- **새로 만드는 것**
  - `package.json`(`name: "enrollment-mfe"`)
  - `vite.config.ts`: `name: 'enrollmentMfe'`, 포트 3002, `/api` 프록시.
  - `exposes`: `./EnrollButton`, `./MyEnrollmentsPage`, `./RosterPage`.
  - `index.html`, `tsconfig*`, Jest 설정
- **`EnrollButton`**: `useAuth` 대신 `tokenStore.user()`를 쓴다.
- **옮긴 화면과 훅**: import를 `@eduhub/api-client`와 `../hooks/`로 바꾼다.
- **단독 실행용 `main.tsx`, `App.tsx`**: ThemeProvider, BrowserRouter, 내 신청 내역과 명단 라우트.
- 완료 기준: `npm test -w apps/enrollment-mfe` 통과(옮긴 테스트 3개 파일), build 성공, `remoteEntry.js` 생성.

두 세션 모두 `frontend/package-lock.json`이 바뀔 수 있다. 충돌은 Step 3에서 `npm install`로 다시 만들어 해결한다.

---

## Step 3 (이 세션)

### T7. 병합과 통합 확인
- 두 브랜치를 `feature/mfe-split`에 병합한다. 그다음 `npm install`.
- 전체 `npm test`와 세 앱 build를 실행한다.
- 루트 `CLAUDE.md`의 실행 줄을 세 앱 기준으로 고친다.
- 백엔드 8080과 3001·3002·3000을 실행하고 브라우저로 확인한다.
  - M1: Network 탭에서 3001·3002의 `remoteEntry.js`를 받는다.
  - M2: 모든 화면의 주 색상이 `#B5591C`다.
  - M3: 3002를 끄면 상세 화면의 신청 버튼 자리와 내 신청 내역에만 오류 안내가 나온다. 과정 목록은 정상이다.
  - 5회차 기능 회귀 확인: 로그인(사원과 관리자), 신청(확정과 대기), 취소, 과정 관리, 명단과 수료.
- `critical-reviewer`에게 설계 스펙, 전체 diff, 1차 리뷰 결과를 넘긴다.
- PR(템플릿 형식): `refactor(frontend): Module Federation으로 shell·course-mfe·enrollment-mfe 분리`.

## 위험과 대응
- **remote가 shared를 빠뜨림**: React가 두 벌 로드되어 Hook 오류가 난다. 세 `vite.config.ts`의 shared 블록이 같은지 리뷰에서 확인한다.
- **api-client가 singleton이 아님**: `http` 인터셉터가 여러 벌이 되어 401 처리가 누락된다. shared에 반드시 넣는다.
- **remote 화면에서 `useAuth` 사용**: shell을 import하게 되어 경계를 어긴다. remote는 `tokenStore`만 쓴다.
  - 화면 표시용일 뿐이고, 권한 판단은 백엔드가 한다.
- **로그인·로그아웃 직후 remote 화면이 바뀐 상태를 바로 보지 못함**: `tokenStore`는 반응형이 아니기 때문이다. 라우트 이동 시 다시 렌더링되므로 5회차와 같은 수준이다.
  - 문제가 보이면 Step 3에서 보고한다.
