from piper.voice import PiperVoice
import wave
import subprocess
import os
import platform
import shutil
import sys
from pathlib import Path
from env_utils import data_directory, load_env

load_env()

voice = PiperVoice.load(
    os.getenv("MORTIS_PIPER_VOICE_PATH", str(Path.home() / "piper-voices" / "en_US-lessac-medium.onnx"))
)

AUDIO_PATH = Path(os.getenv(
    "MORTIS_ANSWER_AUDIO_PATH", str(data_directory() / "mortisAnswer.wav")
))


def play_audio(audio_path):
    system = platform.system()
    if system == "Windows":
        import winsound

        winsound.PlaySound(str(audio_path), winsound.SND_FILENAME)
        return

    candidates = ["afplay"] if system == "Darwin" else ["paplay", "aplay"]
    player = None
    for candidate in candidates:
        player = shutil.which(candidate)
        if player:
            break
    if player is None:
        raise RuntimeError(
            f"No supported audio player found. Install one of: {', '.join(candidates)}."
        )
    subprocess.run([player, str(audio_path)], check=True)

def speak(text):
    if not text:
        return

    AUDIO_PATH.parent.mkdir(parents=True, exist_ok=True)
    with wave.open(str(AUDIO_PATH), "wb") as wav_file:
        wav_file.setnchannels(1)
        wav_file.setsampwidth(2)
        wav_file.setframerate(voice.config.sample_rate)

        for chunk in voice.synthesize(text):
            wav_file.writeframes(chunk.audio_int16_bytes)

    play_audio(AUDIO_PATH)

def main():
    print("READY", flush=True)  

    for line in sys.stdin:
        text = line.strip()
        if not text:
            continue
        if text == "__EXIT__":
            break

        try:
            speak(text)
            print("DONE", flush=True)
        except Exception as e:
            print(f"ERROR: {e}".replace("\n", " "), flush=True) 

    if AUDIO_PATH.exists():
        AUDIO_PATH.unlink()

if __name__ == "__main__":
    main()