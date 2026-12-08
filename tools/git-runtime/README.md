# Downloadable Git runtime for Free Claude Code

This builds Android-native Git command line binaries independently of the APK.
There is no dependency on an external terminal app or its package prefix.
The workflow builds three ABI-specific ZIPs (arm64-v8a, armeabi-v7a and x86_64)
from pinned, SHA-256-verified Git, OpenSSL and curl upstream sources. The HTTPS
transport helper and CA bundle are included. A separate Android emulator job
exercises local and HTTPS clone.

These are **candidate artifacts**, not an approved installation release.
Before the mandatory setup gate uses a package, verify execution from the
actual application UID on ARM64 Android (including HTTPS, cancellation,
and the credential-vault policy), review the artifact digests, and publish
an immutable, versioned release. Do not point the production setup gate
at a nonexistent or unverified download.

The existing Android app uses target SDK 28. A higher target SDK changes
Android's private-directory executable policy. The installer must check
real execution rather than just file existence.
