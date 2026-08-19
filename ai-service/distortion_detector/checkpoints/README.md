# Distortion checkpoint injection

Place the existing `distortion.pt` checkpoint here at deploy time or set `DISTORTION_CKPT` to an external path. If it is absent, the service still starts, `/health` reports `distortionReady: false`, and `/distortion/detect` returns 503.

This is the preserved room-photo distortion detector. PETJARI does not claim or introduce a pet computer-vision model.
