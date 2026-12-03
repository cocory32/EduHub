#!/usr/bin/env bash
# .claude/hooks/check-openapi.sh — PostToolUse(Edit|Write): 컨트롤러 OpenAPI 누락 검사
# *Controller.java를 고친 뒤, @Get/Post/Put/Patch/DeleteMapping이 붙은 메서드 중 @Operation이 없는 메서드를 찾는다.
# 있으면 메서드 이름을 stderr에 쓰고 exit 2 (PostToolUse의 2는 수정을 되돌리지 않고 Claude에게 알려 고치게 한다).
# "존재"만 검사한다. 설명의 품질은 spring-api 스킬(팀 플러그인)과 리뷰가 맡는다.
# 막는 훅이 아니므로 입력을 읽을 도구가 없거나 판단할 수 없으면 exit 0으로 넘어간다.

INPUT=$(cat)
if command -v jq >/dev/null 2>&1; then
  FILE=$(printf '%s' "$INPUT" | jq -r '.tool_input.file_path // empty' 2>/dev/null)
elif command -v node >/dev/null 2>&1; then
  # jq가 없는 PC용 대체 경로
  FILE=$(printf '%s' "$INPUT" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{process.stdout.write(String(JSON.parse(s).tool_input?.file_path??""))}catch{}})' 2>/dev/null)
else
  exit 0
fi

FILE="${FILE//\\//}"   # Windows 경로의 \ 를 / 로
[[ "$FILE" == *Controller.java && -f "$FILE" ]] || exit 0

# 메서드 선언 위 어노테이션 묶음에 매핑이 있고 @Operation이 없으면 그 메서드 이름을 출력한다.
# - 어노테이션 인자 속(괄호 깊이 > 0, 예: @ApiResponses({ ... }))의 줄은 묶음의 일부로 본다
# - 한 줄에 어노테이션이 여러 개여도 모두 본다. @Hidden 메서드는 문서에 안 나오므로 건너뛴다
# - 묶음은 메서드 선언, 클래스 선언, 바깥 깊이의 문장(;로 끝남)에서 새로 시작한다
# 한계: @RequestMapping(method = ...)은 세지 않는다 (클래스용 @RequestMapping과 구분하지 않기 위해).
#       문자열 속 괄호·주석 처리는 단순하다 (// 줄 주석과 * 로 시작하는 블록 주석 줄만 건너뛴다).
MISSING=$(awk '
  function reset() { mapping = 0; op = 0; hidden = 0; typeOnly = 0 }
  function report(name) { if (mapping && !op && !hidden) printf "%s%s", (n++ ? ", " : ""), name; reset() }
  # 줄 앞의 어노테이션(@Name 또는 @Name(...))을 걷어 낸다. 괄호가 이 줄에서 닫히지 않으면 "" 를 돌려준다
  function stripAnnotations(s,   i, d, ch) {
    while (s ~ /^@[A-Za-z_][A-Za-z0-9_.]*/) {
      sub(/^@[A-Za-z_][A-Za-z0-9_.]*[ \t]*/, "", s)
      if (substr(s, 1, 1) == "(") {
        d = 0
        for (i = 1; i <= length(s); i++) {
          ch = substr(s, i, 1)
          if (ch == "(") d++
          else if (ch == ")" && --d == 0) break
        }
        if (d > 0) return ""
        s = substr(s, i + 1)
      }
      sub(/^[ \t]+/, "", s)
    }
    return s
  }
  {
    line = $0; sub(/\r$/, "", line); sub(/^[ \t]+/, "", line)
    if (line ~ /^(\/\/|\/\*|\*)/) next
    sub(/[ \t]+\/\/.*$/, "", line)
    outer = (depth == 0)                     # 이 줄이 어노테이션 인자 밖에서 시작하는가
    code = line; gsub(/"([^"\\]|\\.)*"/, "\"\"", code)   # 문자열 속 괄호는 세지 않는다
    if (code ~ /@(Get|Post|Put|Patch|Delete)Mapping([^A-Za-z0-9_]|$)/) mapping = 1
    if (code ~ /@Operation([^A-Za-z0-9_]|$)/) op = 1
    if (code ~ /@Hidden([^A-Za-z0-9_]|$)/) hidden = 1
    depth += gsub(/\(/, "(", code) - gsub(/\)/, ")", code)
    if (depth < 0) depth = 0
    if (!outer || line == "") next
    if (code ~ /^@/) {                       # 어노테이션 줄: 뒤에 메서드 선언이 같이 있으면 그것만 본다
      code = stripAnnotations(code)
      if (code == "") next
    }

    if (code ~ /(^|[ \t])(class|interface|record|enum)[ \t]+[A-Za-z_]/) { reset(); next }
    if (code ~ /^(return|throw|new)([^A-Za-z0-9_]|$)/) { reset(); next }
    # 반환형 줄 다음 줄에 메서드 이름이 오는 경우: "ResponseEntity<X>" / "foo("
    if (typeOnly && code ~ /^[A-Za-z_][A-Za-z0-9_]*[ \t]*\(/) {
      name = code; sub(/[ \t]*\(.*/, "", name); report(name); next
    }
    if (code ~ /^(public|protected|private)?[ \t]*[A-Za-z_][A-Za-z0-9_<>,.?\[\] \t]*[ \t]+[A-Za-z_][A-Za-z0-9_]*[ \t]*\(/) {
      name = code; sub(/[ \t]*\(.*/, "", name); sub(/.*[ \t]/, "", name); report(name); next
    }
    if (code ~ /[;{}][ \t]*$/) { reset(); next }
    typeOnly = 1                             # 끝나지 않은 선언 줄 (반환형만 있는 줄)
  }
' "$FILE")

if [ -n "$MISSING" ]; then
  echo "$(basename "$FILE"): @Operation이 없는 API 메서드가 있습니다: ${MISSING}. 각 메서드에 @Operation(summary = \"...\")을 추가하세요 (NFR-04, spring-api 스킬)." >&2
  exit 2
fi
exit 0
