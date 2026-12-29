from __future__ import annotations

import os
import platform
from pathlib import Path


def config_directory() -> Path:
    override = os.environ.get("MORTIS_CONFIG_DIR")
    if override:
        return Path(override).expanduser()

    system = platform.system()
    if system == "Windows":
        return Path(os.environ.get("APPDATA", Path.home() / "AppData" / "Roaming")) / "Mortis"
    if system == "Darwin":
        return Path.home() / "Library" / "Application Support" / "Mortis"

    xdg_config_home = os.environ.get("XDG_CONFIG_HOME")
    if xdg_config_home:
        return Path(xdg_config_home) / "mortis"
    return Path.home() / ".config" / "mortis"


def data_directory() -> Path:
    override = os.environ.get("MORTIS_DATA_DIR")
    if override:
        return Path(override).expanduser()

    system = platform.system()
    if system == "Windows":
        return Path(os.environ.get("LOCALAPPDATA", Path.home() / "AppData" / "Local")) / "Mortis"
    if system == "Darwin":
        return Path.home() / "Library" / "Application Support" / "Mortis"

    xdg_data_home = os.environ.get("XDG_DATA_HOME")
    if xdg_data_home:
        return Path(xdg_data_home) / "mortis"
    return Path.home() / ".local" / "share" / "mortis"


def load_env(env_path: str | None = None) -> None:
    if env_path:
        paths = [Path(env_path)]
    else:
        paths = [
            Path.cwd() / ".env",
            config_directory() / ".env",
            Path(__file__).resolve().parent.parent / ".env",
        ]

    visited: set[Path] = set()
    for path in paths:
        path = path.expanduser().resolve()
        if path in visited or not path.is_file():
            continue
        visited.add(path)
        for raw_line in path.read_text().splitlines():
            line = raw_line.strip()
            if not line or line.startswith("#") or "=" not in line:
                continue
            key, value = line.split("=", 1)
            key = key.strip()
            value = value.strip().strip('"').strip("'")
            os.environ.setdefault(key, value)
