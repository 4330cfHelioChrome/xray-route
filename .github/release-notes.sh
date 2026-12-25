#!/usr/bin/env sh
# Prints the release notes for a version: its CHANGELOG.md section, then the download guide.
set -e
cd "$(dirname "$0")/.."
changes=$(awk -v heading="## $1" '$0 == heading { on = 1; next } /^## / { on = 0 } on' CHANGELOG.md)
if [ -z "$changes" ]; then
	echo "CHANGELOG.md has no section for $1" >&2
	exit 1
fi
printf '## Changes\n%s\n\n' "$changes"
cat .github/release-download.md
