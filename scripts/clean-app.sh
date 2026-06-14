#!/bin/bash
# =============================================================================
# clean-app.sh – Remove all build artifacts, dependencies, and caches
# =============================================================================
# Usage: ./clean-app.sh
#   Removes Maven target/ directories, Angular node_modules, .angular cache,
#   dist/, out-tsc/, and temporary PID/log files. Keeps source code, configs,
#   documentation, and the .git directory intact.
# =============================================================================
# Run from project root: chmod +x clean-app.sh && ./clean-app.sh
# =============================================================================

set -euo pipefail

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BACKEND_DIR="$PROJECT_ROOT/backend"
FRONTEND_DIR="$PROJECT_ROOT/frontend/beer-tap-ui"

GREEN='\033[0;32m'
RED='\033[0;31m'
NC='\033[0m'

info() { echo -e "${GREEN}[INFO]${NC} $1"; }
error() { echo -e "${RED}[ERROR]${NC} $1"; exit 1; }

info "Starting clean process..."

# 1. Stop any running services (optional, but good practice)
info "Stopping any running backend/frontend..."
pkill -f "spring-boot:run" 2>/dev/null || true
pkill -f "ng serve" 2>/dev/null || true
rm -f /tmp/tap-backend.pid /tmp/tap-frontend.pid

# 2. Remove Maven target directories (compiled classes, JARs, test outputs)
info "Removing Maven target directories..."
find "$PROJECT_ROOT" -type d -name "target" -exec rm -rf {} + 2>/dev/null || true

# 3. Remove frontend dependencies and build caches
if [ -d "$FRONTEND_DIR" ]; then
    info "Removing frontend node_modules..."
    rm -rf "$FRONTEND_DIR/node_modules" 2>/dev/null || true
    info "Removing Angular cache and build output..."
    rm -rf "$FRONTEND_DIR/.angular" 2>/dev/null || true
    rm -rf "$FRONTEND_DIR/dist" 2>/dev/null || true
    rm -rf "$FRONTEND_DIR/out-tsc" 2>/dev/null || true
fi

# 4. Remove any temporary logs or PID files
info "Removing temporary logs and PID files..."
rm -f /tmp/tap-backend.log 2>/dev/null || true

# 5. Optional: remove Maven wrapper downloaded JAR (it will be re-downloaded on next build)
# rm -f "$PROJECT_ROOT/.mvn/wrapper/maven-wrapper.jar" 2>/dev/null || true

info "Clean completed successfully."
info "Project size should now be minimal (only source code, configs, docs)."
info "To rebuild and start, run: ./start-app.sh --rebuild"