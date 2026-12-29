# Máquina gratuita para el prototipo Pou en GitHub Codespaces.
# Todo es gratis: Godot 4.3 oficial + Blender de Debian + Xvfb para capturas.
FROM mcr.microsoft.com/devcontainers/base:bookworm

ARG GODOT_VERSION=4.3-stable
ARG GODOT_URL=https://github.com/godotengine/godot/releases/download/4.3-stable/Godot_v4.3-stable_linux.x86_64.zip

RUN apt-get update \
 && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
      blender xvfb xauth libgl1-mesa-dri libgl1-mesa-glx \
      unzip curl ca-certificates openjdk-17-jdk-headless \
 && rm -rf /var/lib/apt/lists/*

# Godot 4.3 oficial (binario Linux x86_64, sirve headless y con Xvfb).
RUN curl -fsSL "$GODOT_URL" -o /tmp/godot.zip \
 && unzip -q /tmp/godot.zip -d /tmp/godot \
 && install -m 0755 /tmp/godot/Godot_v${GODOT_VERSION}_linux.x86_64 /usr/local/bin/godot \
 && rm -rf /tmp/godot /tmp/godot.zip \
 && godot --version
