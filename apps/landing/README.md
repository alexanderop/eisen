# Eisen on GitHub Pages

The Android landing page lives at `/eisen/android/`. Its food icon gallery lives
at `/eisen/android/icons/`. The Pages workflow copies the site, then exports
the current Android labels and WebPs into that copy. To preview both locally
from the repository root, use a fresh output directory.

```sh
out=$(mktemp -d)
cp -R apps/landing/site "$out/android"
node apps/landing/build-icons.mjs "$out/android/icons"
python3 -m http.server 8080 --bind 127.0.0.1 --directory "$out"
```

Open http://127.0.0.1:8080/android/ or run
`node apps/landing/check.cjs http://127.0.0.1:8080/android/` with Chrome
installed and `playwright-core` on Node's module path.
