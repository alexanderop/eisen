// Run before the PWA's catch-all navigation handler so Android links reach Pages.
// Match both the directory and its slashless URL without assuming a repo name.
const landing = new URL("android", self.registration.scope);
self.addEventListener("fetch", (event) => {
  if (event.request.mode !== "navigate") return;
  const url = new URL(event.request.url);
  if (url.origin === landing.origin &&
      (url.pathname === landing.pathname || url.pathname.startsWith(landing.pathname + "/"))) {
    event.stopImmediatePropagation();
  }
});
