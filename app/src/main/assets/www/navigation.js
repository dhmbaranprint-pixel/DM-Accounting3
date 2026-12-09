/* DM Accounting navigation helpers — isolated from accounting logic */
(() => {
  'use strict';
  let startX = null, startY = null;
  const shell = () => document.querySelector('.app-shell');
  document.addEventListener('touchstart', e => {
    if (!e.touches || e.touches.length !== 1) return;
    startX = e.touches[0].clientX; startY = e.touches[0].clientY;
  }, {passive:true});
  document.addEventListener('touchend', e => {
    if (startX === null || !e.changedTouches?.length) return;
    const dx = e.changedTouches[0].clientX - startX;
    const dy = Math.abs(e.changedTouches[0].clientY - startY);
    const root = shell();
    if (root && dy < 70 && startX > window.innerWidth - 26 && dx < -55) root.classList.add('drawer-open');
    if (root && root.classList.contains('drawer-open') && dx > 65) root.classList.remove('drawer-open');
    startX = startY = null;
  }, {passive:true});
  document.addEventListener('click', e => {
    if (!e.target.closest('.fab-wrap')) document.querySelector('.fab-wrap')?.classList.remove('is-open');
  });
})();
