const dialog = document.querySelector("dialog");
const video = dialog.querySelector("video");
const cue = document.querySelector(".cue");
const audio = new Audio();
audio.preload = "none";
audio.src = cue.href;

function modified(event) {
  return event.metaKey || event.ctrlKey || event.shiftKey || event.altKey;
}

cue.addEventListener("click", (event) => {
  if (modified(event)) return;
  event.preventDefault();
  audio.currentTime = 0;
  audio.play().catch((error) => {
    if (error.name !== "AbortError") cue.querySelector("span:last-child").textContent = "“Ten seconds left”";
  });
});
audio.addEventListener("playing", () => cue.classList.add("playing"));
audio.addEventListener("pause", () => cue.classList.remove("playing"));

if (dialog.showModal) {
  for (const link of document.querySelectorAll("[data-demo]")) {
    link.addEventListener("click", (event) => {
      if (modified(event)) return;
      event.preventDefault();
      audio.pause();
      dialog.showModal();
      video.currentTime = 0;
      if (!matchMedia("(prefers-reduced-motion: reduce)").matches) {
        video.play().catch(() => video.focus());
      }
    });
  }
  dialog.addEventListener("click", (event) => {
    if (event.target === dialog) dialog.close();
  });
  dialog.addEventListener("close", () => video.pause());
}

const handoff = document.querySelector("#handoff");
const apple = /iPhone|iPad|iPod/.test(navigator.userAgent) ||
  (navigator.platform === "MacIntel" && navigator.maxTouchPoints > 1);
const embedded = /Instagram|FBAN|FBAV/i.test(navigator.userAgent);
if (apple || embedded) {
  handoff.hidden = false;
  handoff.querySelector("p").textContent = apple
    ? "Eisen runs on Android 16 or newer. Copy the link to share with an Android phone."
    : "Download stuck? Tap ⋯ and open this page in your browser, or paste the link into Chrome.";
  const link = new URL("./", location.href).href;
  handoff.querySelector("button").addEventListener("click", async () => {
    const status = handoff.querySelector("[role=status]");
    try {
      await navigator.clipboard.writeText(link);
      handoff.querySelector("input").hidden = true;
      status.textContent = "Link copied";
    } catch {
      const field = handoff.querySelector("input");
      status.textContent = "Copy the selected link";
      field.value = link;
      field.hidden = false;
      field.select();
    }
  });
}

if (apple) {
  document.querySelector(".handoff-link").hidden = false;
  document.querySelector(".meta").hidden = true;
}

for (const download of document.querySelectorAll(".download")) {
  download.hidden = apple;
  download.addEventListener("click", (event) => {
    if (modified(event)) return;
    if (dialog.open) dialog.close();
    document.querySelector(".next").hidden = false;
  });
}
