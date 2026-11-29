# NDK crash symbolication demo

A small Compose app with a C++ "record parser" that crashes with a
native SIGSEGV. It shows what a native crash looks like when the
shipped library is stripped, and how to get function names and
line numbers back.

## What breaks

`app/src/main/cpp/record_parser.cpp` reads through a checksum table
pointer that was never initialized. The read faults inside
`read_checksum`, called from `decode_header` and `parse_record`.

The library is built with `-fvisibility=hidden`, like most release
native code, and AGP strips the `.so` it packages into the APK. So
the tombstone written on the device only has a pc offset and a
BuildId for the app's internal frames. The exported JNI entry point
may still show its name, because it stays in the dynamic symbol table.

On relaunch, the app reads its own tombstone with
`ActivityManager.getHistoricalProcessExitReasons()` and
`ApplicationExitInfo.getTraceInputStream()`. From API 31 the stream
holds the tombstone protobuf (AOSP `debuggerd/proto/tombstone.proto`).
The app shows the crashing thread's frames exactly as recorded.

## Flavors

| Flavor | `ndk.debugSymbolLevel` | Release bundle |
|---|---|---|
| `broken` | `NONE` | No native debug metadata. Play Console cannot symbolicate. |
| `fixed` | `FULL` | Debug info and symbol tables packed into the bundle. |

Both flavors run the same native code and produce the same raw
tombstone on the device. The fix is applied off-device: Play Console
uses the uploaded symbols, and `ndk-stack` uses the unstripped
libraries on your machine.

Note: on this project's AGP 9.5.2, leaving `debugSymbolLevel` unset
still extracted symbol tables for release
(`extractBrokenReleaseNativeSymbolTables` ran). The DSL reference says
the default is `none`. The broken flavor sets `NONE` explicitly so its
behaviour doesn't depend on that default.

## Reproduce

```
./gradlew assembleBrokenDebug assembleFixedDebug
adb install -r app/build/outputs/apk/broken/debug/app-broken-debug.apk
```

1. Open "NDK crash (broken)" and tap **Parse record (native)**.
   The process dies.
2. Open it again and tap **Show last native crash**. The app's frames
   read `?? no symbol`. The card at the bottom reads `NONE`.

Needs an API 31+ device or emulator for the tombstone view. On API 29
and 30 the app shows only the system's exit description.

## Run the fix

Install the `fixed` APK and repeat the steps. The device view is the
same, and the symbols card reads `FULL`.

Symbolicate locally with ndk-stack:

```
bash scripts/symbolicate.sh arm64-v8a Debug
```

The script pipes `adb logcat -b crash -d` into
`$ANDROID_HOME/ndk/28.2.13676358/ndk-stack -sym <dir>`, where `<dir>`
is `app/build/intermediates/cxx/<build-type>/<hash>/obj/<abi>`, the
unstripped libraries from this build. Pass `x86_64` on an x86_64
emulator. The build must match the installed APK, because frames are
matched to libraries by BuildId.

To see the Play-side artifact:

```
./gradlew bundleFixedRelease
```

The debug metadata is packed into the `.aab`. For APK builds, AGP
writes `app/build/outputs/native-debug-symbols/<variant>/native-debug-symbols.zip`
for manual upload in Play Console.

## Sources

- https://developer.android.com/build/include-native-symbols
- https://developer.android.com/reference/tools/gradle-api/9.0/com/android/build/api/dsl/Ndk
- https://developer.android.com/ndk/guides/ndk-stack
- https://developer.android.com/reference/android/app/ApplicationExitInfo
- https://support.google.com/googleplay/android-developer/answer/9848633
- https://source.android.com/docs/core/tests/debug/native-crash
