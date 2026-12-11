import json
import os
import re
import subprocess
from typing import Dict, List, Optional

from .models import ModelOption

VALID_REASONING_EFFORTS = {"none", "minimal", "low", "medium", "high", "xhigh", "max", "ultra"}
STANDARD_CONTEXT_PRESETS = [65536, 131072, 262144, 524288, 1048576]


def normalize_reasoning_key(model_id: str) -> str:
    clean = model_id
    for prefix in ("gemini/", "google/", "vllm/", "vllm-solo/", "openrouter/", "opencode-go/"):
        if clean.startswith(prefix):
            clean = clean[len(prefix):]
            break
    return clean.replace(".", "-").replace("/", "-")


def read_hermes_settings() -> Dict[str, object]:
    cfg_path = os.path.expanduser(os.environ.get("HERMES_CONFIG_YAML", "~/.hermes/config.yaml"))
    base_urls: List[str] = []
    default_model = ""
    config_context_length: Optional[int] = None
    global_reasoning = ""
    reasoning_overrides: Dict[str, str] = {}

    if os.path.isfile(cfg_path):
        try:
            text = open(cfg_path, "r", encoding="utf-8", errors="replace").read()
            section = ""
            in_overrides = False
            for line in text.splitlines():
                stripped = line.strip()
                if not stripped or stripped.startswith("#"):
                    continue
                if line and not line[0].isspace() and ":" in line:
                    section = line.split(":", 1)[0].strip()
                    in_overrides = False
                    continue
                if section == "model":
                    if stripped.startswith("base_url:"):
                        val = stripped.split(":", 1)[1].split("#", 1)[0].strip().strip("\"'")
                        if val:
                            base_urls.append(val.rstrip("/"))
                    elif stripped.startswith("default:") and not default_model:
                        val = stripped.split(":", 1)[1].split("#", 1)[0].strip().strip("\"'")
                        if val:
                            default_model = val
                    elif stripped.startswith("context_length:"):
                        val = stripped.split(":", 1)[1].split("#", 1)[0].strip().strip("\"'")
                        if val.isdigit():
                            config_context_length = int(val)
                elif section == "agent":
                    if stripped.startswith("reasoning_overrides:"):
                        in_overrides = True
                        continue
                    if in_overrides:
                        if line.startswith("    ") and ":" in stripped:
                            k, v = stripped.split(":", 1)
                            k_norm = k.strip().strip("\"'").replace(".", "-").replace("/", "-")
                            v_clean = v.split("#", 1)[0].strip().strip("\"'")
                            if k_norm and v_clean:
                                reasoning_overrides[k_norm] = v_clean
                            continue
                        in_overrides = False
                    if stripped.startswith("reasoning_effort:"):
                        val = stripped.split(":", 1)[1].split("#", 1)[0].strip().strip("\"'")
                        if val:
                            global_reasoning = val
        except Exception:
            pass

    model_contexts: Dict[str, int] = {}
    ctx_json_path = os.path.expanduser(
        os.environ.get("HERMES_MODEL_CONTEXTS_JSON", "~/.hermes/model_contexts.json")
    )
    if os.path.isfile(ctx_json_path):
        try:
            raw = json.loads(open(ctx_json_path, "r", encoding="utf-8", errors="replace").read())
            if isinstance(raw, dict):
                for k, v in raw.items():
                    if isinstance(v, int) and not isinstance(v, bool) and v > 0:
                        model_contexts[str(k)] = v
        except Exception:
            pass

    recipe_max_map: Dict[str, int] = {}
    reg_path = os.environ.get(
        "MODEL_REGISTRY_FILE",
        os.path.expanduser("~/workspace/system-ops/model_registry.sh"),
    )
    recipe_dir = os.path.expanduser(
        os.environ.get("HERMES_RECIPE_DIR", "~/workspace/spark-vllm-docker/recipes")
    )
    if os.path.isfile(reg_path) and os.path.isdir(recipe_dir):
        try:
            reg_text = open(reg_path, "r", encoding="utf-8", errors="replace").read()
            for m_id, recipe_name in re.findall(
                r'VLLM_(?:CLUSTER|CLUSTER3|SOLO)_MODELS\["([^"]+)"\]="([^"]+)"', reg_text
            ):
                rfile = os.path.join(recipe_dir, f"{recipe_name}.yaml")
                if os.path.isfile(rfile):
                    for rline in open(rfile, "r", encoding="utf-8", errors="replace"):
                        m_len = re.match(r"^\s*max_model_len:\s*[\"']?(\d+)[\"']?", rline)
                        if m_len:
                            recipe_max_map[m_id] = int(m_len.group(1))
                            break
        except Exception:
            pass

    return {
        "base_urls": base_urls,
        "default_model": default_model,
        "config_context_length": config_context_length,
        "global_reasoning": global_reasoning,
        "reasoning_overrides": reasoning_overrides,
        "model_contexts": model_contexts,
        "recipe_max_map": recipe_max_map,
    }


