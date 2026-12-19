#!/usr/bin/env bash
set -euo pipefail
export PATH="$HOME/.local/bin:$PATH"
kind create cluster --name stream-lab --wait 180s
