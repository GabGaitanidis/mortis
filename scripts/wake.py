import os
import sys
from pathlib import Path

os.environ["OMP_NUM_THREADS"] = "1"

from openwakeword.model import Model
import sounddevice as sd
from env_utils import load_env

load_env()

MODEL_PATH = Path(os.getenv("MORTIS_WAKEWORD_MODEL_PATH", "")).expanduser()
WAKEWORD_NAME = os.getenv("MORTIS_WAKEWORD_NAME", "hey_mortis")

def wait_for_wake_word(model):
    samplerate = 16000
    blocksize = 4000
    detected = False

    def callback(indata, frames, time, status):
        nonlocal detected
        audio = indata[:, 0]
        prediction = model.predict(audio)
        for wakeword, score in prediction.items():
            if score > 0.5 and wakeword == WAKEWORD_NAME:
                detected = True
                raise sd.CallbackStop

    try:
        with sd.InputStream(samplerate=samplerate, channels=1, dtype="int16",
                             blocksize=blocksize, callback=callback):
            while not detected:
                sd.sleep(100)
    except sd.CallbackStop:
        pass
    sd.stop()

def main():
    if not MODEL_PATH.is_file():
        raise FileNotFoundError(
            "Wake-word model not found. Set MORTIS_WAKEWORD_MODEL_PATH to its file path."
        )
    model = Model(wakeword_model_paths=[str(MODEL_PATH)])
    print("READY", flush=True)

    for line in sys.stdin:
        cmd = line.strip()
        if cmd == "__EXIT__":
            break
        if cmd == "listen":
            model.reset()  
            wait_for_wake_word(model)
            print("detected", flush=True)

if __name__ == "__main__":
    main()