#!/usr/bin/env bash
# Compiles the library and every program under harness/, then runs one of them on the JDK JAVA_HOME names.
#
#   harness/run.sh <Class> [java options...] [-- program arguments...]
#
#   harness/run.sh AllocBench -- now warm
#   harness/run.sh Hostile -Dx=matchtime -Dn=1000
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=$(dirname "$here")
bin=${JAVA_HOME:+$JAVA_HOME/bin/}
lib=$root/build/classes/java/main
# ltr8-unicode-units, built from .units/ until it is released (README, Building).
[[ -d $root/.units ]] && lib=$lib:$root/.units/build/classes/java/main
out=$root/build/harness

if [[ $# -eq 0 ]]; then
  sed -n '2,7p' "$0"
  exit 2
fi
(cd "$root" && ./gradlew -q classes)
rm -rf "$out"
mkdir -p "$out"
"${bin}javac" --release 21 -nowarn -cp "$lib" -d "$out" "$here"/bench/*.java "$here"/probe/*.java

class=$1
shift
options=()
while [[ $# -gt 0 && $1 != -- ]]; do
  options+=("$1")
  shift
done
[[ $# -gt 0 ]] && shift
exec "${bin}java" -cp "$lib:$out" ${options[@]+"${options[@]}"} "$class" "$@"
