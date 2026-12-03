#!/usr/bin/env bash
# 프론트 빌드 결과를 run/web 아래에 배포하거나 직전 배포로 되돌린다.
#   배포: scripts/deploy-frontend.sh <shell|course-mfe|enrollment-mfe> [빌드 폴더]
#   롤백: scripts/deploy-frontend.sh <앱> --rollback
# 대상 루트는 WEB_ROOT 환경 변수 (기본: 저장소 루트의 run/web)
set -u

fail() {
  echo "오류: $1" >&2
  exit 1
}

APP=""
SOURCE=""
ROLLBACK=0
for arg in "$@"; do
  case "$arg" in
    --rollback) ROLLBACK=1 ;;
    *)
      if [ -z "$APP" ]; then APP="$arg"
      elif [ -z "$SOURCE" ]; then SOURCE="$arg"
      else fail "인자가 너무 많습니다: $arg"
      fi
      ;;
  esac
done

case "$APP" in
  shell) SUB="shell"; SHORT="" ;;
  course-mfe) SUB="mfe/course"; SHORT="course" ;;
  enrollment-mfe) SUB="mfe/enrollment"; SHORT="enrollment" ;;
  *) fail "사용법: deploy-frontend.sh <shell|course-mfe|enrollment-mfe> [빌드 폴더] [--rollback]" ;;
esac

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
WEB_ROOT="${WEB_ROOT:-$REPO_ROOT/run/web}"
[ -n "$SOURCE" ] || SOURCE="$REPO_ROOT/frontend/apps/$APP/dist"

TARGET="$WEB_ROOT/$SUB"
NEW="$TARGET.new"
PREV="$TARGET.prev"
OLD="$TARGET.prev.old"
BROKEN="$TARGET.broken"
LOCK="$TARGET.lock"

# 이름 변경을 5회까지 재시도한다.
# 목적지가 이미 있으면 그 안으로 들어가 버리지 않도록 옮기지 않고 실패시킨다.
move_retry() {
  local i
  if [ -e "$2" ]; then
    echo "목적지가 이미 있어 옮기지 않았습니다: $2" >&2
    return 1
  fi
  for i in 1 2 3 4 5; do
    if mv "$1" "$2" 2>/dev/null; then return 0; fi
    [ "$i" -lt 5 ] && sleep 0.5
  done
  return 1
}

# 앱별 빌드 검증: build:deploy 결과인지 확인한다.
validate_source() {
  local hint="(npm run build:deploy -w apps/$APP 으로 배포용 빌드를 만드세요)"
  if [ "$APP" = "shell" ]; then
    [ -f "$SOURCE/index.html" ] || fail "원본에 index.html이 없습니다: $SOURCE $hint"
    [ ! -e "$SOURCE/remoteEntry.js" ] ||
      fail "shell 빌드가 아닙니다. 원본 루트에 remoteEntry.js가 있습니다(마이크로프런트 빌드로 보임): $SOURCE $hint"
    local p
    for p in "/mfe/course/remoteEntry.js" "/mfe/enrollment/remoteEntry.js"; do
      grep -rqF -- "$p" "$SOURCE" ||
        fail "shell 배포용 빌드가 아닙니다. $p 경로가 없습니다: $SOURCE $hint"
    done
  else
    [ -f "$SOURCE/remoteEntry.js" ] || fail "원본에 remoteEntry.js가 없습니다: $SOURCE $hint"
    { [ -f "$SOURCE/index.html" ] && grep -qF -- "/mfe/$SHORT/assets/" "$SOURCE/index.html"; } ||
      fail "$APP 배포용 빌드가 아닙니다. index.html에 /mfe/$SHORT/assets/ 경로가 없습니다: $SOURCE $hint"
  fi
}

# 앱별 잠금: mkdir은 원자적이다.
mkdir -p "$(dirname "$TARGET")" || fail "대상 상위 폴더를 만들지 못했습니다"
if ! mkdir "$LOCK" 2>/dev/null; then
  fail "다른 배포가 진행 중이거나 이전 배포가 비정상 종료되었습니다. 진행 중인 배포가 없으면 잠금 폴더를 직접 지우세요: $LOCK"
fi

