// Run with Chrome installed and playwright-core on Node's module path.
// Accept an optional deployed URL. Never initiate a real APK download.
const assert = require("node:assert/strict");
const { pathToFileURL } = require("node:url");
const { chromium } = require("playwright-core");

const url = process.argv[2] || pathToFileURL(__dirname + "/site/index.html").href;
const apk = "https://github.com/alexanderop/eisen/releases/download/android-latest/eisen.apk";

async function check(browser) {
  const page = await browser.newPage({ viewport: { width: 320, height: 640 }, userAgent: "Android Instagram" });
  const errors = [];
  const media = [];
  page.on("pageerror", error => errors.push(error.message));
  page.on("request", request => {
    if (/\.(mp3|mp4)$/.test(request.url())) media.push(request.url());
  });
  await page.goto(url);
  await page.evaluate(() => document.fonts.ready);
  assert.deepEqual(media, []);
  const download = page.getByRole("link", { name: "Download for Android" }).first();
  assert.ok((await download.boundingBox()).y < 640);
  for (const link of await page.locator(".download").all()) assert.equal(await link.getAttribute("href"), apk);

  await page.addStyleTag({ content: ":root {font-size: 200%}" });
  assert.equal(await page.evaluate(() => document.documentElement.scrollWidth), 320);
  const button = await download.boundingBox();
  const requirements = await page.getByText(/APK from GitHub/).boundingBox();
  const demo = page.getByRole("link", { name: /Watch demo/ });
  assert.ok(button.y + button.height <= requirements.y);
  assert.ok(requirements.y + requirements.height <= (await demo.boundingBox()).y);

  await page.evaluate(() => Object.defineProperty(navigator, "clipboard", { value: undefined }));
  await page.getByRole("button", { name: "Copy page link" }).click();
  assert.equal(await page.getByRole("textbox").inputValue(), new URL("./", url).href);

  await page.getByRole("link", { name: /Hear the ten-second/ }).click();
  await page.locator(".cue.playing").waitFor();
  await demo.click();
  await page.waitForFunction(() => document.querySelector("video").currentTime > 0);
  await page.keyboard.press("Escape");
  await page.waitForFunction(() => document.querySelector("video").paused);
  await page.emulateMedia({ reducedMotion: "reduce" });
  await demo.click();
  assert.ok(await page.locator("video").evaluate(video => video.paused));
  const inside = page.getByRole("dialog").getByRole("link", { name: "Download for Android" });
  await inside.evaluate(link => link.addEventListener("click", event => event.preventDefault()));
  await inside.click();
  await page.getByRole("link", { name: "See install help" }).click();
  assert.ok(page.url().endsWith("#install"));
  assert.deepEqual(errors, []);

  const iphone = await browser.newPage({ userAgent: "iPhone" });
  await iphone.goto(url);
  assert.equal(await iphone.getByRole("link", { name: "Download for Android" }).count(), 0);
  assert.ok(await iphone.getByRole("button", { name: "Copy page link" }).isVisible());
}

async function decodeIcons(icons) {
  await icons.evaluateAll(rows => Promise.all(rows.map(row => {
    const image = row.querySelector("img");
    image.loading = "eager";
    return image.decode();
  })));
}

async function checkWidths(page) {
  for (const width of [320, 1280]) {
    await page.setViewportSize({ width, height: 800 });
    assert.equal(await page.evaluate(() => document.documentElement.scrollWidth), width);
  }
}

async function checkGallery(browser) {
  const page = await browser.newPage({ viewport: { width: 360, height: 800 } });
  const errors = [];
  page.on("pageerror", error => errors.push(error.message));
  await page.goto(url);
  await page.getByRole("link", { name: /Explore all food icons/ }).click();
  const search = page.getByRole("searchbox", { name: "Search food icons" });
  await search.waitFor();
  const icons = page.getByRole("list", { name: "Food icons" }).getByRole("listitem");
  // The search input is visible before the deferred gallery script runs.
  await icons.first().waitFor();
  const total = await icons.count();
  assert.ok(total >= 213);
  await decodeIcons(icons);
  await search.fill("eHrMaNn pudding");
  await page.reload();
  assert.equal(await search.inputValue(), "eHrMaNn pudding");
  assert.ok(await icons.count() >= 6);
  assert.ok(await icons.count() < total);
  await icons.filter({ hasText: /Pistachio/i }).getByRole("button").click();
  const dialog = page.getByRole("dialog");
  await dialog.waitFor();
  await page.keyboard.press("Escape");
  await dialog.waitFor({ state: "hidden" });
  await search.fill("zzzz-nothing-to-eat");
  await page.getByRole("button", { name: "Show all icons" }).click();
  assert.equal(await icons.count(), total);
  await page.getByRole("button", { name: "Surprise me" }).click();
  await dialog.waitFor();
  await dialog.getByRole("button", { name: "Close" }).click();
  await checkWidths(page);
  await page.getByRole("link", { name: "Exercises", exact: true }).click();
  const exercises = page.getByRole("list", { name: "Exercise icons" }).getByRole("listitem");
  await exercises.first().waitFor();
  const exerciseCount = await exercises.count();
  assert.ok(exerciseCount >= 84);
  await decodeIcons(exercises);
  const group = page.getByRole("combobox", { name: "Exercise group" });
  const exerciseSearch = page.getByRole("searchbox", { name: "Search exercise icons" });
  await group.selectOption("Legs");
  await exerciseSearch.fill("squat");
  await page.reload();
  await exercises.first().waitFor();
  assert.equal(await group.inputValue(), "Legs");
  assert.equal(await exerciseSearch.inputValue(), "squat");
  await exercises.getByRole("button", { name: "Front Squat" }).click();
  await dialog.getByRole("heading", { name: "Front Squat" }).waitFor();
  await page.keyboard.press("ArrowRight");
  assert.equal(await dialog.locator(".detail-id").textContent(), "Legs");
  await page.keyboard.press("Escape");
  await exerciseSearch.fill("bench press");
  await page.getByRole("button", { name: "Show all icons" }).click();
  assert.equal(await exercises.count(), exerciseCount);
  await exerciseSearch.fill("egym");
  assert.equal(await exercises.count(), 7);
  await page.getByRole("link", { name: "Food", exact: true }).click();
  await icons.first().waitFor();
  assert.equal(await icons.count(), total);
  await page.goto(url);
  await page.getByRole("link", { name: /Explore all exercise icons/ }).click();
  await exercises.first().waitFor();
  assert.equal(await exercises.count(), exerciseCount);
  await checkWidths(page);
  assert.deepEqual(errors, []);
}

(async () => {
  const browser = await chromium.launch({ channel: "chrome" });
  try {
    await check(browser);
    if (process.argv[2]) await checkGallery(browser);
    console.log("Landing page checks passed");
  } finally {
    await browser.close();
  }
})();
