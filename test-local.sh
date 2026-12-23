#!/bin/sh
set -eu
cd "$(dirname "$0")"
: "${ECJ_JAR:?}" "${JSON_JAR:?}"
J=app/src/main/java/pro/yunin/schoolbell
T=$(mktemp -d)
trap 'rm -rf "$T"' EXIT
for cls in Schedule SchoolProfile ReleaseFeed ProgressColors IndicatorLayout NotificationProgress HomeDetails AlertPolicy JournalData MonitoringPolicy; do
  cp "$J/$cls.java" "$T/"
done
for id in 10 6 2 168 1; do
  sed "s/ID = \"10\"/ID = \"$id\"/" "$J/SchoolProfile.java" > "$T/SchoolProfile.java"
  mkdir -p "$T/classes"
  java -jar "$ECJ_JAR" -17 -proc:none -encoding UTF-8 -cp "$JSON_JAR" -d "$T/classes" "$T"/*.java tests/ReleaseFeedTest.java tests/ScheduleTest.java tests/ProgressColorsTest.java tests/HomeDetailsTest.java tests/AlertPolicyTest.java tests/JournalDataTest.java tests/MonitoringPolicyTest.java
  sed "s/bell10\.yunin\.pro/bell$id.yunin.pro/g" tests/mobile-api-example.json > "$T/api.json"
  # Original tests reference the school-10 fixture; full regression for default.
  for test in ReleaseFeedTest; do java -cp "$T/classes:$JSON_JAR" pro.yunin.schoolbell.$test "$T/api.json"; done
  if [ "$id" = 10 ]; then
    for test in ScheduleTest ProgressColorsTest HomeDetailsTest AlertPolicyTest JournalDataTest MonitoringPolicyTest; do java -cp "$T/classes:$JSON_JAR" pro.yunin.schoolbell.$test "$T/api.json"; done
  fi
done
