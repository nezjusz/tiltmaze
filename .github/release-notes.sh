#!/usr/bin/env bash
# Checks a new version number, then prints the commits since the last release.
set -euo pipefail
fail() { echo "::error::$1" >&2; exit 1; }

version="${1:-}"
[[ "$version" =~ ^(0|[1-9][0-9]?)\.(0|[1-9][0-9]?)(\.(0|[1-9][0-9]?))?$ ]] ||
  fail "Use a version such as 1.3 or 1.3.1, without a v. Each part can be 0 to 99."

last="$(git tag --list 'v[0-9]*' --sort=-v:refname | head -n 1)"
if [ -n "$last" ]; then
  code() { local a b c; IFS=. read -r a b c <<< "$1"; echo $((a * 10000 + b * 100 + ${c:-0})); }
  [ "$(code "$version")" -gt "$(code "${last#v}")" ] || fail "$version must be higher than the last release, ${last#v}."
fi

echo "## Changes"
echo
commits="$(git log --no-merges --format='- %s (%h)' ${last:+"$last..HEAD"})"
echo "${commits:-No code changes since the last release.}"
if [ -n "$last" ] && [ -n "${GITHUB_REPOSITORY:-}" ]; then
  echo
  echo "[Full comparison](https://github.com/$GITHUB_REPOSITORY/compare/$last...v$version)"
fi
