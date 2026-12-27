The "Hey Jarvis" listener uses models from openWakeWord (https://github.com/dscripka/openWakeWord) by David Scripka,
licensed CC BY-NC-SA 4.0 (non-commercial). They are used unchanged. The speech embedding model comes from Google (Apache 2.0).
ONNX Runtime is by Microsoft (MIT).

`jarvis.onnx` was trained for this project on top of the openWakeWord sound models, with made-up voices from Piper (LibriTTS-R, VCTK and L2-ARCTIC) and real speech from Google's FLEURS (CC BY 4.0) as examples of what to ignore. Non-commercial use only, like the models it builds on.

Jarvis's own brain is Gemma 4 E2B by Google (Apache 2.0), in the form published by the LiteRT community on Hugging Face. It is not in this repo or in the app: the tablet downloads it only when you ask for it. It runs on LiteRT-LM by Google (Apache 2.0), and Gson by Google (Apache 2.0) is used to read its answers.
