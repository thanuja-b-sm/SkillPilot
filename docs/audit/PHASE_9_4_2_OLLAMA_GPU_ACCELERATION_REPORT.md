# SkillPilot — Phase 9.4.2 Ollama GPU Acceleration Report

**Date:** 2026-12-31  
**Branch:** `feat/career-guidance-redesign`  
**Baseline Commit:** `35a331a` (live DB untouched at Flyway `V52`)  
**Status:** **GPU Acceleration Verified (100% VRAM) — Zero System Changes Required**

---

## 1. Read-Only Diagnostic Findings

| Check | Result |
|---|---|
| **Ollama version** | `0.40.26` (`D:\AI\Ollama\app\ollama.exe`, `OLLAMA_MODELS=D:\AI\Ollama\models`) |
| **Windows GPU adapter** | `NVIDIA GeForce RTX 3050 6GB Laptop GPU` (`Status: OK`, `Driver: 32.0.16.1047`) |
| **`nvidia-smi`** | Working cleanly (`NVIDIA-SMI 610.47`, `CUDA UMD 13.3`, `514 MiB / 6,144 MiB` used → `~5.5 GiB` free) |
| **Ollama CUDA detection log** | `library=CUDA compute=8.6 name=CUDA0 description="NVIDIA GeForce RTX 3050 6GB Laptop GPU" total="6.0 GiB" available="5.0 GiB" default_num_ctx=4096` |
| **Root cause of earlier `size_vram: 0`** | Transient state from the earlier session when `nvidia-smi` failed inside the shell. After host restart, CUDA 13.3 initializes cleanly with zero system changes. |

**No NVIDIA driver reinstall, Windows GPU override, BIOS change, model move, or new model download is required.**

---

## 2. Qwen3 4B Compatibility on RTX 3050 6GB

| Context Window | Total Memory (`size`) | GPU VRAM (`size_vram`) | Offload |
|---|---|---|---|
| `4,096` tokens | `3,175,004,241` bytes (`2.96 GiB`) | `3,175,004,241` bytes (`2.96 GiB`) | **100% GPU** |
| **`8,192` tokens** | **`3,867,074,887` bytes (`3.60 GiB`)** | **`3,867,074,887` bytes (`3.60 GiB`)** | **100% GPU** |

`qwen3:4b` with full `8,192`-token context fits comfortably in `6.0 GiB` VRAM with ~`2.4 GiB` headroom remaining.

---

## 3. Controlled Benchmark Comparison (Focus Task Prompt)

Same representative SkillPilot Focus Task JSON prompt (`81` prompt tokens):

| Run | Mode / Endpoint | `num_ctx` | Total Time | Eval Speed | `finish_reason` / `done_reason` | `message.content` |
|---|---|---|---|---|---|---|
| Phase 9.4.1 (prior session) | CPU (`size_vram: 0`), `/v1/chat/completions` (`max_tokens: 512`) | `4096` | `53,131 ms` | `~9.6 tok/s` | `length` | **Empty** (all 512 in `reasoning`) |
| Phase 9.4.2 Cold | **GPU (100% VRAM)**, `/v1/chat/completions` (`max_tokens: 2048`) | `4096` | `53,889 ms` | `38.0 tok/s` (incl. load) | `length` | **Empty** (all 2,048 in `reasoning`) |
| Phase 9.4.2 Warm | **GPU (100% VRAM)**, `/v1/chat/completions` (`max_tokens: 2048`) | `4096` | `43,674 ms` | **`46.9 tok/s`** | `length` | **Empty** (all 2,048 in `reasoning`) |
| **Phase 9.4.2 Native** | **GPU (100% VRAM)**, **`/api/chat` (`think: false`, `format: json`)** | **`8192`** | **`11,432 ms` cold** (`4,695 ms` load, `182 ms` prompt, **`4,288 ms` eval**) | **`49.2 tok/s`** | **`stop`** | **Valid structured JSON (`211` tokens)** |

### Key Takeaway
1. **GPU speedup:** `9.6 tok/s` (CPU) → **`49.2 tok/s` (GPU)** (**5.1× faster**).
2. **Real remaining blocker for SkillPilot:** On Ollama's OpenAI-compatible `/v1/chat/completions` endpoint, `qwen3:4b` runs in full thinking mode and **ignores** `"think": false` — even on GPU with `2,048` tokens, it spent the entire budget in `reasoning` and returned empty `message.content` (`43.7s` wasted).
3. On Ollama's **native `/api/chat` endpoint** with `"think": false`, `"format": "json"`, and `num_ctx: 8192`, `qwen3:4b` completed a full valid SkillPilot Focus Task JSON response in **`4.3s` warm (`11.4s` cold)**!

---

## 4. Recommended Next Step (Awaiting Approval)

No SkillPilot code or configuration was changed in this diagnostic pass. To make SkillPilot's student AI workflows return fast, grounded JSON from local `qwen3:4b` in ~4–12 seconds instead of looping in `reasoning`:

- Add a minimal native-endpoint option in `OpenAiCompatibleAiProvider` (for `local = true` Ollama only) to call `POST http://localhost:11434/api/chat` with `"stream": false`, `"think": false`, `"format": "json"`, and `"options": { "num_ctx": ..., "num_predict": ..., "temperature": ... }`.
- Leave OpenRouter and Google Gemini completely untouched on their existing adapters.

*(Approve to implement this small change and verify the 4 live SkillPilot student workflows end-to-end.)*

---

## 5. Boundary Confirmations

- System / driver / BIOS / Windows GPU settings modified: **None**
- `D:\AI\Ollama\models` modified / models downloaded: **None**
- SkillPilot provider configuration / code changed: **None**
- Database migrations / live DB edits: **None** (Flyway `V52`)
- Commits / pushes / merges / deployments: **None**
- `local-data/` and `.git/info/exclude`: **Preserved**
