/** @module pages/login-authentication */
(() => {
  const tabs = document.getElementById('loginAuthTabs');
  const choice = document.getElementById('loginAuthenticationProvider');
  const status = document.getElementById('loginAuthStatus');
  if (!tabs || !choice) return;

  const buttons = [...tabs.querySelectorAll('[data-provider]')];
  const select = provider => {
    choice.value = provider;
    for (const button of buttons) {
      const selected = button.dataset.provider === provider;
      button.classList.toggle('selected', selected);
      button.setAttribute('aria-pressed', String(selected));
    }
  };
  const showError = () => {
    // Bejelentkezési mód ismeretlen: a helyi bejelentkezés elérhető marad,
    // de az AD füllel nem állítjuk, hogy a szolgáltatás konfigurálva van.
    tabs.hidden = true;
    select('LOCAL');
    if (status) {
      status.hidden = false;
      status.textContent = 'Az AD-hitelesítés elérhetősége nem ellenőrizhető. Ellenőrizd az /api/security/mode végpontot és a szerver konfigurációját.';
    }
  };

  buttons.forEach(button => button.addEventListener('click', () => select(button.dataset.provider)));
  select('LOCAL');
  fetch('/api/security/mode', { credentials: 'same-origin', cache: 'no-store' })
    .then(response => {
      if (!response.ok) throw new Error('A hitelesítési mód nem lekérdezhető');
      return response.json();
    })
    .then(data => {
      if (typeof data?.activeDirectoryEnabled !== 'boolean') throw new Error('Hiányzó AD-beállítás');
      tabs.hidden = !data.activeDirectoryEnabled;
      if (status) status.hidden = true;
    })
    .catch(showError);
})();
