#!/usr/bin/env bash
set -euo pipefail

NPM_PREFIX="${NPM_PREFIX:-$HOME/.local}"
BIN_DIR="${BIN_DIR:-$HOME/.local/bin}"
status=0

prepend_path_once() {
  local dir="$1"
  case ":$PATH:" in
    *":$dir:"*) ;;
    *) export PATH="$dir:$PATH" ;;
  esac
}

prepend_path_once "$NPM_PREFIX/bin"
prepend_path_once "$BIN_DIR"

if command -v bru >/dev/null 2>&1; then
  printf '[ok] bruno: %s\n' "$(bru --version 2>/dev/null || true)"
else
  printf '[warn] bruno CLI not found. Run: ./scripts/install-test-tools.sh\n' >&2
  status=1
fi

if command -v k6 >/dev/null 2>&1; then
  printf '[ok] k6: %s\n' "$(k6 version | head -1)"
else
  printf '[warn] k6 not found. Run: ./scripts/install-test-tools.sh\n' >&2
  status=1
fi

exit "$status"
