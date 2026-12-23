#!/usr/bin/env bash
set -euo pipefail
package=com.personal.moneybook
[[ "$(adb get-serialno)" == emulator-* ]]
[[ -z "$(adb shell pm list packages "$package")" ]]
adb shell wm size 1080x2340
adb shell wm density 400
adb shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural
adb install -t app/build/outputs/apk/debug/app-debug.apk
adb install -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
mkdir -p evidence
run_test() {
  adb shell am instrument -w -e class "$package.ChartLifecycleTest#$1" "$package.test/androidx.test.runner.AndroidJUnitRunner" | tee "evidence/$1.txt"
  grep -F 'OK (1 test)' "evidence/$1.txt"
}
run_test rapidExit
adb exec-out run-as "$package" cat files/stress.csv > evidence/stress.csv
run_test video
adb exec-out run-as "$package" cat files/video.csv > evidence/video.csv
adb exec-out run-as "$package" tar -C files -cf - frames > "$RUNNER_TEMP/frames.tar"
tar -xf "$RUNNER_TEMP/frames.tar" -C "$RUNNER_TEMP"
python3 - <<'PY'
import os, pathlib, shutil, subprocess
root = pathlib.Path(os.environ["RUNNER_TEMP"])
frames = sorted((root/"frames").glob("*.jpg"),key=lambda p:int(p.stem))
assert len(frames) >= 50
times = [int(p.stem) for p in frames]
with (root/"movie.txt").open("w") as out:
    for i,frame in enumerate(frames):
        print("file frames/"+frame.name,file=out)
        if i+1<len(frames):
            print(f"duration {(times[i+1]-times[i])/1e9:.9f}",file=out)
pathlib.Path("evidence/times.csv").write_text("elapsedNs\n"+"".join(f"{t-times[0]}\n" for t in times))
ffmpeg = shutil.which("ffmpeg")
if not ffmpeg:
    import imageio_ffmpeg
    ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
subprocess.run([ffmpeg,"-loglevel","error","-f","concat","-i",str(root/"movie.txt"),"-fps_mode","vfr","-pix_fmt","yuv420p","-c:v","libx264","-crf","17","-preset","veryfast","-movflags","+faststart","evidence/charts.mp4"],check=True)
print("实际采集",len(frames),"帧，秒数",(times[-1]-times[0])/1e9)
PY
test "$(stat -c %s evidence/charts.mp4)" -gt 50000
