#!/bin/bash
# Run bar page E2E tests
# Ensure backend and frontend are running first (e.g., ./scripts/start-app.sh)
cd frontend/beer-tap-ui
npx playwright test e2e/bar-page.spec.ts --project=chromium
