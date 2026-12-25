#!/usr/bin/env sh
# Builds one jar per supported Minecraft version. Run Gradle with JDK 25; JDK 21 must also be installed.
set -e
cd "$(dirname "$0")"
rm -rf dist
mkdir dist
for file in versions/*.properties; do
	mc=$(basename "$file" .properties)
	./gradlew clean build -Pmc="$mc"
	cp "build/$mc/libs/xray-route-"*.jar dist/
done
ls dist
