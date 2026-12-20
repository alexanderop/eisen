const dialog = document.querySelector("dialog");
const video = dialog.querySelector("video");

if (dialog.showModal) {
  for (const link of document.querySelectorAll("[data-demo]")) {
    link.addEventListener("click", (event) => {
      if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
      event.preventDefault();
      dialog.showModal();
      video.currentTime = 0;
      // The native controls remain available if the browser blocks playback.
      video.play().catch(() => video.focus());
    });
  }
  dialog.addEventListener("click", (event) => {
    if (event.target === dialog) dialog.close();
  });
  dialog.addEventListener("close", () => video.pause());
}
