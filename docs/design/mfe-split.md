# 설계 스펙: 프론트엔드 MFE 분리 (6회차 ①)

## 목표
5회차의 단일 앱 `apps/course-mfe`를 **코드를 새로 쓰지 않고 옮겨서** 세 앱으로 나눈다.
Module Federation(`@module-federation/vite`)으로 shell이 두 remote를 실행 중에 불러온다.

| 앱 | 포트 | 역할 | 하지 않는 것 |
|---|---|---|---|
| `apps/shell` (host) | 3000 | 레이아웃, MUI 테마, 라우팅, 로그인 상태(AuthContext), 보호 라우트, 화면 조립 | 업무 화면 구현 |
| `apps/course-mfe` (remote) | 3001 | 과정 목록·상세·등록·수정·과정 관리 (FR-01~03) | 신청 로직, 다른 remote import |
| `apps/enrollment-mfe` (remote) | 3002 | 신청 버튼, 내 신청 내역, 명단·수료 (FR-04~08) | 과정 관리 화면 |
| `packages/api-client` | - | 생성 클라이언트 + 토큰 처리(`auth.ts`) + API 인스턴스(`index.ts`) | `generated/` 수정 |

## 경계 규칙 (개발자 통제)
1. **공유 의존성**: 세 앱 모두 `shared`에 `react`, `react-dom`(`^18.0.0`), `react-router-dom`, `@mui/material`, `@emotion/react`, `@eduhub/api-client`를 `singleton: true`로 둔다.
2. **테마**: `ThemeProvider`·`BrowserRouter`는 shell에만 둔다. remote는 만들지 않는다.
3. **API 계약**: 모든 호출은 `@eduhub/api-client`의 인스턴스(`authApi`, `courseApi`, `enrollmentApi`, `adminEnrollmentApi`)로만 한다. `axios.create`는 `packages/api-client/src/auth.ts` 한 곳뿐이다.
4. **모듈 경계**: remote끼리, remote에서 shell로 import하지 않는다. 401은 `eduhub:unauthorized` 이벤트로 shell에 알린다.

## 파일 이동 (`git mv`, 이력 유지)
| 지금 (`apps/course-mfe/src/`) | 옮길 곳 | 바뀌는 것 |
|---|---|---|
| `api/http.ts`, `api/http.test.ts` | `packages/api-client/src/auth.ts`, `auth.test.ts` | `CurrentUserResponse` import를 `./generated`로 |
| `api/clients.ts` | 삭제 | 인스턴스는 `packages/api-client/src/index.ts`가 만든다 |
| `api/courseApi.ts` | 그대로 | `@eduhub/api-client`의 `courseApi`를 다시 내보내기만 (기존 import 경로 유지) |
| `auth/AuthContext.tsx`·`.test.tsx`, `auth/RequireAuth.tsx`, `auth/AuthFlow.test.tsx` | `apps/shell/src/auth/` | import 경로만 |
| `auth/LoginPage.tsx` | `apps/shell/src/pages/` | import 경로만 |
| `main.tsx`, `App.tsx`, `theme.ts` | `apps/shell/src/` | `App.tsx`: 화면 import를 `React.lazy(() => import('courseMfe/...'))`로 |
| `pages/`, `hooks/` | 그대로 (course-mfe) | `CourseDetailPage`: `EnrollButton` 직접 import를 없애고 `renderSessionAction` 슬롯으로. 관리자 확인은 `tokenStore.user()` |
| `enrollment/EnrollButton.tsx`·테스트 | `apps/enrollment-mfe/src/components/` | `useAuth` 대신 `tokenStore.user()` |
| `enrollment/MyEnrollmentsPage.tsx`, `RosterPage.tsx`·테스트 | `apps/enrollment-mfe/src/pages/` | import 경로만 |
| `enrollment/use*.ts` | `apps/enrollment-mfe/src/hooks/` | import 경로만 |

course-mfe는 단독 실행용 `main.tsx`·`App.tsx`를 새로 작게 둔다(개발 편의, ThemeProvider 포함 가능. shell에서 불러갈 때는 쓰이지 않음). enrollment-mfe도 같다.

## 노출 모듈 (remote → shell)
- `courseMfe`: `./CourseListPage`(이름 있는 export), `./CourseDetailPage`, `./CourseFormPage`, `./AdminCoursesPage`
  (교재에 없는 `AdminCoursesPage`는 5회차에 추가한 "과정 관리" 메뉴라 함께 노출한다)
- `enrollmentMfe`: `./EnrollButton`, `./MyEnrollmentsPage`, `./RosterPage`
- 타입은 `apps/shell/src/remotes.d.ts`에 직접 선언하고 플러그인은 `dts: false`

### 화면 조립 (shell)
`/courses/:courseId`에서 `<CourseDetailPage renderSessionAction={(s, reload) => <EnrollButton sessionId={s.id} onEnrolled={reload} />} />`.
지금 상세 화면이 신청 성공 후 남은 자리를 갱신하므로(`onEnrolled={reload}`), 슬롯은 `reload`도 함께 넘긴다.

### 오류 경계
remote마다 `RemoteBoundary`(오류 경계) + `Suspense`로 감싼다. remote가 꺼져 있으면 그 자리에만 MUI `Alert`("화면을 불러오지 못했습니다…")가 나오고 shell은 계속 동작한다.

## 테스트 도구
교재는 vitest지만, 이 저장소는 5회차부터 **Jest + ts-jest**를 쓴다. 테스트를 옮기기만 하려고 Jest를 유지한다.
- `packages/api-client`, `apps/shell`, `apps/enrollment-mfe`에 course-mfe와 같은 `jest.config.cjs`·setup 파일을 둔다
- `moduleNameMapper`의 `@eduhub/api-client`는 `packages/api-client/src/index.ts`를 가리킨다

## 규칙 문서
`frontend/CLAUDE.md`의 "인스턴스는 앱마다 `src/api/xxxApi.ts`에서" 규칙을 "인스턴스는 `packages/api-client/src/index.ts` 한 곳에서"로 바꾸고, 위 경계 규칙 4개를 짧게 추가한다.

## 진행 순서
1. **Step 1 (이 세션, 혼자)**: 파일 이동, api-client(`auth.ts`·`index.ts`·테스트), shell(vite federation 호스트, App, remotes.d.ts, 테스트), `frontend/CLAUDE.md`. 커밋 후 push
2. **Step 2 (병렬 워크트리 세션 2개)**: ②-a course-mfe를 remote로, ②-b enrollment-mfe를 remote로. 각 세션은 자기 앱 폴더만 고친다
3. **Step 3 (이 세션)**: 두 브랜치 병합, 3000·3001·3002·8080 동시 실행, 아래 확인 후 PR

## 완료 기준
- `npm test`가 api-client·shell·course-mfe·enrollment-mfe 모두 통과 (기존 테스트 수 유지)
- 세 앱 `npm run build` 성공
- M1: 3001·3002에서 `remoteEntry.js`를 받는다
- M2: 모든 화면이 shell 테마 색 `#B5591C`
- M3: remote 하나를 끄면 그 자리에만 오류 안내, 나머지는 동작
- 5회차 기능 그대로: 로그인, 목록·상세·신청(확정/대기), 내 신청 내역·취소, 과정 관리, 명단·수료

## 하지 않는 것
- 백엔드 수정, `generated/` 수정, 새 업무 기능
- 토큰 저장 방식 변경 (localStorage 위험은 5회차와 같다)
- 배포 구성 (Step 4, `chore/web-deploy`에서 따로)
