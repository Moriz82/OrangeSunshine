#!/usr/bin/env bash
# Runs the dev client of one loader (:<loader>:runClient), waits until the mod client has
# bootstrapped, compiled its render pipelines and checked its entity renderers, stops the client and
# checks the log with the dev rules of dev-tools/prod-smoke/prod_client_smoke.py (the markers,
# every render pipeline valid, no crash and no FAIL marker).
# Usage: from repo root — ./dev-tools/run_client_smoke.sh [fabric|neoforge]   (default: fabric)
# Env: ORANGE_SMOKE_TIMEOUT (seconds, default 900) limits Gradle start-up plus client start-up.
#      ORANGE_SMOKE_SHADER_WAIT (seconds, default 300) limits the wait for the render pipeline line
#      and the entity renderer check line after CLIENT_SMOKE_OK.
#      ORANGE_SMOKE_SETTLE (seconds, default 10) keeps the client running after the markers.
#      JAVA_HOME: a JDK 21. When it is not set, macOS uses /usr/libexec/java_home -v 21 and Linux
#      uses /usr/lib/jvm/java-21-openjdk.
# Requires: Java 21+, python3, a display (on headless Linux it uses xvfb-run when present).

set -euo pipefail
LOADER="${1:-fabric}"
case "$LOADER" in
  fabric|neoforge) ;;
  *) echo "usage: $0 [fabric|neoforge]" >&2; exit 2 ;;
esac

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
if [[ -z "${JAVA_HOME:-}" ]]; then
  if [[ "$(uname -s)" == "Darwin" ]]; then
    if ! JAVA_HOME="$(/usr/libexec/java_home -v 21 2>/dev/null)"; then
      echo "smoke: JAVA_HOME is not set and /usr/libexec/java_home -v 21 finds no JDK 21. Install a JDK 21 or set JAVA_HOME." >&2
      exit 2
    fi
  else
    JAVA_HOME=/usr/lib/jvm/java-21-openjdk
  fi
fi
if [[ ! -x "$JAVA_HOME/bin/java" ]]; then
  echo "smoke: JAVA_HOME=$JAVA_HOME has no bin/java. Set JAVA_HOME to a JDK 21." >&2
  exit 2
fi
export JAVA_HOME

LOG_DIR="$ROOT/build/smoke"
mkdir -p "$LOG_DIR"
LOG="$LOG_DIR/client_smoke_$LOADER.log"
TIMEOUT_SEC="${ORANGE_SMOKE_TIMEOUT:-900}"
SHADER_WAIT_SEC="${ORANGE_SMOKE_SHADER_WAIT:-300}"
SETTLE_SEC="${ORANGE_SMOKE_SETTLE:-10}"
# EntityRendererCheck logs one of these after the client resources load.
RENDERER_OK="ENTITY_RENDERER_CHECK_OK"
RENDERER_FAIL="ENTITY_RENDERER_CHECK_FAIL"
# Stops the wait early. The log check below decides.
STOP_RE='Minecraft has crashed|Fatal error in Fabric Loader|Reported exception thrown|Uncaught exception in thread "main"|Game crashed!|CLIENT_SMOKE_FAIL'

RUN=("$ROOT/gradlew" ":$LOADER:runClient" --no-daemon --console=plain)
if command -v xvfb-run >/dev/null 2>&1; then
  RUN=(xvfb-run -a "${RUN[@]}")
fi

# Job control puts the client in its own process group.
set -m
"${RUN[@]}" >"$LOG" 2>&1 &
PID=$!
set +m

descendants() {
  local child
  for child in $(pgrep -P "$1" 2>/dev/null || true); do
    descendants "$child"
    echo "$child"
  done
}

# Stops Gradle and the Minecraft client it started (the whole process tree and group).
stop_client() {
  local pids alive
  pids="$(descendants "$PID") $PID"
  kill -TERM $pids 2>/dev/null || true
  kill -TERM -- "-$PID" 2>/dev/null || true
  for _ in $(seq 1 30); do
    alive=0
    for p in $pids; do
      if kill -0 "$p" 2>/dev/null; then alive=1; fi
    done
    if [[ "$alive" -eq 0 ]]; then return 0; fi
    sleep 1
  done
  kill -KILL $pids 2>/dev/null || true
  kill -KILL -- "-$PID" 2>/dev/null || true
}
trap stop_client EXIT

EXIT=""
START=$SECONDS
BOOTSTRAPPED=""
while :; do
  if grep -q "CLIENT_SMOKE_OK" "$LOG"; then
    if grep -Fq "Orange Sunshine render pipelines:" "$LOG" && grep -Eq "$RENDERER_OK|$RENDERER_FAIL" "$LOG"; then
      sleep "$SETTLE_SEC"
      break
    fi
    BOOTSTRAPPED="${BOOTSTRAPPED:-$SECONDS}"
    if (( SECONDS - BOOTSTRAPPED >= SHADER_WAIT_SEC )); then
      echo "smoke: no render pipeline or entity renderer check line ${SHADER_WAIT_SEC}s after CLIENT_SMOKE_OK, stopping the client."
      break
    fi
  fi
  if grep -Eqi "$STOP_RE" "$LOG"; then
    break
  fi
  if ! kill -0 "$PID" 2>/dev/null; then
    set +e; wait "$PID"; EXIT=$?; set -e
    break
  fi
  if (( SECONDS - START >= TIMEOUT_SEC )); then
    echo "smoke: no markers after ${TIMEOUT_SEC}s, stopping the client."
    break
  fi
  sleep 2
done
stop_client
trap - EXIT

echo "---- tail $LOG ----"
tail -80 "$LOG" || true

if ! python3 -I "$ROOT/dev-tools/prod-smoke/prod_client_smoke.py" --check-log "$LOG" --dev; then
  echo "smoke: FAILED ($LOADER), see $LOG"
  exit 1
fi

# The client exited on its own before the markers were checked.
if [[ -n "$EXIT" && "$EXIT" -ne 0 ]]; then
  echo "smoke: FAILED — gradle/run exited with $EXIT"
  exit 1
fi

echo "smoke: OK ($LOADER)"
exit 0
