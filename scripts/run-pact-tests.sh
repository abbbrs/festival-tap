#!/bin/bash
# =============================================================================
# run-pact-tests.sh – Run all Pact consumer & provider tests
# =============================================================================
# Usage:
# from project root:
# chmod +x scripts/run-pact-tests.sh && ./scripts/run-pact-tests.sh
# =============================================================================

set -euo pipefail

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
FRONTEND_DIR="$PROJECT_ROOT/frontend/beer-tap-ui"
BACKEND_DIR="$PROJECT_ROOT/backend"

GREEN='\033[0;32m'
RED='\033[0;31m'
NC='\033[0m'

info() { echo -e "${GREEN}[INFO]${NC} $1"; }
error() { echo -e "${RED}[ERROR]${NC} $1"; exit 1; }

# -----------------------------------------------------------------------------
# Clean previous pact file to ensure a fresh generation
# -----------------------------------------------------------------------------
info "Cleaning previous pact file..."
rm -f "$FRONTEND_DIR/pacts/beer-tap-ui-beer-tap-backend.json"

# -----------------------------------------------------------------------------
# Step 1: Consumer tests – generate pact file
# -----------------------------------------------------------------------------
info "Running consumer tests (Angular) to generate pact file..."
cd "$FRONTEND_DIR"
if ! npm run pact; then
    error "Consumer tests failed. Pact file not generated."
fi
info "Consumer tests passed. Pact file generated in frontend/beer-tap-ui/pacts/"

# -----------------------------------------------------------------------------
# Step 2: Provider verification – validate pact against backend
# -----------------------------------------------------------------------------
info "Running provider verification (Spring Boot) against pact file..."
cd "$BACKEND_DIR"
if ! mvn test -Dtest=ProviderVerificationTest; then
    error "Provider verification failed. Check the test output for details."
fi
info "Provider verification passed. All Pact tests are green!"

# -----------------------------------------------------------------------------
# Done
# -----------------------------------------------------------------------------
info "✅ All Pact tests passed successfully."
exit 0