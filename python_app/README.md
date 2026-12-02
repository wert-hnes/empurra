# EMPURRA — Python Edition (Android)

This is the Python/Kivy branch of EMPURRA. The original Kotlin starter is kept intact at the repository root; this implementation lives in `python_app/`.

## Current foundation

- Dark, mobile-first editor workspace
- Multi-track timeline: video, image, text, audio and effect tracks
- Media picker integration through Plyer
- Clip selection and project metadata
- Keyframe data attached to clips
- Interpolation choices: linear, ease-in, ease-out, ease-in-out and Bezier
- Per-clip speed control (0.25x–4x) stored as time-remap metadata
- Effect stack metadata (Glow, Blur, Color Grade, Vignette, Sharpen, RGB Split, Time Slice)
- Local `.emp` project save as JSON
- Playhead and timeline transport controls

## Important current limitations

This is the first Python APK foundation, not yet a full Alight Motion replacement. The preview is currently a monitor placeholder: media decoding, compositing, GPU effect rendering, audio waveform/mixing, frame-accurate time-remapping and final MP4 export still need to be implemented and tested on Android. Effect and keyframe settings are saved as project data, but are not yet rendered into the video.

## Build APK

The repository includes a GitHub Actions workflow:

1. Open the **Actions** tab in the repository.
2. Select **EMPURRA Python Android APK**.
3. Press **Run workflow** on branch `python-kivy-foundation`.
4. Wait for the build job to finish.
5. Download the `EMPURRA-python-debug-apk` artifact from the completed run and extract the APK.

A push to `python-kivy-foundation` that changes `python_app/**` also triggers the build automatically.

## Local build

Requires Linux, Java 17 and Buildozer:

```bash
cd python_app
python -m pip install buildozer "Cython==0.29.36"
buildozer android debug
```

The APK is written to `python_app/bin/`.


Build configuration pins Python 3.12.10 and Kivy 2.3.2 for the stable python-for-android master toolchain.
