# Family Guard — Web Preview

This folder contains the browser-first test client for Family Guard.

## Deploy preview
The workflow `.github/workflows/deploy-web-preview.yml` publishes this folder to GitHub Pages on pushes to `feature/familyguard-web-preview`.

In repository Settings → Pages, set the source to **GitHub Actions** once. The workflow then publishes the preview URL in its run summary.

## Supabase
The browser client uses the project's public publishable key. Never put the service-role key in browser code.
The Supabase Edge Function `family-api` must be deployed and its environment variables configured.

## Current scope
- Email sign-up and sign-in
- Parent family creation and dashboard
- One-time six-digit pairing code
- Child pairing with explicit consent
- Parent device revocation and notifications

A browser tab cannot provide Android background app-usage or location collection. Those capabilities, if later implemented, must remain explicit opt-in Android features with clear user controls.
