# The shared build image from github.com/drehtuer/BuildContainers: the `android` toolchain (JDK 21, SDK 37.x) plus the
# emulator and the API 37 ATD system image for instrumented tests. CI builds with `android`, the same layers without the
# emulator. Renovate updates both digests together.
FROM ghcr.io/drehtuer/android-emulator:latest@sha256:4760c7bc54a8b39af4dd4e8cd4c04b164fa54d1faf202a6eac769216c2a29284

# keepassxc-cli, with which the tests of :vault exchange files (./gradlew :vault:exchangeTest). CI installs the same
# package in .github/workflows/build.yml.
USER root
RUN apt-get update \
 && apt-get install -y --no-install-recommends keepassxc-minimal \
 && rm -rf /var/lib/apt/lists/*
USER builder
