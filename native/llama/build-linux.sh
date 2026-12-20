#!/usr/bin/env bash
set -euo pipefail

# Gradle supplies paths relative to the repository so WSL can use the same checkout.
version=$1
archive=$(realpath "$2")
mkdir -p "$3"
output=$(realpath "$3")
jobs=$4
src=$(realpath "$(dirname "$0")")
[[ $(uname -m) == x86_64 ]] || { echo "Linux x86-64 is required" >&2; exit 1; }

if [[ $5 == docker ]]; then
    image=smartnpc-llama-linux:jammy-jdk17
    command -v docker >/dev/null || { echo "Install Docker in WSL or set -Pllama_linux_so=/path/to/smartnpc_llama.so" >&2; exit 1; }
    if [[ $6 == offline ]]; then
        docker image inspect "$image" >/dev/null || { echo "Build the Linux toolchain once without --offline" >&2; exit 1; }
    else
        docker build -t "$image" -f "$src/Dockerfile.linux" "$src"
    fi
    # Compile inside the container filesystem. Only the finished library is written to the host.
    exec docker run --rm --network none --user "$(id -u):$(id -g)" \
        -v "$src:/bridge:ro" -v "$archive:/source.tar.gz:ro" -v "$output:/out" \
        "$image" bash /bridge/build-linux.sh "$version" /source.tar.gz /out "$jobs" local
fi

[[ -f $JAVA_HOME/include/linux/jni_md.h ]] || { echo "A Linux JDK with JNI headers is required" >&2; exit 1; }
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/source"
tar -xzf "$archive" --strip-components=1 -C "$work/source"
cmake -S "$src" -B "$work/compile" -DLLAMA_SOURCE="$work/source" -DLLAMA_VERSION="$version" \
    -DJAVA_HOME="$JAVA_HOME" -DCMAKE_BUILD_TYPE=Release
cmake --build "$work/compile" --target smartnpc_llama -j "$jobs"
install -m 644 -s "$work/compile/smartnpc_llama.so" "$output/smartnpc_llama.so"
