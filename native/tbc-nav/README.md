# tbcnav (optional)

Detour JNI used by `org.tbc.world.mmap.DetourNative`. CI compiles Java without this library.

```
cmake -S native/tbc-nav -B native/tbc-nav/build
cmake --build native/tbc-nav/build
```

`build.bat` and the launcher pass `-Djava.library.path=native/tbc-nav`. CMake writes `tbcnav.dll` there (no `lib` prefix). `mmap.enabled` + DataDir `mmaps/` then uses Detour. Without the native lib, PathFinder shortcuts (in-memory) or returns NOPATH when mesh is required.
