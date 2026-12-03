# 6주차 회고 메모

기준 시점: 2026-12-03 15:30 (KST)

## 진행 현황 보고서
- [EduHub 6주차 진행 현황](https://claude.ai/artifact/AHqYfPbmPbnWUxru2kXuJm). 기본은 비공개이고, 팀과 강사에게만 공유한다.
- 보고서의 수치는 아래 근거 자료를 고정 파일로 옮긴 것이다. 기준 정보는 이 저장소에 있다.

## 근거 자료
| 항목 | 값 | 확인 방법 |
|---|---|---|
| 이번 주 머지한 PR | 14개 (feat 8, chore 5, refactor 1) | [week-06-gitlog.txt](week-06-gitlog.txt): `git log --no-merges --since="7 days ago" origin/main` |
| 완료한 FR | 9/9 | `docs/requirements.md`의 FR-01~09, PR #3·#4·#7·#9·#10·#11·#15 |
| 백엔드 테스트 | 189개 통과, 실패 0 | `cd backend && .\gradlew.bat test --rerun-tasks` |
| 프론트 테스트 | 63개 통과 (course-mfe 21, enrollment-mfe 21, shell 15, api-client 6) | `cd frontend && npm test` |

git 기록상 이번 주의 머지는 모두 2026-12-03에 있다.

## 사용량 (/usage)
| 팀원 | 이번 주 | 지난주 | 비고 |
|---|---|---|---|
| A | 자료 없음 | 자료 없음 | |

다음 주부터 기록한다. 실명과 사번은 적지 않는다.

## 직접 고친 것과 Claude에 맡긴 것
- 직접 한 것:
  - 설계·계획 승인, 브라우저 통합 확인(로그인해 신청하고 화면 확인)
  - 플러그인 저장소 생성, PR 머지 결정
- Claude에 맡긴 것: 구현(implementer), 작업 단위 리뷰(reviewer), PR 전 검토(critical-reviewer), 배포·롤백 스크립트, 이 보고서

## 이번 주 결정 사항
- `/api` 밖 요청은 경로 매처로 구분한다. 교재의 `getRequestURI().startsWith("/api/")`는 `/%61pi/…` 같은 인코딩 주소로 인증을 건너뛸 수 있다 (#17, `docs/design/web-deploy.md`)
- 화면 진입 파일은 내용 ETag로만 검증한다. 롤백한 파일이 304로 보이지 않는 문제가 있었다 (#17)
- nginx(교재 4-7)는 쓰지 않는다
- 공통 스킬·에이전트·훅은 팀 플러그인 `eduhub-team-kit`에서만 바꾼다 (#16)

## 다음 주 계획 (7회차)
- CI 워크플로: 빌드·테스트·포맷 검사 (NFR-05), 화면 자동 배포 (NFR-06)
- GitHub main 브랜치 보호 설정
- `eduhub-tools` MCP 서버 연결 실패 해결
- 팀원별 /usage 기록