def apply_hermes_context_length(bin_path: str, model_clean: str, context_length: int) -> None:
    settings = read_hermes_settings()
    default_model = str(settings.get("default_model") or "")
    target_key = model_clean or default_model

    ctx_json_path = os.path.expanduser(
        os.environ.get("HERMES_MODEL_CONTEXTS_JSON", "~/.hermes/model_contexts.json")
    )
    if target_key:
        try:
            parent = os.path.dirname(ctx_json_path)
            if parent and os.path.isdir(parent):
                data: Dict[str, int] = {}
                if os.path.isfile(ctx_json_path):
                    raw = json.loads(open(ctx_json_path, "r", encoding="utf-8", errors="replace").read())
                    if isinstance(raw, dict):
                        data = raw
                data[target_key] = context_length
                with open(ctx_json_path, "w", encoding="utf-8") as f:
                    json.dump(data, f, indent=2, ensure_ascii=False)
        except Exception:
            pass

    is_default_target = (
        not model_clean
        or (
            bool(default_model)
            and (
                model_clean == default_model
                or model_clean.endswith(default_model)
                or default_model.endswith(model_clean)
            )
        )
    )
    if is_default_target:
        try:
            subprocess.run(
                [bin_path, "config", "set", "model.context_length", str(context_length)],
                capture_output=True,
                text=True,
                timeout=3,
                check=False,
            )
        except Exception:
            pass


def build_hermes_model_option(model_id: str, label: str, settings: Dict[str, object]) -> ModelOption:
    low = model_id.lower()
    recipe_max_map: Dict[str, int] = settings.get("recipe_max_map", {})  # type: ignore[assignment]
    model_contexts: Dict[str, int] = settings.get("model_contexts", {})  # type: ignore[assignment]
    default_model = str(settings.get("default_model") or "")
    config_ctx = settings.get("config_context_length")
    reasoning_overrides: Dict[str, str] = settings.get("reasoning_overrides", {})  # type: ignore[assignment]
    global_reasoning = str(settings.get("global_reasoning") or "")

    if low.startswith("gemini/") or low.startswith("google/"):
        max_ctx = 1048576
    elif "glm-5.3-flash" in low:
        max_ctx = 524288
    elif "qwen3.8-flash" in low:
        max_ctx = 262144
    elif "deepseek" in low or "glm-5.2" in low:
        max_ctx = 131072
    elif model_id in recipe_max_map:
        max_ctx = recipe_max_map[model_id]
    else:
        max_ctx = 131072

    if model_id in model_contexts:
        def_ctx = model_contexts[model_id]
    elif isinstance(config_ctx, int) and config_ctx > 0 and default_model and (
        model_id == default_model or default_model in model_id
    ):
        def_ctx = config_ctx
    elif model_id in recipe_max_map:
        def_ctx = recipe_max_map[model_id]
    elif low.startswith("gemini/") or low.startswith("google/"):
        def_ctx = 262144
    else:
        def_ctx = 131072

    ctx_opts = sorted({c for c in STANDARD_CONTEXT_PRESETS if c <= max_ctx} | {def_ctx, max_ctx})

    if "qwen" in low:
        r_opts = ["none", "low", "medium", "xhigh"]
    elif "glm" in low or "deepseek" in low or low.startswith("gemini/") or low.startswith("google/"):
        r_opts = ["none", "low", "medium", "high"]
    else:
        r_opts = ["none", "low", "medium", "high", "xhigh"]

    norm_key = normalize_reasoning_key(model_id)
    def_r = ""
    if norm_key in reasoning_overrides:
        def_r = reasoning_overrides[norm_key]
    else:
        for k, v in reasoning_overrides.items():
            if k in norm_key or norm_key in k:
                def_r = v
                break
    if not def_r:
        def_r = global_reasoning or "medium"
    if def_r not in r_opts:
        r_opts = r_opts + [def_r]

    return ModelOption(
        id=model_id,
        label=label,
        default_context_length=def_ctx,
        max_context_length=max_ctx,
        context_options=ctx_opts,
        default_reasoning=def_r,
        reasoning_options=r_opts,
    )