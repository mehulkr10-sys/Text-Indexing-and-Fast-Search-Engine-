"""Offline Vosk transcription. A newline on stdin stops the microphone."""
import argparse
import json
import queue
import sys
import threading


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--model", required=True)
    parser.add_argument("--device", type=int)
    args = parser.parse_args()
    import sounddevice as sd
    from vosk import KaldiRecognizer, Model

    rate = int(sd.query_devices(args.device, "input")["default_samplerate"])
    recognizer = KaldiRecognizer(Model(args.model), rate)
    frames = queue.Queue(maxsize=32)
    stopped = threading.Event()

    def stop_on_input():
        sys.stdin.readline()
        stopped.set()

    def receive(data, count, clock, status):
        try:
            frames.put_nowait(bytes(data))
        except queue.Full:
            pass

    threading.Thread(target=stop_on_input, daemon=True).start()
    with sd.RawInputStream(samplerate=rate, device=args.device, channels=1,
                           dtype="int16", blocksize=4000, callback=receive):
        while not stopped.is_set():
            try:
                block = frames.get(timeout=0.2)
            except queue.Empty:
                continue
            if recognizer.AcceptWaveform(block):
                print(recognizer.Result().replace("\n", " "), flush=True)
            else:
                print(recognizer.PartialResult().replace("\n", " "), flush=True)
        print(recognizer.FinalResult().replace("\n", " "), flush=True)


if __name__ == "__main__":
    try:
        main()
    except Exception as error:
        print(json.dumps({"error": str(error)}), flush=True)
        sys.exit(1)
