// Run after copying site/ to the Pages output. Keep the artwork in Android only.
import { copyFileSync, mkdirSync, readdirSync, readFileSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import { fileURLToPath } from "node:url";

const main = fileURLToPath(new URL("../android/app/src/main/", import.meta.url));
const drawables = join(main, "res/drawable-nodpi");
const source = readFileSync(join(main, "kotlin/io/github/alexanderop/eisen/feature/food/FoodIcon.kt"), "utf8");
const out = process.argv[2];
if (!out) throw new Error("Usage: node apps/landing/build-icons.mjs <gallery output directory>");

// FoodIcon's serialized names are also the WebP file keys. Fail on drift instead
// of silently dropping pictures if the enum format changes.
const entries = source.matchAll(/@SerialName\("([a-z0-9_]+)"\)\s+[A-Z0-9_]+\("([^"]+)"/g);
const icons = Array.from(entries, ([, id, label]) => ({ id, label, src: 'food_' + id + '.webp' }));
const files = readdirSync(drawables).filter(name => /^food_.*\.webp$/.test(name));
const expected = new Set(icons.map(icon => icon.src));
if (!icons.length || expected.size !== icons.length || files.length !== icons.length || files.some(file => !expected.has(file))) {
  throw new Error("FoodIcon labels and Android food drawables disagree. Check the gallery export.");
}

mkdirSync(out, { recursive: true });
for (const file of files) copyFileSync(join(drawables, file), join(out, file));
writeFileSync(join(out, "catalog.js"), 'window.foodIcons = ' + JSON.stringify(icons) + ';\n');
console.log('Exported ' + icons.length + ' food icons');
