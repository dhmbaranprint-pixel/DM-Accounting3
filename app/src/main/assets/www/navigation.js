/* DM Accounting navigation helpers — coordinated with app.js and style.css */
(() => {
  'use strict';

  let startX = null;
  let startY = null;

  const getShell = () => document.querySelector('.app-shell');

  const setDrawer = (open) => {
    const root = getShell();
    if (!root) return;
    root.classList.toggle('drawer-open', Boolean(open));
    document
      .querySelector('[data-action="mobile-sidebar"]')
      ?.setAttribute('aria-expanded', String(Boolean(open)));
  };

  const resetTouch = () => {
    startX = null;
    startY = null;
  };

  document.addEventListener('touchstart', (event) => {
    if (!event.touches || event.touches.length !== 1) {
      resetTouch();
      return;
    }

    // Do not interpret gestures that begin inside editable controls or dialogs.
    if (event.target.closest('input, textarea, select, .modalback')) {
      resetTouch();
      return;
    }

    startX = event.touches[0].clientX;
    startY = event.touches[0].clientY;
  }, { passive: true });

  document.addEventListener('touchend', (event) => {
    if (startX === null || !event.changedTouches?.length) {
      resetTouch();
      return;
    }

    const dx = event.changedTouches[0].clientX - startX;
    const dy = Math.abs(event.changedTouches[0].clientY - startY);
    const root = getShell();

    if (root && dy < 70) {
      const isOpen = root.classList.contains('drawer-open');

      // Open from the right screen edge; close with a rightward swipe.
      if (!isOpen && startX > window.innerWidth - 26 && dx < -55) {
        setDrawer(true);
      } else if (isOpen && dx > 65) {
        setDrawer(false);
      }
    }

    resetTouch();
  }, { passive: true });

  document.addEventListener('touchcancel', resetTouch, { passive: true });

  // Keep the floating action menu from remaining open after tapping elsewhere.
  document.addEventListener('click', (event) => {
    if (!event.target.closest('.fab-wrap')) {
      document.querySelector('.fab-wrap')?.classList.remove('is-open');
    }
  });
})();
