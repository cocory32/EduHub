# eduhub-mcp

EduHub 개발 DB를 **읽기 전용**으로 조회하는 MCP 서버입니다 (교육 5회차 7-4, PostgreSQL 버전).
범용 SQL 도구(`eduhub-db`) 대신, 자주 묻는 질문을 업무 단위 도구로 만들어 결과를 작게 돌려줍니다.

| 도구 | 입력 | 결과 |
|---|---|---|
| `get_session_status` | `sessionId` (양의 정수) | 과정명, 시작일, 장소, 정원, 확정·수료·대기 인원, 남은 자리 (수료도 정원을 차지, D-09) |
| `find_enrollments_by_employee` | `employeeNo` (예: `E1001`), `limit` (1~20, 기본 10) | 그 사원의 신청 내역 (최근순) |

## 안전장치
- 접속 계정은 `eduhub_readonly` (SELECT만). `employee`는 컬럼 단위로 `id, employee_no, name, department, role`만 GRANT해서 `password_hash`는 읽을 수 없다 (개발자가 DB에 직접 설정, 5회차 Step 7 후속). 세션도 `default_transaction_read_only=on`
- SQL은 코드에 고정하고 값만 바인딩합니다. 입력은 zod로 검증합니다 (사번 형식, 건수 상한)
- 업무 오류(없는 회차)와 DB 오류는 `isError`로 돌려주고, DB 오류 내용은 stderr 로그에만 남깁니다
- stdio 서버라 stdout에는 MCP 메시지만 씁니다

## 알려진 위험 (수용)
- 같은 `.mcp.json`의 범용 서버 `eduhub-db`(postgres-mcp 0.1.0)는 접속 URL을 명령줄 인자로 받는다. 그래서 같은 PC의 프로세스 목록에서 URL이 보인다. 0.1.0은 위치 인자만 받고 `--access-mode`가 없는 버전이다. 0.3.x는 이 PC에서 설치에 실패해 쓰지 못했다. 로컬 개발 DB와 읽기 전용 계정이라 위험을 받아들였다. 버전을 올릴 수 있게 되면 환경 변수 방식과 `--access-mode=restricted`로 바꾼다.
- 이 서버(`eduhub-tools`)는 URL을 환경 변수(`env`)로 받으므로 명령줄에 나오지 않는다.

## 준비
```powershell
cd tools/eduhub-mcp
npm install
```
환경 변수 `EDUHUB_DB_READONLY_URL`(읽기 전용 계정 접속 URL)이 필요합니다. 5회차 Step 7에서 만든 값입니다.

## 연결
저장소 루트의 `.mcp.json`에 `eduhub-tools`로 등록되어 있습니다. Claude Code를 다시 시작하고 `/mcp`에서 연결을 확인한 뒤
"1번 회차 남은 자리 알려줘", "E1001 신청 내역 보여줘"처럼 물어봅니다. 도구를 처음 쓸 때 승인을 묻습니다.

## 테스트
```powershell
npm test   # DB 없이 가짜 db로 도구 목록·호출·입력 검증·오류 처리 확인
```
