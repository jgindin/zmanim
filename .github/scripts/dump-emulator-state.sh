#!/bin/sh
# Copyright (c) 2026. Jay R. Gindin
# Records what the emulator and Gradle are doing, for an on-device test run that has stopped making progress: the
#  activities and windows on screen, the processes, a screenshot and the window hierarchy, the Java stacks of the
#  apps' processes (kill -3 as root writes them to /data/anr/traces.txt) and of the Gradle and test-runner JVMs.
#  Every adb call is time-limited, because a stuck emulator can leave adb itself waiting forever.
# Usage: dump-emulator-state.sh <output directory>
out=${1:?output directory}
mkdir -p "$out"
a() { timeout 60 adb "$@"; }

date -u > "$out/when.txt"
a devices -l > "$out/devices.txt" 2>&1
a shell dumpsys activity activities > "$out/activities.txt" 2>&1
a shell dumpsys activity processes > "$out/processes.txt" 2>&1
a shell dumpsys window windows > "$out/windows.txt" 2>&1
{ a shell ps -A; a shell ps; } > "$out/ps.txt" 2>&1
a shell top -n 1 > "$out/top.txt" 2>&1
a shell screencap -p /sdcard/stalled.png && a pull /sdcard/stalled.png "$out/screen.png" > /dev/null 2>&1
a shell uiautomator dump /sdcard/stalled.xml > /dev/null 2>&1 && a pull /sdcard/stalled.xml "$out/window-hierarchy.xml" > /dev/null 2>&1

# Android 8 and later list only the shell's own processes unless given -A; Android 7 lists all of them either way.
for pid in $( { a shell ps -A; a shell ps; } 2> /dev/null | tr -d '\r' | awk '$NF ~ /^com\.gindin/ {print $2}' | sort -u ); do
  a shell su 0 kill -3 "$pid"
done
sleep 10
a shell su 0 cat /data/anr/traces.txt > "$out/app-traces.txt" 2>&1

for pid in $(pgrep -f 'GradleDaemon|GradleWorkerMain|utp|com.android.tools'); do
  timeout 60 jstack "$pid" > "$out/jstack-$pid.txt" 2>&1
done
ps -eo pid,etime,args > "$out/host-ps.txt"
