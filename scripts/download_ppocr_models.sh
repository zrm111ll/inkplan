#!/usr/bin/env bash
set -euo pipefail

# 下载免费开源（Apache-2.0）的 PP-OCRv4 中文端侧 ONNX 模型到 APK assets/ocr/ 目录。
# 下载后，PP-OCR 引擎将直接打包进 APK 中，100% 离线免费识别手写每日计划。
# 可选环境变量：
#   HF_BASE=https://hf-mirror.com/SWHL/RapidOCR/resolve/main   (国内镜像加速)
#   VARIANT=server                                             (下载高精度 server 版，体积较大)

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
OUT_DIR="$PROJECT_DIR/app/src/main/assets/ocr"

mkdir -p "$OUT_DIR"

HF_BASE="${HF_BASE:-https://huggingface.co/SWHL/RapidOCR/resolve/main}"
VARIANT="${VARIANT:-mobile}"

if [[ "$VARIANT" == "server" ]]; then
  DET_PATH="PP-OCRv4/ch_PP-OCRv4_det_server_infer.onnx"
  REC_PATH="PP-OCRv4/ch_PP-OCRv4_rec_server_infer.onnx"
else
  DET_PATH="PP-OCRv4/ch_PP-OCRv4_det_infer.onnx"
  REC_PATH="PP-OCRv4/ch_PP-OCRv4_rec_infer.onnx"
fi

KEYS_URL_PRIMARY="https://raw.githubusercontent.com/PaddlePaddle/PaddleOCR/main/ppocr/utils/ppocr_keys_v1.txt"
KEYS_URL_FALLBACK="https://gitee.com/paddlepaddle/PaddleOCR/raw/main/ppocr/utils/ppocr_keys_v1.txt"

download_with_fallback() {
  local target="$1"
  local url1="$2"
  local url2="${3:-}"
  local tmp="${target}.part"

  echo "Downloading -> $(basename "$target")"
  if curl -fL --retry 3 --connect-timeout 15 -o "$tmp" "$url1"; then
    mv "$tmp" "$target"
    return 0
  fi

  if [[ -n "$url2" ]]; then
    echo "Primary failed, trying fallback mirror..."
    if curl -fL --retry 3 --connect-timeout 15 -o "$tmp" "$url2"; then
      mv "$tmp" "$target"
      return 0
    fi
  fi

  rm -f "$tmp"
  echo "Failed to download $(basename "$target")" >&2
  return 1
}

download_with_fallback \
  "$OUT_DIR/det.onnx" \
  "$HF_BASE/$DET_PATH" \
  "https://hf-mirror.com/SWHL/RapidOCR/resolve/main/$DET_PATH"

download_with_fallback \
  "$OUT_DIR/rec.onnx" \
  "$HF_BASE/$REC_PATH" \
  "https://hf-mirror.com/SWHL/RapidOCR/resolve/main/$REC_PATH"

download_with_fallback \
  "$OUT_DIR/keys.txt" \
  "$KEYS_URL_PRIMARY" \
  "$KEYS_URL_FALLBACK"

echo ""
echo "Done! PP-OCR models are ready in: $OUT_DIR"
ls -lh "$OUT_DIR/det.onnx" "$OUT_DIR/rec.onnx" "$OUT_DIR/keys.txt"
