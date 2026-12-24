#!/usr/bin/env bash
set -euo pipefail

VANILLA_CONTAINER="${VANILLA_CONTAINER:-soulshale}"
PVP_CONTAINER="${PVP_CONTAINER:-soulshale-pvp}"

MODE="${1:-}"
case "$MODE" in
  pvp)
    echo "Switching to Arena PvP mode..."
    docker stop "$VANILLA_CONTAINER" 2>/dev/null || true
    docker start "$PVP_CONTAINER"
    echo "Arena PvP is now LIVE."
    ;;
  vanilla)
    echo "Switching to Vanilla mode..."
    docker stop "$PVP_CONTAINER" 2>/dev/null || true
    docker start "$VANILLA_CONTAINER"
    echo "Vanilla Soulshale is now LIVE."
    ;;
  *)
    echo "Usage: $0 <pvp|vanilla>"
    echo "Tip: override container names with VANILLA_CONTAINER=... PVP_CONTAINER=..."
    exit 1
    ;;
esac
