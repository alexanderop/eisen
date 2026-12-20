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

(async () => {
  const browser = await chromium.launch({ channel: "chrome" });
  try {
    await check(browser);
    console.log("Landing page checks passed");
  } finally {
    await browser.close();
  }
})();
