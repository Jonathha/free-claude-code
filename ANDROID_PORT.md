# Free Claude Code (`fcc`) — Android Port

Standalone Android port of [`Jonathha/free-claude-code`](https://github.com/Jonathha/free-claude-code) (fork of [`Alishahryar1/free-claude-code`](https://github.com/Alishahryar1/free-claude-code)), **AGPL-3.0-only**, Copyright © 2026 Ali Khokhar.

> **Disclaimer**: Free Claude Code does **not** provide unlimited free Anthropic Claude. It acts as a local proxy on `127.0.0.1:8082` that routes compatible coding agents to 61 external & local providers (Gemini, NVIDIA NIM, Groq, OpenRouter, etc.), each subject to its own free-tier quotas and rate limits.

## Architecture Rationale (Why Embedded Ktor CIO Instead of CPython 3.14)
- Upstream `pyproject.toml` and `uv.lock` require Python `>=3.14` (`type X = ...`, `except A, B:`) and Rust/PyO3 binary wheels (`pydantic-core==2.50.4`, `jiter`, `tiktoken`) with no prebuilt Android ARM64 wheels on PyPI/Chaquopy/BeeWare.
- The Android app executes an embedded **Ktor CIO** HTTP proxy engine strictly bound to `127.0.0.1:8082` with `PROXY_AUTH_ENABLED = true` by default, implementing the exact wire endpoints (`/v1/messages`, `/v1/messages/count_tokens`, `/v1/chat/completions`, `/v1/responses`, `/v1/models/{model}:generateContent`, `/v1beta/...`, `/v1/models`, `/admin`, `/health`, `/stop`), SSE streaming, tool-use translation, retries, multi-key rotation, and fallback cascades.
- Upstream `admin_static/`, `LICENSE`, `README.md`, `pyproject.toml`, and `uv.lock` are preserved intact in `upstream_repo/` and packaged in APK assets so the original Admin Web UI also works directly in a phone browser at `http://127.0.0.1:8082/admin`.
- All API keys and bot tokens are encrypted on-device with `AndroidKeyStore` AES-256-GCM (`SecureConfigStore.kt`).

## How to Install & Run
1. Build and install the debug APK: `gradle assembleDebug` (output: `app/build/outputs/apk/debug/app-debug.apk`).
   For a signed release APK, export `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` and run `gradle assembleRelease`.
2. Open **Free Claude Code** on Android (no PC required after installation).

## How to Activate Shizuku (Non-Root uid 2000)
1. Install **Shizuku** (`moe.shizuku.privileged.api`) on the phone.
2. Enable **Developer Options** and either **Wireless Debugging** (inside Shizuku) or connect via ADB once and run:
   ```sh
   adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh
   ```
3. Open **Server** tab in Free Claude Code → tap **Grant Shizuku** and allow permission.

## How to Add Your First API Key & Test
1. Open the **Providers** tab, tap **NVIDIA NIM**, **Gemini**, **Groq**, or **OpenRouter**, paste your free API key, and tap **Save & Test**.
2. Open **Models**, verify the active `MODEL` (or tap **Open `/model` Picker**), and optionally configure `MODEL_OPUS`, `MODEL_SONNET`, `MODEL_HAIKU`, and `MODEL_FALLBACKS`.
3. Open **Server** → tap **Start Server** (`127.0.0.1:8082` stays alive via Android Foreground Service notification).
4. Open **Terminal** → type `fcc-doctor` to check health, then `fcc-claude` or `fcc-codex` to chat interactively or use `/model`, `/effort`, `/status`, `/exit`. Exiting the terminal never stops the background server.

## Provider Compatibility Notes on Android
- **GitHub Copilot (`github_copilot`)**: Upstream depends on the desktop `github-copilot-sdk` binary (not available for Android ARM64). Use **OpenRouter**, **NVIDIA NIM**, **Gemini**, or **Groq** on mobile.
- **Google Vertex AI (`vertex`)**: Desktop `gcloud auth` ADC cannot run natively without desktop tools; supply an OAuth access token or use **Gemini** (`generativelanguage.googleapis.com`) with an AI Studio API key.
- **OpenAI / ChatGPT Codex (`openai`)**: Browser OAuth callback CLI flow requires a desktop browser session; paste an access token or use **OpenAI API** / **OpenRouter** / **Groq**.

## Conversation workspaces and execution limits

- Each conversation has a separate workspace and internal transcript. File tools check canonical paths against their workspace. The local shell still shares the app UID: setting its cwd, HOME, or process group is **not** an OS-enforced filesystem sandbox. Do not run untrusted shell code. The existing credential-vault terminal block remains in force.
- Conversation-local shell commands use a dedicated process session where supported. Cancellation and timeouts attempt to terminate the verified process group. This does not cover processes that create their own sessions, an unavailable group leader, or remote Shizuku execution. Full isolation and remote cancellation require a separate execution architecture and Android validation.
- Successful transcript checkpoints retain up to 12 recent compaction backups within a target of 128 MiB per conversation (at least the newest backup is retained). Original chat messages, the live transcript and tool activity details are not pruned by this policy. Deleting a conversation removes its agent workspace.
- File search supports literal text, optional RE2 expressions, filename glob and up to three surrounding lines. Results explicitly indicate scan limits; absence in a partial result is not proof of absence.
