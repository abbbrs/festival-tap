#!/bin/bash
# =============================================================================
# start-app.sh – Start Beer Tap Dispenser (backend + frontend)
# =============================================================================
# Usage: ./start-app.sh [--rebuild]
#   --rebuild  : rebuild backend (mvn clean install) and frontend (npm install) before starting
# =============================================================================
# chmod +x start-app.sh && ./start-app.sh --rebuild
# chmod +x start-app.sh && ./start-app.sh
# =============================================================================
set -euo pipefail

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BACKEND_DIR="$PROJECT_ROOT/backend"
FRONTEND_DIR="$PROJECT_ROOT/frontend/beer-tap-ui"
BACKEND_LOG="/tmp/tap-backend.log"
BACKEND_PID_FILE="/tmp/tap-backend.pid"
FRONTEND_PID_FILE="/tmp/tap-frontend.pid"
BASE_URL="http://localhost:8080/api/v1"

# Colors for output
GREEN='\033[0;32m'
RED='\033[0;31m'
NC='\033[0m' # No Color

# -----------------------------------------------------------------------------
# Helper functions
# -----------------------------------------------------------------------------
info() { echo -e "${GREEN}[INFO]${NC} $1"; }
error() { echo -e "${RED}[ERROR]${NC} $1"; exit 1; }

is_backend_running() {
    curl -s -f -o /dev/null "$BASE_URL/dispenser" -u admin:admax 2>/dev/null
}

stop_backend() {
    if [ -f "$BACKEND_PID_FILE" ]; then
        PID=$(cat "$BACKEND_PID_FILE")
        if kill -0 "$PID" 2>/dev/null; then
            kill "$PID" 2>/dev/null || true
            info "Backend stopped (PID $PID)."
        fi
        rm -f "$BACKEND_PID_FILE"
    fi
    # Also kill any process on port 8080 just in case
    PORT_PID=$(lsof -ti:8080 2>/dev/null || true)
    if [ -n "$PORT_PID" ]; then
        kill "$PORT_PID" 2>/dev/null || true
        info "Stray backend on port 8080 killed."
    fi
}

stop_frontend() {
    if [ -f "$FRONTEND_PID_FILE" ]; then
        PID=$(cat "$FRONTEND_PID_FILE")
        if kill -0 "$PID" 2>/dev/null; then
            kill "$PID" 2>/dev/null || true
            info "Frontend stopped (PID $PID)."
        fi
        rm -f "$FRONTEND_PID_FILE"
    fi
}

cleanup() {
    info "Shutting down..."
    stop_frontend
    stop_backend
    exit 0
}

trap cleanup SIGINT SIGTERM

# -----------------------------------------------------------------------------
# Parse arguments
# -----------------------------------------------------------------------------
REBUILD=false
if [ "${1:-}" = "--rebuild" ]; then
    REBUILD=true
fi

# -----------------------------------------------------------------------------
# Build backend if needed
# -----------------------------------------------------------------------------
if [ "$REBUILD" = true ] || [ ! -f "$BACKEND_DIR/target/tap-backend-0.0.1-SNAPSHOT.jar" ]; then
    info "Building backend..."
    cd "$PROJECT_ROOT"
    mvn clean install -DskipTests > /dev/null 2>&1 || error "Backend build failed"
fi

# -----------------------------------------------------------------------------
# Build frontend if needed
# -----------------------------------------------------------------------------
if [ "$REBUILD" = true ] || [ ! -d "$FRONTEND_DIR/node_modules" ]; then
    info "Installing frontend dependencies..."
    cd "$FRONTEND_DIR"
    npm install > /dev/null 2>&1 || error "npm install failed"
fi

# -----------------------------------------------------------------------------
# Start backend (if not already running)
# -----------------------------------------------------------------------------
if is_backend_running; then
    info "Backend already running."
else
    info "Starting backend..."
    cd "$BACKEND_DIR"
    # Run in background, capture PID
    nohup mvn spring-boot:run > "$BACKEND_LOG" 2>&1 &
    echo $! > "$BACKEND_PID_FILE"

    info "Waiting for backend to become ready..."
    for i in {1..30}; do
        if is_backend_running; then
            info "Backend is ready."
            break
        fi
        sleep 1
        if [ $i -eq 30 ]; then
            error "Backend did not start in time. Check $BACKEND_LOG"
        fi
    done
fi

# -----------------------------------------------------------------------------
# Start frontend
# -----------------------------------------------------------------------------
info "Starting Angular frontend..."
cd "$FRONTEND_DIR"
# Use ng serve in background, but capture PID
ng serve --open > /dev/null 2>&1 &
echo $! > "$FRONTEND_PID_FILE"

info "Frontend started at http://localhost:4200"
info "Landing page: http://localhost:4200"
info "Admin login: admin / admax"

info "Press Ctrl+C to stop both services."

# Wait indefinitely (until interrupted)
wait