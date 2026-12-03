# 5회차 Step 12: GitHub는 gh CLI로, MCP와 비교 (2026-12-03 기록)

## gh로 한 일
지시문: "gh로 내가 연 PR 목록과 각 PR의 CI 상태만 한 줄씩 요약해줘."

```bash
gh pr list --author "@me" --state open --json number,headRefName,statusCheckRollup,reviewDecision \
  --jq '.[] | "#\(.number) \(.headRefName) | CI: \(if (.statusCheckRollup|length)==0 then "없음" else ([.statusCheckRollup[].conclusion]|join(",")) end)"'
```

결과 (열린 PR 10개, 한 줄씩):
```
#11 feature/frontend-auth-screens | CI: 없음
#10 feature/fr-08-roster-completion | CI: 없음
#9 feature/fr-07-my-enrollments | CI: 없음
#8 chore/quality-hooks | CI: 없음
#7 feature/fr-01-course-list | CI: 없음
#6 claude/fr-03-admin-ui-6df56f | CI: 없음
#5 claude/fr-02-detail-ui-1c2381 | CI: 없음
#4 feature/fr-05-06-waitlist-cancel | CI: 없음
#3 feature/fr-04-enroll | CI: 없음
#2 chore/claude-team-setup | CI: 없음
```
- `--json`으로 필요한 필드만, `--jq`로 한 줄씩 줄였다. 같은 목록의 JSON은 998바이트, 기본 표 출력은 1,281바이트였고, 위 요약은 그보다 작다.
- **저장소에 CI(GitHub Actions)가 없다.** 모든 PR의 CI가 "없음"이다. 품질 확인은 지금 로컬 훅(Stop 훅의 백엔드 테스트)과 리뷰에 의존한다 → 팀에서 CI 도입을 논의할 것.

## 비교 표
| 확인 항목 | 결과 |
|---|---|
| `/context`에서 MCP 도구가 차지하는 양 | 이 환경은 MCP 도구를 "필요할 때 불러오는" 방식이라 도구 이름만 목록에 있고, 정의는 쓸 때 들어온다. `eduhub-db`는 도구가 `query` 하나라 작다. GitHub MCP는 도구가 수십 개라 켜 두면 그만큼 정의가 늘어난다. gh는 이미 설치·로그인되어 있어 추가 정의가 0이다. **정확한 수치는 각자 `/context`로 확인해 적는다** |
| `/mcp`에서 쓰지 않는 서버가 켜져 있는지 | `eduhub-db`(범용 조회)와 새로 만든 `eduhub-tools`(업무 조회, 7-4). DB를 보지 않는 날(화면 작업 등)에는 끈다 |
| 오늘 MCP 결과 중 가장 컸던 것, 더 작게 요청할 수 있었는지 | `eduhub-db`로 `employee` 계정을 확인할 때 `select *` 대신 `employee_no, name, role`만 골랐다. `eduhub-tools`의 `find_enrollments_by_employee`는 최대 20건, 필요한 5개 필드만 돌려주도록 서버에서 제한했다. 범용 SQL 도구는 요청하는 쪽이 줄여야 하지만, 업무 도구는 서버가 줄인다 |

## 결론
- GitHub 작업은 **gh CLI**: 도구 정의가 늘지 않고, `--json`/`--jq`로 출력을 원하는 만큼 줄일 수 있다.
- DB는 **MCP**를 읽기 전용 계정으로: 반복해서 묻는 질문은 업무 단위 도구(`eduhub-tools`)로 만들면 결과가 작고 안전하다.
