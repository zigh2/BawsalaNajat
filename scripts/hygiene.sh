#!/usr/bin/env bash
set -euo pipefail
v=$(cat VERSION)
grep -qx "## $v" CHANGELOG.md || { echo "CHANGELOG.md has no section for $v"; exit 1; }
[ -f incoming/README.md ] || { echo "incoming/README.md is missing"; exit 1; }
bad=$(git ls-files | grep -Ei '\.(p12|jks|keystore)$|signing-secrets' || true)
[ -z "$bad" ] || { echo "Secret files committed: $bad"; exit 1; }
