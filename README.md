# Mortis

Mortis is a Java desktop assistant. Text mode needs Java 21 and a Groq API key; Python, audio hardware, and speech models are only needed for voice mode.

## Quick start

1. Install a JDK 21 or newer. Maven is not required; the repository includes the Maven Wrapper.
2. Copy `.env.example` to `.env` in the project directory and set `GROQ_API_KEY` to your Groq API key.
3. Start the terminal experience:

   ```sh
   ./mvnw -B compile exec:java -Dexec.args=--textConsole
   ```

   On Windows PowerShell:

   ```powershell
   .\mvnw.cmd -B compile exec:java "-Dexec.args=--textConsole"
   ```

Type a request and press Enter; type `exit` to quit. To open the JavaFX text window, replace `--textConsole` with `--text`. Both text modes work without Python, a microphone, a speaker, or Calendar credentials.

## Configuration and data

Mortis reads environment variables first, then `.env` from the current directory or the platform's Mortis configuration directory. Do not commit `.env` or put API keys in source code.

| Platform | Configuration directory | Data directory |
| --- | --- | --- |
| macOS | `~/Library/Application Support/Mortis` | `~/Library/Application Support/Mortis` |
| Windows | `%APPDATA%\Mortis` | `%LOCALAPPDATA%\Mortis` |
| Linux | `${XDG_CONFIG_HOME:-~/.config}/mortis` | `${XDG_DATA_HOME:-~/.local/share}/mortis` |

Mortis stores its profile, activity log, and diary database there automatically. Override their locations with `PROFILE_PATH`, `MEMORY_FILE`, and `DIARY_DB_PATH`, or set `MORTIS_DATA_DIR` to change the default data directory. You can set `MORTIS_CONFIG_DIR` in the process environment to override the configuration directory.

## Personality and memory

On its first AI request, Mortis creates `character.md` in the configuration directory. Edit it to change Mortis's tone, humor, priorities, and how directly it pushes back. Set `MORTIS_CHARACTER_FILE` to use a different file. Changes are read on the next request.

The editable `profile.json` in the data directory is included in every request. To seed it interactively, ask Mortis to **interview me**; it asks about your name, projects, goals, routines, important people, and communication preferences. You can answer **skip** to any question or say **cancel interview**. Ask **what do you know about me?** to review the profile and recent diary entries. Ask Mortis to forget a specific fact or diary entry to remove it.

Mortis keeps dated diary entries in `diary.sqlite` in the data directory. It retrieves up to five keyword-relevant entries before responding. Durable profile facts and meaningful, directly stated experiences can be saved by the same planning response; this deliberately avoids a second extraction request on every turn. Exact duplicate entries share a row while repeated mentions are counted, and only explicitly time-limited entries expire. The profile, character, and relevant diary context are sent to the configured Groq API when Mortis answers; the files themselves are stored locally. Do not put secrets in the profile or diary.

For short-term follow-ups, Mortis keeps the last six user/assistant exchanges and recent file actions in RAM while the app is open. This lets a request like "remove that line" refer to the script just created, including across voice wake-word sessions. For an explicit edit, a bounded file-edit agent reads the target, re-evaluates the request against the actual contents, asks if the intent is ambiguous, then makes at most one atomic write and reads it back to verify. A failed, oversized, or conflicting edit is not written. Edits use an additional Groq request, and the complete file contents are sent to Groq for the edit; the short-term conversation turns are not written to the diary.

Two optional background features run only while Mortis is open:

- `MORTIS_NIGHTLY_REFLECTION_ENABLED=true` runs at 3:00 a.m. local time. It removes expired diary entries and may add a concise recurring pattern to the profile when multiple entries support it. It does not delete non-expired memories. When there are diary entries to review, it uses one Groq request that night.
- `MORTIS_INITIATIVE_ENABLED=true` checks Google Calendar every five minutes and gives at most three reminders per day for timed events starting within 15 minutes. It may include one related diary entry. It only reads events and makes no calendar changes; it requires Calendar credentials and authorization. Both background features are off by default.

Mortis asks for a clear **yes** before deleting a file or writing to the calendar, and **no** cancels. While it is waiting for confirmation, other requests are paused. File operations are confined to the Desktop folder.

## Desktop app

From a source checkout, start the desktop window with:

```sh
`./mvnw -B compile exec:java -Dexec.args=--text`
```

On Windows PowerShell:

```powershell
.\mvnw.cmd -B compile exec:java "-Dexec.args=--text"
```

Type a request in the window and click **Send** or press Enter. Mortis shows the action result in the window. This uses the same assistant and actions as `--textConsole`; it is text-based and does not need a microphone or Python. An installed app also opens this window by default.

The desktop app does not have an API-key settings screen yet. Create a `.env` file containing:

```dotenv
GROQ_API_KEY=your_groq_api_key
```

For development, place it in the project directory. For an installed app, place it in the platform configuration directory listed above (create the directory if needed). Mortis defaults to `openai/gpt-oss-120b`; set `GROQ_MODEL` in the same file to choose a different model your Groq account can access. Restart Mortis after changing the configuration. The file stores the key as plain text, so keep it private and never commit it.

## Voice mode (optional)

Voice mode uses Python 3.10 or newer, the helpers under `scripts/`, a working microphone, and a wake-word model. From the project root, create a virtual environment and install the optional dependencies:

```sh
python3 -m venv .venv
source .venv/bin/activate
pip install -r scripts/requirements-voice.txt
```

On Windows, create the environment with `py -3 -m venv .venv`, activate with `.venv\Scripts\activate`, and install dependencies with `python -m pip install -r scripts/requirements-voice.txt`. Install a Piper voice model and set `MORTIS_PIPER_VOICE_PATH`. Set `MORTIS_WAKEWORD_MODEL_PATH` to a compatible wake-word `.onnx` model and `MORTIS_PYTHON_EXECUTABLE` to the virtual environment's Python executable. The output helper uses `afplay` on macOS, Windows' built-in WAV player on Windows, and `paplay` or `aplay` on Linux.

Start voice mode explicitly with:

```sh
./mvnw -B compile exec:java -Dexec.args=--voice
```

Voice setup is platform-dependent; text mode remains available if any audio dependency is missing.

## Google Calendar (optional)

To enable Calendar actions, create Google OAuth desktop credentials and set `CREDENTIALS_FILE_PATH` to the credentials JSON file. Mortis requests authorization only when a Calendar action is used; access tokens are stored in its data directory (or the directory selected by `GOOGLE_TOKENS_PATH`). Without credentials, the rest of the app starts normally.

## Build and desktop packages

Build and verify the project with:

```sh
./mvnw -B clean verify
```

The GitHub Actions workflow builds a native `jpackage` installer for macOS (`.dmg`), Windows (`.msi`), and Linux (`.deb`). The installed app opens in GUI text mode by default, so it does not require Python or audio setup to start. Configure `GROQ_API_KEY` in the platform configuration `.env` file before the first request.