#!/usr/bin/env bash
set -euo pipefail

# Build a relocatable Android Git runtime, not an APK and not an external terminal.
abi="${1:?Android ABI required}"
out="$(realpath -m "${2:?Output directory required}")"
ndk="${ANDROID_NDK_HOME:?Android NDK required}"
toolchain="$ndk/toolchains/llvm/prebuilt/linux-x86_64"
case "$abi" in
  arm64-v8a) triple=aarch64-linux-android; host=aarch64-linux-android; ssl_target=android-arm64 ;;
  armeabi-v7a) triple=armv7a-linux-androideabi; host=arm-linux-androideabi; ssl_target=android-arm ;;
  x86_64) triple=x86_64-linux-android; host=x86_64-linux-android; ssl_target=android-x86_64 ;;
  x86) triple=i686-linux-android; host=i686-linux-android; ssl_target=android-x86 ;;
  *) echo "Unsupported ABI: $abi" >&2; exit 2 ;;
esac

export ANDROID_NDK_ROOT="$ndk"
export PATH="$toolchain/bin:$PATH"
export CC="$toolchain/bin/${triple}24-clang"
export AR="$toolchain/bin/llvm-ar"
export RANLIB="$toolchain/bin/llvm-ranlib"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
prefix="$work/prefix"
mkdir -p "$prefix" "$out"
cd "$work"

fetch() {
  local url="$1" hash="$2" file="$3"
  shift 3
  curl --fail --location --proto '=https' --proto-redir '=https' --retry 3 "$@" --output "$file" "$url"
  printf '%s  %s\n' "$hash" "$file" | sha256sum --check --strict
}

fetch 'https://github.com/openssl/openssl/releases/download/openssl-3.5.10/openssl-3.5.10.tar.gz' \
  '809c73022dfbda5dc7c6c6908cb838d59cbbace61c02f4e6b5cbf0b3c456ca03' openssl.tar.gz
fetch 'https://github.com/curl/curl/releases/download/curl-8_23_0/curl-8.23.0.tar.xz' \
  '8dadd7d2536a314f982ad05a651b713f426bf7d02cc2c76cffb9796f2218e6c5' curl.tar.xz
fetch 'https://mirrors.kernel.org/pub/software/scm/git/git-2.56.1.tar.xz' \
  'f0b0bf89264b9bd2e1c640363e7529643989da76281600473c50745cd34a607f' git.tar.xz --http1.1 --retry-all-errors

tar -xf openssl.tar.gz
tar -xf curl.tar.xz
tar -xf git.tar.xz
(
  cd openssl-3.5.10
  perl Configure "$ssl_target" -D__ANDROID_API__=24 no-shared no-tests no-module \
    --prefix="$prefix" --openssldir=/fcc/ssl --libdir=lib
  make -j"$(nproc)"
  make install_sw
)
(
  cd curl-8.23.0
  CPPFLAGS="-I$prefix/include" LDFLAGS="-L$prefix/lib" \
    ./configure --host="$host" --prefix="$prefix" --disable-shared --enable-static \
      --with-openssl="$prefix" --with-zlib --without-libpsl --without-brotli \
      --without-zstd --without-nghttp2 --without-ngtcp2 --without-nghttp3 \
      --without-libidn2 --without-libssh2 --without-libssh --disable-ldap \
      --disable-ldaps --disable-manual --without-ca-bundle --without-ca-path
  make -j"$(nproc)"
  make install
)
(
  cd git-2.56.1
  # Android bionic does not implement pthread cancellation. Keep signal masking.
  # Same portability adjustment used by the Termux Git package (GPL-2.0).
  patch -p1 <<'PATCH'
--- a/run-command.c
+++ b/run-command.c
@@ -528,6 +528,8 @@
 #else
 	CHECK_BUG(pthread_sigmask(SIG_SETMASK, &all, &as->old),
 		"blocking all signals");
+#ifndef __ANDROID__
 	CHECK_BUG(pthread_setcancelstate(PTHREAD_CANCEL_DISABLE, &as->cs),
 		"disabling cancellation");
+#endif
 #endif
@@ -539,7 +541,9 @@
 	if (sigprocmask(SIG_SETMASK, &as->old, NULL))
 		die_errno("sigprocmask");
 #else
+#ifndef __ANDROID__
 	CHECK_BUG(pthread_setcancelstate(as->cs, NULL),
 		"re-enabling cancellation");
+#endif
 	CHECK_BUG(pthread_sigmask(SIG_SETMASK, &as->old, NULL),
 		"restoring signal mask");
PATCH
  # Bionic leaves pw_gecos NULL; use Git's portable login-name fallback.
  # Build generators use the host shell; the C executable uses Android's shell.
  make -j"$(nproc)" git git-remote-http \
    CC="$CC" AR="$AR" RANLIB="$RANLIB" prefix=/fcc \
    SHELL_PATH=/bin/sh SHELL_PATH_CQ='"/system/bin/sh"' NO_RUST=1 NO_PTHREADS= PTHREAD_LIBS= NO_GETTEXT=1 \
    NO_ICONV=1 NO_EXPAT=1 NO_REGEX=NeedsStartEnd NO_NSEC=1 NO_GECOS_IN_PWENT=1 \
    NO_PERL=1 NO_PYTHON=1 NO_TCLTK=1 HAVE_SYNC_FILE_RANGE= \
    CSPRNG_METHOD=openssl OPENSSLDIR="$prefix" CURLDIR="$prefix" \
    CURL_LDFLAGS="-L$prefix/lib -lcurl -lssl -lcrypto -lz -ldl" \
    CFLAGS="-O2 -fPIE -I$prefix/include" \
    LDFLAGS="-pie -L$prefix/lib -Wl,-z,max-page-size=16384"
  "$toolchain/bin/llvm-nm" -n git > "$out/fcc-git-$abi.symbols"
  "$toolchain/bin/llvm-strip" git git-remote-http
  mkdir -p "$work/package/bin" "$work/package/share"
  cp git "$work/package/bin/git"
  cp git-remote-http "$work/package/bin/git-remote-http"
  cp git-remote-http "$work/package/bin/git-remote-https"
  cp COPYING "$work/package/share/GIT-COPYING"
)
cp "$work/openssl-3.5.10/LICENSE.txt" "$work/package/share/OPENSSL-LICENSE"
cp "$work/curl-8.23.0/COPYING" "$work/package/share/CURL-COPYING"
cp /etc/ssl/certs/ca-certificates.crt "$work/package/share/ca-certificates.crt"
for binary in "$work/package/bin/"*; do
  "$toolchain/bin/llvm-readelf" -h -l -d "$binary"
  # No host or external package-manager libraries may remain.
  "$toolchain/bin/llvm-readelf" -d "$binary" | awk '/NEEDED/ { gsub(/[][]/,"",$NF); if ($NF !~ /^(libc|libm|libdl|libz|liblog|libandroid)\.so$/) exit 1 }'
done
(
  cd "$work/package"
  zip -q -r "$out/fcc-git-$abi.zip" bin share
)
(
  cd "$out"
  sha256sum "fcc-git-$abi.zip" > "fcc-git-$abi.zip.sha256"
)
