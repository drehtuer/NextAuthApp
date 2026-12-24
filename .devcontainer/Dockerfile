# The shared build image from github.com/drehtuer/BuildContainers: the `android` toolchain (JDK 21, SDK 37.x) plus the
# emulator and the API 37 ATD system image for instrumented tests. CI builds with `android`, the same layers without the
# emulator. Renovate updates both digests together.
FROM ghcr.io/drehtuer/android-emulator:latest@sha256:fc9e84203f12f954292dae3b17f2cb8e6fc71aa3a207b8146bd6916b6d9469f5

# keepassxc-cli, with which the tests of :vault exchange files (./gradlew :vault:exchangeTest). CI installs the same
# package in .github/workflows/build.yml.
USER root
RUN apt-get update \
 && apt-get install -y --no-install-recommends keepassxc-minimal \
 && rm -rf /var/lib/apt/lists/*
USER builder
