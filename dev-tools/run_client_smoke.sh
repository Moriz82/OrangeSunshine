#!/usr/bin/env bash
# Runs the dev client of one loader (:<loader>:runClient), waits until the mod client has
# bootstrapped, loaded its post shaders and checked its entity renderers, stops the client and
# checks the log.
# Usage: from repo root — ./dev-tools/run_client_smoke.sh [fabric|neoforge]   (default: fabric)
# Env: ORANGE_SMOKE_TIMEOUT (seconds, default 900) limits Gradle start-up plus client start-up.
#      ORANGE_SMOKE_SHADER_WAIT (seconds, default 300) limits the wait for the shader pipeline line
#      and the entity renderer check line after CLIENT_SMOKE_OK.
#      ORANGE_SMOKE_SETTLE (seconds, default 10) keeps the client running after the markers.
# Requires: Java 21+, a display (on headless Linux it uses xvfb-run when present).

set -euo pipefail
LOADER="${1:-fabric}"
case "$LOADER" in
  fabric|neoforge) ;;
  *) echo "usage: $0 [fabric|neoforge]" >&2; exit 2 ;;
esac

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk}"

# ShaderLoader.POST_EFFECTS registers this many post shaders. Both loaders must load all of them.
EXPECTED_SHADERS=9

LOG_DIR="$ROOT/build/smoke"
mkdir -p "$LOG_DIR"
LOG="$LOG_DIR/client_smoke_$LOADER.log"
TIMEOUT_SEC="${ORANGE_SMOKE_TIMEOUT:-900}"
SHADER_WAIT_SEC="${ORANGE_SMOKE_SHADER_WAIT:-300}"
SETTLE_SEC="${ORANGE_SMOKE_SETTLE:-10}"
# EntityRendererCheck logs one of these after the client resources load.
RENDERER_OK="ENTITY_RENDERER_CHECK_OK"
RENDERER_FAIL="ENTITY_RENDERER_CHECK_FAIL"
CRASH_RE='Minecraft has crashed|Fatal error in Fabric Loader|Reported exception thrown|Uncaught exception in thread "main"|Game crashed!'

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
    if grep -Fq "Post-effect shader pipeline:" "$LOG" && grep -Eq "$RENDERER_OK|$RENDERER_FAIL" "$LOG"; then
      sleep "$SETTLE_SEC"
      break
    fi
    BOOTSTRAPPED="${BOOTSTRAPPED:-$SECONDS}"
    if (( SECONDS - BOOTSTRAPPED >= SHADER_WAIT_SEC )); then
      echo "smoke: no shader pipeline or entity renderer check line ${SHADER_WAIT_SEC}s after CLIENT_SMOKE_OK, stopping the client."
      break
    fi
  fi
  if grep -Eqi "$CRASH_RE" "$LOG"; then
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

if grep -q "CLIENT_SMOKE_OK" "$LOG"; then
  echo "smoke: CLIENT_SMOKE_OK found — client initializer ran."
else
  echo "smoke: FAILED — log missing CLIENT_SMOKE_OK (client did not finish bootstrap in time or crashed early)."
  exit 1
fi

if grep -Eqi "$CRASH_RE" "$LOG"; then
  echo "smoke: FAILED — crash string in log."
  exit 1
fi

# Post-chain / UBO regressions (1.21.x Blaze3D)
if grep -Fq "Buffer needs USAGE_COPY_DST" "$LOG"; then
  echo "smoke: FAILED — GpuBuffer USAGE_COPY_DST regression (LoadedShader UBO upload)."
  exit 1
fi

# Shader pipeline must finish resource reload (catches JSON/compile failures)
if ! grep -Fq "Post-effect shader pipeline:" "$LOG"; then
  echo "smoke: FAILED — log missing Post-effect shader pipeline line (ShaderLoader did not finish)."
  exit 1
fi

LOADED="$(grep -Eo 'Post-effect shader pipeline: [0-9]+' "$LOG" | tail -1 | grep -Eo '[0-9]+$')"
if [[ "$LOADED" != "$EXPECTED_SHADERS" ]]; then
  echo "smoke: FAILED — $LOADED post shaders loaded, expected $EXPECTED_SHADERS."
  exit 1
fi
echo "smoke: Post-effect shader pipeline: $LOADED shaders loaded (expected $EXPECTED_SHADERS)."

# Every orangesunshine entity type needs a renderer: a tracked entity without one crashes the client.
if grep -Fq "$RENDERER_FAIL" "$LOG"; then
  echo "smoke: FAILED — entity types without a renderer:"
  grep -F "$RENDERER_FAIL" "$LOG"
  exit 1
fi
if ! grep -Fq "$RENDERER_OK" "$LOG"; then
  echo "smoke: FAILED — log missing $RENDERER_OK (EntityRendererCheck did not run)."
  exit 1
fi
grep -F "$RENDERER_OK" "$LOG" | tail -1 | sed 's/^.*\(ENTITY_RENDERER_CHECK_OK\)/smoke: \1/'

# The client exited on its own before the markers were checked.
if [[ -n "$EXIT" && "$EXIT" -ne 0 ]]; then
  echo "smoke: FAILED — gradle/run exited with $EXIT"
  exit 1
fi

echo "smoke: OK ($LOADER)"
exit 0
