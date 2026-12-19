# -*- coding: utf-8 -*-
"""回声工单 · 本地语音识别服务。

FastAPI 接收音频文件，用 ffmpeg 统一转成 16k 单声道 WAV，再调用本机缓存的
SenseVoiceSmall 产出带标点的中文转写。智能分诊在 Spring Boot 中完成。
"""
from __future__ import annotations

import logging
import os
import re
import shutil
import subprocess
import tempfile
import threading
import time
import wave
from pathlib import Path
from typing import Optional

from fastapi import FastAPI, File, HTTPException, UploadFile

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")
log = logging.getLogger("echo-asr")

app = FastAPI(title="Echo ASR Service", version="1.6.0")

_model = None
_model_lock = threading.Lock()
_infer_lock = threading.Lock()
_model_id = os.getenv("SENSEVOICE_MODEL", "iic/SenseVoiceSmall")
_device = os.getenv("SENSEVOICE_DEVICE", "cpu")
_engine = "SenseVoiceSmall"
_TAG_RE = re.compile(r"<\|[^|]+\|>")
_MAX_BYTES = 25 * 1024 * 1024


def load_model() -> None:
    global _model
    if _model is not None:
        return
    with _model_lock:
        if _model is not None:
            return
        log.info("Loading %s on %s ...", _model_id, _device)
        t0 = time.perf_counter()
        from funasr import AutoModel

        _model = AutoModel(
            model=_model_id,
            trust_remote_code=False,
            disable_update=True,
            device=_device,
        )
        log.info("Model loaded in %.2fs", time.perf_counter() - t0)


@app.on_event("startup")
def startup_event() -> None:
    try:
        load_model()
    except Exception:  # keep health endpoint available and report the real error per request
        log.exception("Model failed to load at startup")


@app.get("/health")
def health() -> dict:
    return {
        "status": "UP" if _model is not None else "LOADING",
        "service": "echo-asr",
        "engine": _engine,
        "model": _model_id,
        "device": _device,
    }


def find_ffmpeg() -> Optional[str]:
    configured = os.getenv("FFMPEG_BIN")
    candidates = [
        configured,
        r"C:\Program Files\EVCapture\ffmpeg.exe",
        r"C:\ffmpeg\bin\ffmpeg.exe",
        shutil.which("ffmpeg"),
        "/usr/bin/ffmpeg",
        "/usr/local/bin/ffmpeg",
    ]
    for candidate in candidates:
        if candidate and Path(candidate).is_file():
            return candidate
    return None


def convert_to_wav(source: Path, target: Path) -> None:
    ffmpeg = find_ffmpeg()
    if ffmpeg is None:
        raise HTTPException(status_code=503, detail="服务器未找到 ffmpeg，无法解码音频")
    cmd = [
        ffmpeg, "-y", "-hide_banner", "-loglevel", "error",
        "-i", str(source), "-vn", "-ac", "1", "-ar", "16000",
        "-c:a", "pcm_s16le", str(target),
    ]
    try:
        proc = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=90)
    except subprocess.TimeoutExpired:
        raise HTTPException(status_code=422, detail="音频转码超时，请缩短录音后重试")
    if proc.returncode != 0 or not target.is_file() or target.stat().st_size < 100:
        log.warning("ffmpeg decode failed: %s", (proc.stderr or "")[-500:])
        raise HTTPException(status_code=422, detail="音频无法解码，请上传常见的 WAV、MP3、M4A、WebM 或 OGG 文件")


def wav_duration_ms(path: Path) -> int:
    with wave.open(str(path), "rb") as reader:
        frames = reader.getnframes()
        rate = reader.getframerate()
        return int(round(frames * 1000.0 / max(rate, 1)))


@app.post("/infer")
def infer(file: UploadFile = File(...)) -> dict:
    if _model is None:
        try:
            load_model()
        except Exception as exc:
            log.exception("Model unavailable")
            raise HTTPException(status_code=503, detail="语音模型尚未就绪：" + str(exc)[:160])
    suffix = Path(file.filename or "audio.webm").suffix.lower()
    if not re.fullmatch(r"\.[a-z0-9]{1,6}", suffix):
        suffix = ".webm"
    data = file.file.read(_MAX_BYTES + 1)
    if not data:
        raise HTTPException(status_code=400, detail="音频文件为空")
    if len(data) > _MAX_BYTES:
        raise HTTPException(status_code=413, detail="音频文件超过 25MB")

    temp_root = Path(os.getenv("ECHO_AI_TMP", tempfile.gettempdir()))
    temp_root.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="echo-asr-", dir=str(temp_root)) as tmp:
        source = Path(tmp) / ("input" + suffix)
        wav_path = Path(tmp) / "input16k.wav"
        source.write_bytes(data)
        try:
            convert_to_wav(source, wav_path)
            duration_ms = wav_duration_ms(wav_path)
            t0 = time.perf_counter()
            with _infer_lock:
                result = _model.generate(
                    input=[str(wav_path)],
                    cache={},
                    language="zh",
                    use_itn=True,
                    batch_size_s=120,
                    merge_vad=False,
                )
            elapsed_ms = int(round((time.perf_counter() - t0) * 1000))
            raw = ""
            if result:
                raw = result[0].get("text", "") or ""
            text = _TAG_RE.sub("", raw).strip()
            log.info("Transcribed %.1fs audio in %.2fs: %s", duration_ms / 1000, elapsed_ms / 1000, text[:60])
            return {
                "success": True,
                "text": text,
                "duration_ms": duration_ms,
                "elapsed_ms": elapsed_ms,
                "engine": _engine,
            }
        except HTTPException:
            raise
        except Exception as exc:
            log.exception("Inference failed")
            raise HTTPException(status_code=503, detail="语音识别失败：" + str(exc)[:160])
