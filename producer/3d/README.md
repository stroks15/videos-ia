# FrutiToons 3D character animation pilot

This isolated prototype applies the uploaded Taller 3D rendering approach (deterministic Three.js frames captured in Chromium and encoded with FFmpeg) and the Stickman kit's articulated acting concepts (arms, legs, gestures and deterministic pose updates) to fruit-shaped 3D characters.

## Local render

Requires Node.js 20+, npm, FFmpeg and Chromium installed by Playwright.

```bash
npm install --no-save three@0.170.0 playwright@1.56.1
npx playwright install chromium
node producer/3d/render.mjs 8
```

Output: `output/frutitoons-3d-pilot.mp4`.

The scene exposes deterministic `window.renderFrame(t)`. Every frame is a pure function of its timestamp, so screenshots are reproducible. The prototype is isolated from the daily producer and is not yet wired to Supabase or the Android button. Audio, dialogue timing, story metadata and automated scene QA remain follow-up integration work.