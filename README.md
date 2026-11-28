# Flower Client website

The site for Flower Client, served by GitHub Pages from this `gh-pages` branch.

- `index.html`, `style.css`, `site.js`: the page
- `bloom.js`: a copy of `launcher/renderer/bloom.js` from `main` (the launcher's ASCII flower). Copy it again if the launcher's flower changes.
- `fonts/`: Instrument Serif, Inter and JetBrains Mono (SIL Open Font License, licenses included)

The Download button always points at the newest release: the page asks the GitHub API for the latest
release's `.exe` and falls back to the v1.1.0 installer link if that request fails.
