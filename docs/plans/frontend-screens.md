# 구현 계획: 로그인과 화면 완성 (session-05 Step 13~16)

근거: session-05 6장 "따라하기 ③" (개발자가 "문서대로 바로 구현"으로 승인, 2026-11-30).
브랜치: `feature/frontend-auth-screens` (FR-08 브랜치에서 분기. main에는 아직 백엔드 PR이 병합되지 않았다).
앱: `frontend/apps/course-mfe` 하나 (포트 3001). MFE 분리는 6회차.

## 저장소에 맞춘 조정 (교재 코드와 다른 점)
- **테스트는 jest**(`jest.config.cjs`, ts-jest, jsdom). 교재의 vitest(`vi.fn`, `vitest/config`)는 `jest.fn`·기존 jest 설정으로 바꾼다. vite.config.ts에 `test:` 블록을 넣지 않는다.
- **API 경로는 생성 클라이언트가 정한다.** 백엔드 경로는 `/api/v1/auth/login`, `/api/v1/me`, `/api/v1/me/enrollments`, `/api/v1/sessions/{id}/enrollments`, `/api/v1/enrollments/{id}/cancel`, `/api/v1/admin/sessions/{id}/roster|completions`, `/api/v1/courses...`. 손으로 경로를 쓰지 않는다.
- **생성 클라이언트 메서드·클래스 이름은 실제 생성 결과(`packages/api-client/src/generated/api.ts`)를 보고 맞춘다.** `generated/`는 손으로 고치지 않는다.
- 응답 필드 이름은 백엔드 DTO 그대로: 신청 응답 `waitingNumber`(교재 `waitingNo`), 내 신청 `createdAt`(교재 `appliedAt`), 명단 `waitingNumber`, 로그인 응답 필드는 `LoginResponse` 확인.
- `frontend/CLAUDE.md`: 생성 클라이언트 인스턴스는 `src/api/` 한 곳(`courseApi.ts`, `clients.ts`)에서만 만든다. 서버 조회는 `src/hooks/useXxx.ts` 훅으로 감싸고 화면은 API를 직접 부르지 않는다(교재 코드가 화면에서 직접 부르면 훅으로 옮긴다). `axios.create`는 토큰을 붙이는 공용 인스턴스 `src/api/http.ts` 한 곳만 예외로 둔다(교재 설계, 6회차에 packages로 이동).
- FR-02 상세(PR #5)·FR-03 관리 화면(PR #6)은 다른 브랜치에 있다. 이 브랜치에서는 교재대로 `CourseDetailPage`·`CourseFormPage`를 만든다. 병합 때 PR #5·#6과 겹치는 부분은 사람이 정리한다(PR 본문에 기록).

## T1. 준비 (Step 13)
- 의존성: `react-router-dom`, `@testing-library/user-event`(dev). axios는 api-client에 이미 있음 → 앱에도 추가
- 백엔드(dev)를 띄우고 `npm run generate:api -w packages/api-client`로 클라이언트 재생성
- `vite.config.ts`: `server`/`preview` 모두 `/api` 프록시, `strictPort: true`
- `useCourses.test.ts`의 `mockResolvedValue(...)`에 `as never` (타입 오류)
- 확인: `npm run build -w apps/course-mfe`, `npm test -w apps/course-mfe`

## T2. 로그인 (Step 14)
- `src/api/http.ts`(토큰 보관은 교재와 6-2 확인표대로 **localStorage**: 새로고침·새 탭에서 로그인 유지. XSS 시 노출 위험이 있으므로 `dangerouslySetInnerHTML` 등 금지, 운영 전 httpOnly 쿠키 방식 재검토를 후속 과제로 둔다. Authorization 첨부, 401 → `eduhub:unauthorized` 이벤트) + `http.test.ts`
- `src/api/courseApi.ts`(http 인스턴스 사용), `src/api/clients.ts`(auth·enrollment·admin API 인스턴스)
- `src/auth/AuthContext.tsx`, `RequireAuth.tsx`, `LoginPage.tsx` + `AuthContext.test.tsx`
- `src/main.tsx`, `src/theme.ts`, `src/App.tsx`(상단 바, 라우팅)

## T3. 수강생 화면 (Step 15)
- `pages/CourseListPage.tsx`(행 클릭 → 상세) + 테스트를 MemoryRouter로
- `pages/CourseDetailPage.tsx`(FR-02), `enrollment/EnrollButton.tsx`(FR-04·05) + 테스트
- `enrollment/MyEnrollmentsPage.tsx`(FR-07 상태 필터, FR-06 취소)
- 서버 호출은 훅으로: 예 `hooks/useCourseDetail.ts`, `enrollment/useMyEnrollments.ts`

## T4. 관리자 화면 (Step 16)
- `pages/CourseFormPage.tsx`(FR-03 등록·수정, 회차 추가, 종료)
- `enrollment/RosterPage.tsx`(FR-08 명단, 수료 처리) + 테스트

## 완료 기준
- `npm run build -w apps/course-mfe`(tsc + vite build)와 `npm test -w apps/course-mfe` 통과
- 개발 서버(백엔드 dev + course-mfe)로 6-2 데모 흐름 확인: 사원 로그인 → 목록 → 상세 → 신청(확정/대기) → 내 신청 내역 → 취소, 관리자 로그인 → 과정 등록 → 회차 추가 → 명단 → 수료
