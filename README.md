# Jarvis

A personal hub for projects, tasks and internship applications. It is a plain web app: no server, no build step.

- `app.js`: the screens
- `lib/dates.js`: reads dates and quick add text (Malaysia time)
- `lib/store.js`: the saved copy on the device
- `lib/google.js`: Google sign-in and Sheets requests
- `lib/sync.js`: sends changes, checks for new ones, and handles clashes
- `lib/ai.js`: free AI models through OpenRouter
- `lib/chat.js`: the Ask screen
- `lib/files.js`: the Docs and Sheets editors
- `lib/moodle.js`, `lib/spectrum.js`: Spectrum, through the official Moodle app service. It also keeps the latest news in the hub Sheet for Claude to read, unless you switch that off
- `lib/claude.js` writes the message that hands an assignment to a new Claude chat
- `lib/learn.js`, `lib/lessons.js`: the Learn screens and the lessons
- `sw.js`: lets the app open offline

The data lives in private Google Sheets. No personal data, file IDs or secret keys belong in this repo. The client ID in `config.js` is public by design.

Tests: `node --test tests/dates.test.mjs` and `node tests/app.test.cjs` (needs Playwright). All test data is made up.

The Onest font is under the SIL Open Font License (`fonts/OFL.txt`). Some movements are adapted from Transitions.dev.
