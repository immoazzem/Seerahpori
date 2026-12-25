#!/usr/bin/env bash
# Optional CI-only one-coordinate Maven repository. GitHub runners have twice received HTTP 429
# for the 159 MB host-test artifact. No repository or dependency changes in Android builds.
set -euo pipefail
: "${RUNNER_TEMP:?Set RUNNER_TEMP to a disposable host-test directory}"
root="$RUNNER_TEMP/seerah-robolectric-maven"
group=org/robolectric/nativeruntime-dist-compat/1.0.18
base=nativeruntime-dist-compat-1.0.18
mkdir -p "$root/$group"
fetch() {
  local ext="$1" digest="$2" file="$root/$group/$base.$1"
  local host
  for host in https://maven-central.storage-download.googleapis.com/maven2 https://repo.maven.apache.org/maven2; do
    if curl --fail --silent --show-error --location --proto '=https' --proto-redir '=https' \
        --connect-timeout 20 --max-time 180 --retry 1 --output "$file.part" "$host/$group/$base.$ext"; then
      printf '%s  %s\n' "$digest" "$file.part" | sha256sum --check --status
      mv "$file.part" "$file"
      return 0
    fi
  done
  return 1
}
# These published SHA-256 values agreed at Maven Central and its Google-hosted mirror.
fetch pom fca7dfc0e6a41dde9a3e835218c98628c0a8d4909679eda790ac684354fdfd70
fetch jar a6c34d92c990754e5aee076032a36f8e38fcacb5eb878ebe0a324509f3864eef
cat > "$RUNNER_TEMP/seerah-robolectric.init.gradle" <<'GRADLE'
gradle.settingsEvaluated { settings ->
    def repos = settings.dependencyResolutionManagement.repositories
    repos.exclusiveContent {
        forRepository {
            repos.maven {
                name = 'SeerahVerifiedHostNativeRuntime'
                url = new File(System.getenv('RUNNER_TEMP'), 'seerah-robolectric-maven').toURI()
                metadataSources { mavenPom() }
            }
        }
        filter { includeVersion('org.robolectric', 'nativeruntime-dist-compat', '1.0.18') }
    }
}
GRADLE
