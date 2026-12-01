/* Added to the guide inside the Android app only. */
(() => {
  /* the page's download link cannot save files in an app, so hand the text to Android */
  document.addEventListener('click', e => {
    const a = e.target.closest?.('a[download]');
    if (a && window.LeonidaApp) { e.preventDefault(); fetch(a.href).then(r => r.text()).then(t => window.LeonidaApp.saveFile(a.download, t)); return; }
    /* show album pictures full screen instead of opening a new tab */
    const shot = e.target.closest?.('.shot a');
    if (shot) {
      e.preventDefault();
      const view = document.createElement('button'), img = new Image();
      view.type = 'button'; view.className = 'viewer'; view.setAttribute('aria-label', 'Close picture');
      img.src = shot.href; view.append(img); view.onclick = () => view.remove(); document.body.append(view);
    }
  }, true);
  window.addEventListener('hashchange', () => document.querySelector('.viewer')?.remove());
})();
