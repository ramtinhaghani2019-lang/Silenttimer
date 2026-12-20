#!/usr/bin/env bash
# Build only the libpng replacement, from an exact upstream Git commit.
set -euo pipefail
cd "$(dirname "$0")/../.."
root="$PWD"
ndk="${ANDROID_HOME:?ANDROID_HOME required}/ndk/27.2.12479018"
bin="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
test -x "$bin/llvm-readelf"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
out="$root/ocr-native"
mkdir -p "$out"
gradle --no-daemon -p tools/ocr_native/resolve copyOriginal
original="$root/tools/ocr_native/resolve/build/original/tesseract4android-4.9.0.aar"
test -f "$original"
commit=cd952f49f95bb27154ae77dbb103032d95f6e580
git init -q "$work/libpng"
git -C "$work/libpng" fetch --depth=1 https://github.com/pnggroup/libpng.git "$commit"
git -C "$work/libpng" checkout -q --detach FETCH_HEAD
test "$(git -C "$work/libpng" rev-parse HEAD)" = "$commit"
grep -E '^#define PNG_LIBPNG_VER_STRING "1\.6\.59"' "$work/libpng/png.h"
git -C "$work/libpng" archive --format=tar.gz --prefix=libpng-1.6.59/ HEAD > "$out/libpng-1.6.59-source.tar.gz"
mkdir -p "$work/include" "$work/new"
cp "$work/libpng/scripts/pnglibconf.h.prebuilt" "$work/include/pnglibconf.h"
sources=(png.c pngerror.c pngget.c pngmem.c pngpread.c pngread.c pngrio.c pngrtran.c pngrutil.c pngset.c pngtrans.c pngwio.c pngwrite.c pngwtran.c pngwutil.c)
for abi in arm64-v8a armeabi-v7a x86 x86_64; do
    case "$abi" in
       arm64-v8a) target=aarch64-linux-android26 ;;
       armeabi-v7a) target=armv7a-linux-androideabi26 ;;
       x86) target=i686-linux-android26 ;;
       x86_64) target=x86_64-linux-android26 ;;
    esac
    mkdir "$work/new/$abi"
    # Match upstream's ARM NEON paths; no x86 SIMD in the original wrapper.
    flags=(-DPNG_INTEL_SSE_OPT=0)
    files=("${sources[@]}")
    if [[ "$abi" == arm64-v8a || "$abi" == armeabi-v7a ]]; then
        files+=(arm/arm_init.c arm/filter_neon_intrinsics.c arm/palette_neon_intrinsics.c)
        if [[ "$abi" == armeabi-v7a ]]; then flags+=(-mfpu=neon); fi
    else
        flags+=(-DPNG_ARM_NEON_OPT=0)
    fi
    (cd "$work/libpng" && "$bin/$target-clang" -shared -fPIC -O2 -fstack-protector-strong -D_FORTIFY_SOURCE=2 "${flags[@]}" -I"$work/include" -I. "${files[@]}" -Wl,-soname,libpngx.so -Wl,-z,max-page-size=16384 -Wl,-z,relro,-z,now -Wl,--no-undefined -lz -lm -o "$work/new/$abi/libpngx.so")
    "$bin/llvm-strip" --strip-unneeded "$work/new/$abi/libpngx.so"
done
python3 tools/ocr_native/repack.py "$original" "$work/new" "$bin" "$work/libpng/LICENSE" "$out" "$commit"
