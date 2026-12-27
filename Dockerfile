# Construit l'APK de développement sans SDK local : docker build --output out .
FROM eclipse-temurin:25-jdk AS build
ARG CMDLINE_TOOLS=17093898
ENV ANDROID_HOME=/opt/android-sdk LANG=C.UTF-8
RUN apt-get update && apt-get install -y --no-install-recommends curl ca-certificates unzip \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --create-home builder \
    && mkdir -p "$ANDROID_HOME/cmdline-tools" /src \
    && curl -fsSL -o /tmp/tools.zip "https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS}_latest.zip" \
    && unzip -q /tmp/tools.zip -d "$ANDROID_HOME/cmdline-tools" \
    && mv "$ANDROID_HOME/cmdline-tools/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest" \
    && rm /tmp/tools.zip \
    && yes | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --licenses >/dev/null \
    && "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" 'platform-tools' 'platforms;android-37.2' 'build-tools;37.0.0' >/dev/null \
    && chown -R builder /src "$ANDROID_HOME"
USER builder
WORKDIR /src
COPY --chown=builder . .
RUN ./gradlew assembleDebug --no-daemon

FROM scratch
COPY --from=build /src/app/build/outputs/apk/debug/app-debug.apk /camelehome.apk
