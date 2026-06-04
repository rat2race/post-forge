#!/usr/bin/env bash
set -euo pipefail

INSTALL_MODE="${INSTALL_MODE:-user}"
NPM_PREFIX="${NPM_PREFIX:-$HOME/.local}"
BIN_DIR="${BIN_DIR:-$HOME/.local/bin}"
BRUNO_VERSION="${BRUNO_VERSION:-latest}"
K6_VERSION="${K6_VERSION:-}"

prepend_path_once() {
  local dir="$1"
  case ":$PATH:" in
    *":$dir:"*) ;;
    *) export PATH="$dir:$PATH" ;;
  esac
}

require_command() {
  local cmd="$1"
  command -v "$cmd" >/dev/null 2>&1 || {
    printf '[fail] %s is required\n' "$cmd" >&2
    exit 1
  }
}

install_bruno() {
  if command -v bru >/dev/null 2>&1; then
    printf '[ok] bruno: %s\n' "$(bru --version 2>/dev/null || true)"
    return
  fi

  require_command npm
  case "$INSTALL_MODE" in
    user)
      mkdir -p "$NPM_PREFIX"
      npm install -g --prefix "$NPM_PREFIX" "@usebruno/cli@$BRUNO_VERSION"
      prepend_path_once "$NPM_PREFIX/bin"
      ;;
    system)
      npm install -g "@usebruno/cli@$BRUNO_VERSION"
      ;;
    *)
      printf '[fail] invalid INSTALL_MODE=%s; expected user or system\n' "$INSTALL_MODE" >&2
      exit 1
      ;;
  esac

  printf '[ok] bruno installed: %s\n' "$(bru --version 2>/dev/null || "$NPM_PREFIX/bin/bru" --version 2>/dev/null || true)"
}

install_k6_from_release() {
  require_command curl
  require_command tar

  local arch tag version archive url tmp_dir
  case "$(uname -m)" in
    x86_64|amd64) arch="amd64" ;;
    arm64|aarch64) arch="arm64" ;;
    *)
      printf '[fail] unsupported Linux architecture for k6 release install: %s\n' "$(uname -m)" >&2
      exit 1
      ;;
  esac

  version="$K6_VERSION"
  if [[ -z "$version" ]]; then
    version="$(curl -fsSL https://api.github.com/repos/grafana/k6/releases/latest | sed -nE 's/.*"tag_name"[[:space:]]*:[[:space:]]*"v?([^"]+)".*/\1/p' | head -1)"
  fi
  [[ -n "$version" ]] || {
    printf '[fail] could not resolve k6 version; set K6_VERSION\n' >&2
    exit 1
  }

  tag="v${version#v}"
  archive="k6-${tag}-linux-${arch}.tar.gz"
  url="https://github.com/grafana/k6/releases/download/${tag}/${archive}"
  tmp_dir="$(mktemp -d)"

  curl -fsSL "$url" -o "$tmp_dir/$archive"
  tar -xzf "$tmp_dir/$archive" -C "$tmp_dir"
  mkdir -p "$BIN_DIR"
  cp "$tmp_dir/k6-${tag}-linux-${arch}/k6" "$BIN_DIR/k6"
  chmod +x "$BIN_DIR/k6"
  rm -rf "$tmp_dir"
  prepend_path_once "$BIN_DIR"
}

install_k6() {
  if command -v k6 >/dev/null 2>&1; then
    printf '[ok] k6: %s\n' "$(k6 version | head -1)"
    return
  fi

  case "$(uname -s)" in
    Darwin)
      require_command brew
      brew install k6
      ;;
    Linux)
      if [[ "$INSTALL_MODE" == "system" ]]; then
        require_command sudo
        require_command apt-get
        sudo apt-get update
        sudo apt-get install -y ca-certificates curl gpg
        curl -fsSL https://dl.k6.io/key.gpg | sudo gpg --dearmor --yes -o /usr/share/keyrings/k6-archive-keyring.gpg
        echo "deb [signed-by=/usr/share/keyrings/k6-archive-keyring.gpg] https://dl.k6.io/deb stable main" | sudo tee /etc/apt/sources.list.d/k6.list >/dev/null
        sudo apt-get update
        sudo apt-get install -y k6
      else
        install_k6_from_release
      fi
      ;;
    *)
      printf '[fail] unsupported OS for k6 install: %s\n' "$(uname -s)" >&2
      exit 1
      ;;
  esac

  printf '[ok] k6 installed: %s\n' "$(k6 version 2>/dev/null | head -1 || "$BIN_DIR/k6" version 2>/dev/null | head -1 || true)"
}

prepend_path_once "$NPM_PREFIX/bin"
prepend_path_once "$BIN_DIR"

install_bruno
install_k6

printf '\n[done] Test tools are installed.\n'
if [[ "$NPM_PREFIX/bin" == "$BIN_DIR" ]]; then
  printf '       If user-local tools are not on PATH, run: export PATH="%s:$PATH"\n' "$BIN_DIR"
else
  printf '       If user-local tools are not on PATH, run: export PATH="%s:%s:$PATH"\n' "$NPM_PREFIX/bin" "$BIN_DIR"
fi
