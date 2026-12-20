"""Build disposable diagnostics from a clean Git revision. Never edit the installed Eisen package."""
from pathlib import Path
import os
import subprocess
import sys
import tempfile

mode = sys.argv[1]
revision = sys.argv[2] if len(sys.argv) > 2 else 'HEAD'
assert mode in ('life', 'frames', 'counts', 'storage')
root = Path(subprocess.check_output(['git', 'rev-parse', '--show-toplevel'], text=True).strip())
out = Path(tempfile.mkdtemp(prefix='eisen-' + mode))
print(out, flush=True)
subprocess.run(['git', 'archive', revision, 'apps/android', 'apps/web/src/assets'], cwd=root,
               stdout=(out / 'src.tar').open('wb'), check=True)
subprocess.run(['tar', 'xf', 'src.tar'], cwd=out, check=True)
(out / 'src.tar').unlink()
android = out / 'apps/android'
main = android / 'app/src/main'
src = main / 'kotlin/io/github/alexanderop/eisen'

def edit(file, before, after):
    text = file.read_text()
    assert text.count(before) == 1, before
    file.write_text(text.replace(before, after))

gradle = android / 'app/build.gradle.kts'
edit(gradle, 'applicationId = "io.github.alexanderop.eisen"', f'applicationId = "io.github.alexanderop.eisen.probe.{mode}"')
edit(gradle, 'commandLine("git", "rev-parse", "--short", "HEAD")', 'commandLine("echo", "probe")')
activity = src / 'MainActivity.kt'
runtime = src / 'app/runtime/Eisen.kt'
edit(runtime, 'Cues.play(app, cmd.cue)', 'android.util.Log.i("Epic", "muted cue ${cmd.cue}")')
edit(runtime, 'Cues.vibrate(app, cmd.pattern)', 'android.util.Log.i("Epic", "muted vibration")')
if mode == 'storage':
    scripts = root / 'apps/android/scripts'
    for file in [scripts / 'storage/StorageProbe.kt', scripts / 'epic/UiProbe.kt']:
        (src / 'app/runtime' / file.name).write_text(file.read_text())
    edit(activity, 'import android.Manifest', 'import android.Manifest\nimport io.github.alexanderop.eisen.app.runtime.measureStorageUi')
    edit(activity, 'Eisen.begin(applicationContext)', 'Eisen.begin(applicationContext)\n        measureStorageUi()')
else:
    begin = 'Eisen.begin(applicationContext)'
    edit(activity, begin, '''
        val fresh = !File(filesDir, "eisen.json").exists()
        Eisen.begin(applicationContext)
        android.util.Log.i("Epic", "activity restored=${savedInstanceState != null}")
        if (fresh) {
            Eisen.dispatch(Msg.Routines.Select("A"))
            Eisen.dispatch(Msg.Workout(io.github.alexanderop.eisen.app.elm.WorkoutEvent.Start))
        }
''' + ('''
        if (fresh) window.decorView.postDelayed({
            Eisen.dispatch(Msg.Workout(io.github.alexanderop.eisen.app.elm.WorkoutEvent.TapSet(0, 0)))
            window.decorView.postDelayed({ recreate() }, 3000)
        }, 3000)
''' if mode == 'life' else ''))
if mode == 'life':
    edit(activity, '        super.onStop()', '''        super.onStop()
        if (!isChangingConfigurations && !isFinishing) {
            window.decorView.postDelayed({
                if (!hasWindowFocus()) android.os.Process.killProcess(android.os.Process.myPid())
            }, 1200)
        }''')
    edit(runtime, 'model = updated\n                runCommands(cmds)', '''model = updated
                android.util.Log.i("Epic", "now=$now end=${model.rest?.endsAt} sets=${model.state.active?.exercises?.flatMap { it.sets }?.count { it != null }} open=${model.nav.workoutOpen} msg=$next".take(150))
                runCommands(cmds)''')
if mode == 'counts':
    ui = src / 'feature/workout/ui'
    for name, function in [('WorkoutScreen', 'WorkoutScreen'), ('WorkoutScreen', 'ModeSwitch'),
                           ('ExerciseCards', 'ExerciseCard'), ('ExerciseCards', 'SetsGrid'),
                           ('RestTimerBar', 'RestBand')]:
        file = ui / (name + '.kt')
        text = file.read_text()
        pos = text.index(') {', text.index('fun ' + function + '(')) + 3
        file.write_text(text[:pos] + '\n    androidx.compose.runtime.SideEffect { android.util.Log.i("Recompose", "' + function + '") }' + text[pos:])
env = {k: v for k, v in os.environ.items() if not k.startswith('EISEN_KEY')}
subprocess.run(['./gradlew', 'assembleRelease', '--console=plain', '-q'], cwd=android, env=env, check=True)
print(android / 'app/build/outputs/apk/release/app-release.apk')
