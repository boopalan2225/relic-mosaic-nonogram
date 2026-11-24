#!/usr/bin/env bash
#
# Refuses to let a secret into the repository.
#
#   ./tools/check-secrets.sh          scan what is staged (or, with nothing
#                                     staged, every tracked file)
#
# Install it as the guard it is meant to be, from the repository root:
#
#   ln -sf ../../tools/check-secrets.sh .git/hooks/pre-commit
#
# The repository is clean today. The point of this script is the day it is
# not: a keystore, a Play service account or a real Firebase key reaching a
# commit is not something you fix by deleting the file afterwards, because
# the object stays in history and in every clone that already pulled it.

set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

files=$(git diff --cached --name-only --diff-filter=ACM)
[ -n "$files" ] || files=$(git ls-files)
[ -n "$files" ] || exit 0

findings=0
report() {
    printf '  %s\n    %s\n' "$1" "$2" >&2
    findings=$((findings + 1))
}

# --- Files that are secrets by their very name -------------------------
while IFS= read -r file; do
    case "$file" in
        *.jks|*.keystore|*.p12|*.pfx)
            report "$file" "a keystore. Keep it outside the repo; point keystore.properties at it." ;;
        keystore.properties)
            report "$file" "holds the signing passwords. Only the .template belongs in git." ;;
        *service-account*.json)
            report "$file" "looks like a Google service account key." ;;
    esac
done <<< "$files"

# --- Secrets hiding inside files that are fine to track ----------------
# The template is excluded by name: it exists to show these key names.
for file in $files; do
    [ -f "$file" ] || continue
    [ "$file" = "keystore.properties.template" ] && continue
    [ "$file" = "tools/check-secrets.sh" ] && continue

    if grep -qE -- '-----BEGIN [A-Z ]*PRIVATE KEY' "$file" 2>/dev/null; then
        report "$file" "contains a PEM private key."
    fi
    if grep -qE 'AIzaSy[0-9A-Za-z_-]{33}' "$file" 2>/dev/null &&
       ! grep -qE 'AIzaSy[0-9A-Za-z_-]*DUMMY' "$file" 2>/dev/null; then
        report "$file" "contains what looks like a live Google API key."
    fi
    if grep -qE '^[A-Z_]*(PASSWORD|KEY_ALIAS)=.+' "$file" 2>/dev/null; then
        report "$file" "assigns a signing password or alias a value."
    fi
done

if [ "$findings" -gt 0 ]; then
    echo "check-secrets: $findings problem(s) above. Commit refused." >&2
    exit 1
fi
