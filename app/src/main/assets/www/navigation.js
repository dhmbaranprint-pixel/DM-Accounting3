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

  // Apply the telephone keypad to phone fields, including fields rendered later in modals.
  const configurePhoneInput = (target) => {
    if (!(target instanceof Element)) return;
    const input = target.matches('input[name="phone"], #bizPhone, input[type="tel"]')
      ? target
      : target.querySelector?.('input[name="phone"], #bizPhone, input[type="tel"]');
    if (!input) return;
    input.setAttribute('inputmode', 'tel');
    input.setAttribute('autocomplete', 'tel');
  };

  document.addEventListener('focusin', (event) => configurePhoneInput(event.target), true);
  document.addEventListener('click', (event) => configurePhoneInput(event.target), true);
  document.querySelectorAll('input[name="phone"], #bizPhone, input[type="tel"]').forEach(configurePhoneInput);
  const phoneObserver = new MutationObserver((records) => {
    for (const record of records) {
      for (const node of record.addedNodes) configurePhoneInput(node);
    }
  });
  phoneObserver.observe(document.documentElement, { childList: true, subtree: true });

  document.addEventListener('touchstart', (event) => {
    if (!event.touches || event.touches.length !== 1) {
      resetTouch();
      return;
    }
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
      // RTL layout: open with a left swipe from the right edge; close with a right swipe.
      if (!isOpen && startX > window.innerWidth - 26 && dx < -55) {
        setDrawer(true);
      } else if (isOpen && dx > 65) {
        setDrawer(false);
      }
    }
    resetTouch();
  }, { passive: true });

  document.addEventListener('touchcancel', resetTouch, { passive: true });

  // Close the FAB menu after an action is selected or the user taps outside it.
  document.addEventListener('click', (event) => {
    const wrap = document.querySelector('.fab-wrap');
    if (!wrap) return;
    const action = event.target.closest('[data-action]');
    if (!event.target.closest('.fab-wrap') || (action && action.dataset.action !== 'toggle-fab')) {
      wrap.classList.remove('is-open');
    }
  });
})();
