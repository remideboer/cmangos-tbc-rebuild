# tbcnav (optional)

Detour JNI used by `org.tbc.world.mmap.DetourNative`. CI compiles Java without this library.

```
cmake -S native/tbc-nav -B native/tbc-nav/build
cmake --build native/tbc-nav/build
```

The `tbcnav.dll` in this folder for Windows was built without `CMAKE_BUILD_TYPE`, so without optimisation: loading one route tile takes up to 42 ms.
A faster one needs a C++ compiler and `-DCMAKE_BUILD_TYPE=Release`, as the Docker image has. The library has one lock, so whoever asks for a
route waits while a tile is loading; that is why the world loads tiles between two ticks (`SurroundingTiles`, `TP-SL34-1240`).

`build.bat` and the launcher pass `-Djava.library.path=native/tbc-nav`. CMake writes `tbcnav.dll` there (no `lib` prefix). `mmap.enabled` + DataDir `mmaps/` then uses Detour. Without the native lib, PathFinder shortcuts (in-memory) or returns NOPATH when mesh is required.
