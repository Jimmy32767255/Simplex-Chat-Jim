#!/bin/bash
# Regenerate diff/ after changes to the branch.
#
#   diff/all-features.patch       official v7.1.4 -> this branch, excluding diff/ itself
#   diff/<feature>.patch          one per feature: the feature alone, rebuilt on official v7.1.4
#   diff/project-bookkeeping.patch tracking docs (TODO.md, product/, spec/, plans/, README)
#
# Usage: bash diff/regen.sh [--features]
#   --features also regenerates the per-feature patches, which requires the feat/<name>
#              branches described in diff/README.md (they are rebuilt from v7.1.4 by hand).
set -u
cd "$(dirname "$0")/.." || exit 1
BASE=${PATCH_BASE:-v7.1.4}
OUT=diff

git diff "$BASE" HEAD -- . ':(exclude)diff' > "$OUT/all-features.patch" || exit 1
git diff "$BASE" HEAD -- \
  TODO.md .gitignore \
  'apps/multiplatform/product' 'apps/multiplatform/spec' 'apps/multiplatform/plans' \
  plans 'apps/multiplatform/README.md' > "$OUT/project-bookkeeping.patch" || exit 1

if [ "${1:-}" = "--features" ]; then
  for b in $(git branch --format='%(refname:short)' --list 'feat/*'); do
    name=${b#feat/}
    git diff "$BASE" "$b" > "$OUT/$name.patch" || exit 1
  done
fi

echo "regenerated: all-features.patch, project-bookkeeping.patch${1:+ and feature patches}"