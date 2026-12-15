# Mechanistic interpretability notebooks

Kotlin ports of experiments from [avbiswas/learn-mech-interp](https://github.com/avbiswas/learn-mech-interp) (MIT), running on SKaiNET and SKaiNET-transformers.

| Notebook | What it does | Original |
|---|---|---|
| `world-map-probe.ipynb` | Linear probe for latitude / longitude on Qwen3-0.6B: residual stream by layer against a random-init control, then attention and MLP outputs per block. Activations are read with forward hooks on the DSL network's named modules | `02-inside-the-transformer/09_world_map_probe.py` |

`cities.csv` (city, lat, lon) is the notebook's data. It is read with a relative path, so start Jupyter from this folder.

## Requirements

- **JDK 21 or newer** on `JAVA_HOME`.
- **8 GB of heap** for the kernel. The run holds about 5.7 GB with the model loaded.
- About 700 MB of disk in `~/.cache/skainet`. The first run downloads `Qwen3-0.6B-Q8_0.gguf` (640 MB) and four SKaiNET-transformers jars.
- [uv](https://docs.astral.sh/uv/) for the Jupyter route below.

## Run in Jupyter with uv

From this folder:

```bash
# 1. A virtual environment with Jupyter and the Kotlin kernel
uv venv
uv pip install kotlin-jupyter-kernel notebook

# 2. Activate it. The Kotlin kernel is started as `python -m run_kotlin_kernel`,
#    so `python` has to be this environment's interpreter.
source .venv/bin/activate

# 3. JVM settings for the kernel: heap, and the Vector API for the SIMD kernels
export KOTLIN_JUPYTER_JAVA_OPTS="-Xmx8g --add-modules jdk.incubator.vector"

# 4. Open the notebook, pick the "Kotlin" kernel if asked, and run all cells
jupyter notebook world-map-probe.ipynb
```

Prefer JupyterLab? Install `jupyterlab` instead of `notebook` in step 1 and start it with `jupyter lab`.

If `java -version` does not report 21 or newer, point `JAVA_HOME` at one before step 4. On macOS:

```bash
export JAVA_HOME="$(/usr/libexec/java_home -v 21)"      # or, for Homebrew: "$(brew --prefix openjdk@21)/libexec/openjdk.jdk/Contents/Home"
```

### Headless run

With the environment from steps 1 to 3 active:

```bash
jupyter nbconvert --to notebook --execute \
  --ExecutePreprocessor.timeout=1800 \
  --output executed.ipynb world-map-probe.ipynb
```

A full run takes about a minute once the model is cached.

## Run in IntelliJ IDEA (Kotlin Notebook)

Open the `.ipynb` and raise the kernel heap to 8 GB under *Settings → Tools → Kotlin Notebook* before running.

## Troubleshooting

| Symptom | Cause and fix |
|---|---|
| `java.lang.OutOfMemoryError: Java heap space` | `KOTLIN_JUPYTER_JAVA_OPTS` was not set in the shell that started Jupyter, or is below `-Xmx8g`. Set it and restart the kernel. |
| `No module named run_kotlin_kernel` when the kernel starts | Jupyter was started without activating `.venv`, so `python` resolves to a different interpreter. |
| `Dependency 'sk.ainet.core:skainet-lang-core:unspecified' was not resolved` | SKaiNET-transformers was requested by Maven coordinate. The Kotlin kernel cannot resolve it that way yet; keep the notebook's second dependency cell, which loads those jars by path. |
| `NoClassDefFoundError: sk/ainet/io/gguf/...` | The two dependency cells were run out of order. Restart the kernel and run from the top. |
| `Using incubator modules` warning, or no "SIMD-accelerated" line | Harmless. Without `--add-modules jdk.incubator.vector` the CPU backend falls back to scalar kernels and is slower. |
| `cities.csv` not found | The kernel's working directory is not this folder. Start Jupyter from here, or put the full path in `DataFrame.readCsv(...)`. |
| Download fails behind a proxy | Fetch the GGUF once with any tool; the notebook only needs it in `~/.cache/skainet`. A Hugging Face token is read from `HF_TOKEN` if set. |