# 폴더 교체 구간(INSWAP=1)에서 끝나면(중단 포함) 잠금을 남겨 사람이 확인하게 한다.
INSWAP=0
cleanup() {
  if [ "$INSWAP" -eq 0 ]; then
    rmdir "$LOCK" 2>/dev/null
  else
    echo "폴더 교체 도중 중단되어 잠금을 남깁니다. 상태를 확인($TARGET, $PREV, $OLD)한 뒤 잠금 폴더를 직접 지우세요: $LOCK" >&2
  fi
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

# 교체 도중 중단된 상태(현재 폴더 없음 + .prev 있음)면 자동으로 건드리지 않고 사람이 복구하게 한다.
# (자동 복구하지 않고 중단하는 방식을 택했다.)
if [ ! -e "$TARGET" ] && [ -e "$PREV" ]; then
  fail "현재 폴더가 없는데 .prev가 있습니다. 이전 교체가 중단된 것으로 보입니다. 마지막 정상 버전인 $PREV 을(를) $TARGET 로 옮겨 복구한 뒤 다시 실행하세요 ($OLD, $NEW 도 확인)"
fi

if [ "$ROLLBACK" -eq 1 ]; then
  [ -d "$PREV" ] || fail "되돌릴 이전 배포(.prev)가 없습니다: $PREV"
  rm -rf "$BROKEN" || fail "기존 .broken을 지우지 못했습니다: $BROKEN"
  MOVED=0
  INSWAP=1
  if [ -d "$TARGET" ]; then
    if move_retry "$TARGET" "$BROKEN"; then
      MOVED=1
    else
      INSWAP=0
      fail "롤백 중 현재 버전을 옮기지 못했습니다: $TARGET"
    fi
  fi
  if ! move_retry "$PREV" "$TARGET"; then
    if [ "$MOVED" -eq 1 ] && [ ! -e "$TARGET" ] && [ -d "$BROKEN" ]; then
      if move_retry "$BROKEN" "$TARGET"; then
        INSWAP=0
        fail "롤백에 실패해 현재 버전을 그대로 복구했습니다: $PREV"
      fi
      fail "롤백 실패 후 현재 버전 복구도 실패했습니다. 현재 버전은 $BROKEN 에, 이전 버전은 $PREV 에 있습니다. 직접 $TARGET 로 옮기세요"
    fi
    [ -e "$TARGET" ] && INSWAP=0
    fail "롤백 중 이전 버전을 되돌리지 못했습니다: $PREV"
  fi
  INSWAP=0
  echo "롤백 완료: $TARGET (문제 버전은 $BROKEN)"
  exit 0
fi

[ -d "$SOURCE" ] || fail "원본 폴더가 없습니다: $SOURCE"
validate_source

# .prev가 없는데 .prev.old만 있으면 유일한 이전 버전일 수 있으므로 사람이 확인한다.
if [ -e "$OLD" ] && [ ! -e "$PREV" ]; then
  fail "이전 배포가 중단된 흔적이 있습니다. $OLD 이(가) 유일한 이전 버전일 수 있으니 확인 후 $PREV 로 옮기거나 지우세요"
fi

rm -rf "$NEW" "$OLD" || fail "이전 임시 폴더를 지우지 못했습니다: $NEW, $OLD"
mkdir -p "$NEW" || fail "임시 폴더를 만들지 못했습니다: $NEW"
cp -R "$SOURCE"/. "$NEW"/ || { rm -rf "$NEW"; fail "복사에 실패했습니다"; }

# 기존 .prev는 지금 버전을 옮긴 뒤에야 지운다. (.prev.old로 잠시 보관)
MOVED_OLD=0
MOVED=0
restore() {
  if [ "$MOVED" -eq 1 ] && [ ! -e "$TARGET" ] && [ -d "$PREV" ]; then
    move_retry "$PREV" "$TARGET" || echo "현재 버전 복구 실패. 확인할 폴더: $TARGET, $PREV, $OLD" >&2
  fi
  if [ "$MOVED_OLD" -eq 1 ] && [ ! -e "$PREV" ] && [ -d "$OLD" ]; then
    move_retry "$OLD" "$PREV" || echo ".prev 복구 실패. 확인할 폴더: $PREV, $OLD" >&2
  fi
  # 복구가 끝나 상태가 일관될 때만 잠금을 풀 수 있게 한다.
  if [ ! -e "$OLD" ] && { [ -e "$TARGET" ] || [ ! -e "$PREV" ]; }; then INSWAP=0; fi
}
INSWAP=1
if [ -d "$PREV" ]; then
  if move_retry "$PREV" "$OLD"; then
    MOVED_OLD=1
  else
    restore
    fail "배포 중 기존 .prev를 옮기지 못했습니다: $PREV"
  fi
fi
if [ -d "$TARGET" ]; then
  if move_retry "$TARGET" "$PREV"; then
    MOVED=1
  else
    restore
    fail "배포 중 현재 버전을 옮기지 못했습니다(변경 없음): $TARGET"
  fi
fi
if ! move_retry "$NEW" "$TARGET"; then
  restore
  fail "배포 중 새 버전을 적용하지 못해 이전 상태로 복구했습니다: $NEW"
fi
INSWAP=0
rm -rf "$OLD" || echo "경고: 임시 폴더를 지우지 못했습니다: $OLD" >&2

echo "배포 완료: $APP -> $TARGET"
exit 0
