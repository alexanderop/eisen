// Run after copying site/ to the Pages output. Use the same artwork as the Android build.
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

// Each catalog row carries its group, exercise id, display name and artwork key.
// Only export catalog entries, not session illustrations like boxing.
const exercises = readFileSync(join(main, "kotlin/io/github/alexanderop/eisen/core/Exercises.kt"), "utf8");
const rows = exercises.match(/^\s*row\(.*$/gm) ?? [];
const exerciseIcons = rows.map(row => {
  const match = row.match(/^\s*row\("([^"]+)", "([a-zA-Z0-9]+)", "([^"]+)", [^"]+"([a-z0-9-]+)"(?:, TIMED)?\),?$/);
  if (!match) throw new Error("Cannot read exercise icon from " + row);
  const [, group, id, label, key] = match;
  return { id, label, group, src: key + ".webp" };
});
if (!rows.length || new Set(exerciseIcons.map(icon => icon.id)).size !== rows.length) {
  throw new Error("Missing or duplicate exercise IDs in the Android catalog.");
}

mkdirSync(out, { recursive: true });
for (const file of files) copyFileSync(join(drawables, file), join(out, file));
const artwork = fileURLToPath(new URL("../web/src/assets/exercises/", import.meta.url));
for (const { src } of exerciseIcons) copyFileSync(join(artwork, src), join(out, src));
writeFileSync(join(out, "catalog.js"),
  "window.foodIcons = " + JSON.stringify(icons) + ";\n" +
  "window.exerciseIcons = " + JSON.stringify(exerciseIcons) + ";\n");
console.log(`Exported ${icons.length} food icons and ${exerciseIcons.length} exercise icons`);
