#!/usr/bin/env bash
set -euo pipefail
src="$1"; tmp="$2"; tag="$3"
mkdir -p "$tmp"
h="$(cd "$(dirname "$0")" && pwd)"
python3 - "$src" "$tmp/Routes.kt" <<'PY'
from pathlib import Path
import sys
root=Path(sys.argv[1])
st=(root/'Student.kt').read_text()
body=st[st.index('    private val lessonPath='):st.index('    fun slug(link')]
media=next(line for line in st.splitlines() if line.startswith('    fun isMedia(link:'))
# Only strip unrelated network/HTML code; these selected production methods are verbatim.
Path(sys.argv[2]).write_text('package dev.mh.seerahpori\nimport java.net.URI\nobject Student {\n'+body+media+'\n}\nenum class LibraryState{Checking,SignedOut}\ndata class Library(val state:LibraryState=LibraryState.Checking)\n')
p=(root/'ClassroomActivity.kt').read_text()
assert 'resumeAt=store.playbackPosition(link,historyTicket)' in p
PY
kotlinc "$src/StudyStore.kt" "$src/Course.kt" "$src/PrivateStudySession.kt" "$tmp/Routes.kt" "$h/Context.kt" "$h/Json.kt" "$h/Run.kt" -include-runtime -d "$tmp/test.jar"
for phase in seed reopen string negative oversized clear; do
    java -jar "$tmp/test.jar" "$phase" "$tmp/shelf.properties" "$tag"
done
