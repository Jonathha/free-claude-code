#!/usr/bin/env bash
set -euo pipefail
dir="$(realpath "${1:?Artifact directory required}")"
(cd "$dir"; sha256sum --check fcc-git-x86_64.zip.sha256)
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"; adb shell rm -rf /data/local/tmp/fcc-git-smoke >/dev/null 2>&1 || true' EXIT
unzip -q "$dir/fcc-git-x86_64.zip" -d "$tmp"
adb shell mkdir -p /data/local/tmp/fcc-git-smoke
adb push "$tmp/bin" /data/local/tmp/fcc-git-smoke/
adb push "$tmp/share" /data/local/tmp/fcc-git-smoke/
adb shell 'chmod 700 /data/local/tmp/fcc-git-smoke/bin/*'
adb shell 'set -ex
  cd /data/local/tmp/fcc-git-smoke
  for helper in upload-pack receive-pack upload-archive; do ln -sf git "bin/git-$helper"; done
  mkdir -p templates tmp
  export HOME="$PWD" TMPDIR="$PWD/tmp"
  export PATH="$PWD/bin:$PATH" GIT_EXEC_PATH="$PWD/bin" GIT_SSL_CAINFO="$PWD/share/ca-certificates.crt" GIT_TEMPLATE_DIR="$PWD/templates"
  export GIT_CONFIG_NOSYSTEM=1 GIT_CONFIG_GLOBAL=/dev/null GIT_TERMINAL_PROMPT=0
  git --version
  git -c init.defaultBranch=main init seed
  cd seed
  printf "hello\n" > file.txt
  git add file.txt
  git -c user.name=FCC -c user.email=fcc@example.invalid commit -m seed
  git status --porcelain
  cd ..
  git clone --no-recurse-submodules seed copy
  test -d copy/.git
  git -C copy rev-parse --verify HEAD
  git init --bare bare
  git -C copy push "$PWD/bare" HEAD:refs/heads/main
  test "$(git --git-dir=bare rev-parse refs/heads/main)" = "$(git -C copy rev-parse HEAD)"
  git -c protocol.file.allow=never -c protocol.ext.allow=never clone --depth=1 --no-recurse-submodules https://github.com/octocat/Hello-World.git remote
  test -d remote/.git
  git -C remote rev-parse --verify HEAD
' || {
  code=$?
  adb logcat -b crash -d >&2 || true
  exit "$code"
}
