# frontend 규칙

## 구성 (Module Federation, `@module-federation/vite`)
- `apps/shell` (3000, host): 레이아웃, MUI 테마, 라우팅, 로그인 상태(AuthContext), 보호 라우트, 화면 조립. 업무 화면은 두지 않는다
- `apps/course-mfe` (3001, remote): 과정 목록·상세·등록·수정·과정 관리 (FR-01~03)
- `apps/enrollment-mfe` (3002, remote): 신청 버튼, 내 신청 내역, 명단·수료 (FR-04~08)
- `packages/api-client`: 생성 클라이언트(`src/generated/`, 직접 수정 금지) + 토큰 처리(`src/auth.ts`) + API 인스턴스(`src/index.ts`)
- 설계: `docs/design/mfe-split.md`

## 경계 규칙
- 공유 의존성: 세 앱의 `vite.config.ts` `shared`에 react, react-dom(`^18.0.0`), react-router-dom, @mui/material, @emotion/react, @eduhub/api-client를 모두 `singleton: true`로, 세 앱이 같은 블록을 쓴다
- 테마·라우터: `ThemeProvider`·`BrowserRouter`는 shell에만. remote의 단독 실행용 `main.tsx`는 예외(shell에서 불러갈 때는 쓰이지 않음)
- remote끼리, remote에서 shell로 import하지 않는다. 두 remote를 한 화면에 넣을 때는 shell이 슬롯(props)으로 조립한다
- remote는 로그인 사용자를 `tokenStore.user()`로 안다(화면 표시용). 401은 api-client가 `eduhub:unauthorized` 이벤트로 shell에 알린다
- remote 모듈 타입은 `apps/shell/src/remotes.d.ts`에 직접 선언한다 (`dts: false`)

## 코드 규칙
- UI는 MUI. 서버 호출은 `@eduhub/api-client`가 만든 인스턴스(`authApi`, `courseApi`, `enrollmentApi`, `adminEnrollmentApi`)만 쓴다
- 생성 클라이언트 인스턴스와 `axios.create`는 `packages/api-client/src/index.ts`·`auth.ts` 한 곳에서만. 앱에서 새로 만들지 않는다
- 서버 데이터 조회는 커스텀 훅(`src/hooks/useXxx.ts`)으로 감싸고, 화면 컴포넌트는 API를 직접 부르지 않는다
- 페이지 번호는 0부터. 받은 값을 바꾸지 않고 그대로 API에 넘긴다
- 테스트는 Jest + ts-jest (앱·패키지마다 `jest.config.cjs`)
- 클라이언트 재생성: 백엔드를 띄운 뒤 `npm run generate:api` (JDK 11+ 필요, `JAVA_HOME`을 JDK 21로)
