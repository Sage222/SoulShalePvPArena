#!/usr/bin/env bash
set -euo pipefail

echo "Building ArenaPvP-1.10.0.jar using Docker (no local Java/Maven needed)..."
docker run --rm \
  -v "$(pwd)":/src \
  -w /src \
  maven:3.9-eclipse-temurin-21 \
  mvn clean package

echo ""
echo "Build complete! Jar is at: target/ArenaPvP-1.10.0.jar"
