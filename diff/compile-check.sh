#!/bin/bash
# Verify a feature patch on its own: apply it to a pristine v7.1.10, then compile (and optionally test).
#
# Why this exists: a patch can apply cleanly and still fail to compile, because a feature may use a
# symbol that another feature introduced (a helper function, a missing import). Only a real build
# catches that.
#
# Usage:
#   bash diff/compile-check.sh <throwaway-worktree> [--test] [patch ...]
#   without patch arguments every diff/*.patch except all-features/project-bookkeeping is checked.
#
# The given worktree is reset between patches, so it must not be used for anything else.
# Note: this needs the core libs and the nanohttpd submodule, which are not part of a fresh
# worktree checkout (both are git-ignored / submodule). They are borrowed from the main checkout.
set -u
REPO=$(cd "$(dirname "$0")/.." && pwd)
BASE=${PATCH_BASE:-v7.1.10}
WT=${1:?usage: compile-check.sh <throwaway-worktree> [--test] [patch ...]}
shift || true

RUN_TESTS=0
if [ "${1:-}" = "--test" ]; then RUN_TESTS=1; shift; fi

export JAVA_HOME=${JAVA_HOME:-/home/HuHu/.gradle/jdks/eclipse_adoptium-21-amd64-linux.2}
export ANDROID_HOME=${ANDROID_HOME:-/home/HuHu/Android/Sdk}
export GRADLE_USER_HOME=${GRADLE_USER_HOME:-$REPO/.git/gradle-home}
# The sandbox HOME is read-only: the Kotlin daemon cannot create its tmp marker under
# ~/.local/share/kotlin/daemon, which surfaces as a confusing "Daemon compilation failed".
# Compiling in-process avoids the daemon entirely.
KOTLIN_NO_DAEMON=(-Pkotlin.compiler.execution.strategy=in-process)
MAIN_MP=$REPO/apps/multiplatform

patches=("$@")
if [ ${#patches[@]} -eq 0 ]; then
  mapfile -t patches < <(ls "$REPO"/diff/*.patch | grep -vE '/(all-features|project-bookkeeping)\.patch$')
fi

# A fresh worktree has neither the nanohttpd submodule sources nor the prebuilt core libraries.
# Copy them in, and strip the submodule's .git file: leaving it behind makes every later git
# command in the worktree fail with "gitfile does not point to a valid repository".
prepare_env() {
  local mp="$WT/apps/multiplatform"
  rm -rf "$mp/external/nanohttpd/upstream"
  cp -r --reflink=auto "$MAIN_MP/external/nanohttpd/upstream" "$mp/external/nanohttpd/upstream" 2>/dev/null
  rm -f "$mp/external/nanohttpd/upstream/.git"
  if [ -d "$MAIN_MP/common/src/commonMain/cpp/desktop/libs" ] && [ ! -d "$mp/common/src/commonMain/cpp/desktop/libs" ]; then
    mkdir -p "$mp/common/src/commonMain/cpp/desktop"
    ln -s "$MAIN_MP/common/src/commonMain/cpp/desktop/libs" "$mp/common/src/commonMain/cpp/desktop/libs"
  fi
}

for p in "${patches[@]}"; do
  name=$(basename "$p")
  echo "### $name"
  git -C "$WT" checkout -q -f --detach "$BASE" 2>/dev/null
  git -C "$WT" reset -q --hard "$BASE" 2>/dev/null
  git -C "$WT" clean -qfd 2>/dev/null
  prepare_env
  if ! git -C "$WT" apply "$p"; then
    echo "  APPLY-FAIL"
    continue
  fi

  task=":common:compileKotlinDesktop"
  [ "$RUN_TESTS" = "1" ] && task=":common:desktopTest"
  out=$(cd "$WT/apps/multiplatform" && timeout 2400 ./gradlew "$task" --console=plain "${KOTLIN_NO_DAEMON[@]}" 2>&1)
  rc=$?
  if [ $rc -eq 0 ] && printf '%s' "$out" | grep -q 'BUILD SUCCESSFUL'; then
    if [ "$RUN_TESTS" = "1" ]; then
      echo "  TESTS-OK $(printf '%s' "$out" | grep -oE '[0-9]+ tests completed' | tail -1)"
    else
      echo "  COMPILE-OK"
    fi
  else
    echo "  FAILED (task=$task rc=$rc):"
    printf '%s\n' "$out" | grep -E '^\s*(e:|error:)' | head -5 | sed 's/^/    /'
  fi
done