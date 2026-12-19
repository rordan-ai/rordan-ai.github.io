#!/bin/bash
set -euo pipefail
base="$(cd "$(dirname "$0")" && pwd)"
mkdir -p "$1" heb
for f in config.json model.safetensors vocab.json README.md; do
    curl -fLsS --retry 2 "https://huggingface.co/facebook/mms-tts-heb/resolve/28f1fce7cf56b2a3a56e19a4a1405ed70b454853/$f" -o "heb/$f"
done
echo "8092dbe349ccf698f4d3528656567023ac33537d5becdae07eca0dc32d6431f2  heb/model.safetensors" | sha256sum -c -
python3.11 -m venv voice-env
voice-env/bin/pip install --index-url https://download.pytorch.org/whl/cpu torch==2.6.0+cpu
voice-env/bin/pip install transformers==4.49.0 numpy==1.26.4 onnx==1.17.0 onnxruntime==1.21.0
voice-env/bin/python "$base/export.py"
voice-env/bin/python "$base/pack.py"
cp hebrew.onnx heb/README.md heb/vocab.json "$1/"
curl -fsSL https://raw.githubusercontent.com/microsoft/onnxruntime/v1.22.0/LICENSE -o "$1/onnxruntime-LICENSE.txt"
