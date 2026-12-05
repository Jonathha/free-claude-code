#!/usr/bin/env bash
set -euo pipefail

jni="$(realpath -m "${1:?JNI output directory required}")"
assets="$(realpath -m "${2:?Assets output directory required}")"
scripts="$(cd "$(dirname "$0")" && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
mkdir -p "$jni" "$assets/git-runtime"

for abi in arm64-v8a armeabi-v7a x86_64 x86; do
  packages="${FCC_GIT_RUNTIME_PREBUILT_DIR:-$work/packages}"
  if [ -z "${FCC_GIT_RUNTIME_PREBUILT_DIR:-}" ]; then
    bash "$scripts/build.sh" "$abi" "$packages"
  fi
  (cd "$packages"; sha256sum --check --strict "fcc-git-$abi.zip.sha256")
  unpack="$work/$abi"
  mkdir -p "$unpack" "$jni/$abi"
  unzip -q "$packages/fcc-git-$abi.zip" -d "$unpack"
  install -m 755 "$unpack/bin/git" "$jni/$abi/libfcc_git.so"
  install -m 755 "$unpack/bin/git-remote-http" "$jni/$abi/libfcc_git_remote_http.so"
  cmp "$unpack/bin/git-remote-http" "$unpack/bin/git-remote-https"
  for file in ca-certificates.crt GIT-COPYING OPENSSL-LICENSE CURL-COPYING; do
    dest="$assets/git-runtime/$file"
    if [ "$abi" = arm64-v8a ]; then
      install -m 644 "$unpack/share/$file" "$dest"
    else
      cmp "$unpack/share/$file" "$dest"
    fi
  done
done
