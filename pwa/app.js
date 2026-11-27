// =========================================================================
// PUMPAKTAB PWA - MAIN APPLICATION CONTROLLER (100% APK PARITY)
// Terhubung ke 1 database Google Sheets + Apps Script bersama APK Android.
// =========================================================================

(function () {
  const Api = window.PumpaktabApi;
  const Core = window.PumpaktabCoreViews;
  const Mods = window.PumpaktabModules;
  const Scanner = window.PumpaktabScanner;
  const { esc } = Api;

  const NAV_ITEMS = [
    { id: 'dash', icon: '📊', label: 'Dashboard' },
    { id: 'nilai', icon: '✍️', label: 'Penilaian' },
    { id: 'data', icon: '🎓', label: 'Data' },
    { id: 'agenda', icon: '📅', label: 'Agenda & Juknis' },
    { id: 'keuangan', icon: '💰', label: 'Keuangan' },
    { id: 'surat', icon: '✉️', label: 'Surat' },
    { id: 'feed', icon: '📢', label: 'Berita' },
    { id: 'set', icon: '⚙️', label: 'Pengaturan' },
  ];

  const SURAT_TEMPLATES = [
    {
      name: 'Undangan Rapat Panitia',
      cat: 'Undangan',
      num: `01/UND/PUMPAKTAB/${new Date().getFullYear()}`,
      body: "Assalamu'alaikum Wr. Wb.\n\nMengharap kehadiran Bapak/Ibu/Ustadz pada rapat koordinasi ujian PUMPAKTAB.\nHari/Tgl: ...\nWaktu: ...\nTempat: Kantor Madrasah\n\nWassalamu'alaikum Wr. Wb.",
    },
    {
      name: 'Edaran Jadwal Ujian',
      cat: 'Edaran',
      num: `02/EDR/PUMPAKTAB/${new Date().getFullYear()}`,
      body: "Assalamu'alaikum Wr. Wb.\n\nDengan ini kami sampaikan jadwal pelaksanaan Ujian Muhafadzoh & Taftisy semester ini agar dipersiapkan sebaik-baiknya.\n\nWassalamu'alaikum Wr. Wb.",
    },
    {
      name: 'Surat Tugas Penyimak/Korektor',
      cat: 'Tugas',
      num: `03/STG/PUMPAKTAB/${new Date().getFullYear()}`,
      body: "Assalamu'alaikum Wr. Wb.\n\nMenugaskan kepada Ustadz/Ustadzah untuk menjadi petugas ujian sesuai jadwal dan regu yang telah ditetapkan.\n\nWassalamu'alaikum Wr. Wb.",
    },
    {
      name: 'Pemberitahuan Peserta Remidi',
      cat: 'Pemberitahuan',
      num: `04/RMD/PUMPAKTAB/${new Date().getFullYear()}`,
      body: "Assalamu'alaikum Wr. Wb.\n\nMemberitahukan daftar santri peserta sesi Remidi Muhafadzoh & Taftisy. Mohon bimbingan wali kelas.\n\nWassalamu'alaikum Wr. Wb.",
    },
  ];

  function resolveInitialTheme() {
    const saved = localStorage.getItem(Api.STORAGE_KEYS.THEME);
    if (saved && Api.THEME_PRESETS.some((t) => t.id === saved)) return saved;
    if (saved === 'light') return 'aurora_sky_light';
    return 'midnight_neon';
  }

  function loadSession() {
    try {
      const raw = localStorage.getItem(Api.STORAGE_KEYS.SESSION);
      return raw ? JSON.parse(raw) : null;
    } catch (_) {
      return null;
    }
  }

  const state = {
    db: Api.loadCachedDatabase(),
    session: loadSession(),
    activeTab: 'dash',
    themeId: resolveInitialTheme(),
    visuals: Api.loadVisualAssets(),
    syncing: false,
    lastSyncText: 'Belum disinkron',
    installPromptEvent: null,
    timePolicy: null,
    studentAttendance: [],
    menuAccess: null,
    muhafadzohLimits: null,
    taftisyCurriculum: null,
    signatureDataUrl: '',
    biometricSupported: false,
    ui: {
      authMode: 'login',
      // Dashboard
      dashExam: 'utama_muhafadzoh',
      dashRemidiFilter: 'selected',
      dashGender: 'Semua (Pa/Pi)',
      dashSemester: '1',
      dashClass: 'Semua Kelas',
      dashRadarOpen: false,
      // Penilaian
      nilaiExam: 'utama_muhafadzoh',
      nilaiGender: 'Putra',
      nilaiSemester: '1',
      nilaiOnlyRemidi: true,
      nilaiRegu: 'Regu 1',
      nilaiClass: 'Semua Kelas',
      // Data Santri
      dataSearch: '',
      dataPhase: 'utama',
      dataGender: 'Semua (Pa/Pi)',
      dataClass: 'Semua Kelas',
      // Agenda & Absensi
      agendaSub: 'absensi_santri',
      sessionDate: Api.formatDateIso(),
      phase: 'utama',
      attClass: 'ALL',
      attGender: 'ALL',
      jadwalFilter: 'ALL',
      petugasRoleFilter: 'ALL',
      juknisCat: 'Semua',
      batasanMode: 'muhafadzoh',
      // Keuangan
      finSearch: '',
      finType: 'SEMUA',
      finStatus: 'SEMUA',
      finChartMode: 'PENGELUARAN',
      // Surat
      suratSub: 'arsip',
      suratDraftNum: '',
      suratDraftCat: 'Undangan',
      suratDraftTitle: '',
      suratDraftBody: '',
      // Feed
      feedSub: 'feed',
    },
  };

  function hydrateDerivedState() {
    state.timePolicy = Api.parseTimePolicy(state.db.settings);
    state.studentAttendance = Api.parseStudentAttendance(state.db.settings);
    state.menuAccess = Api.parseMenuAccess(state.db.settings);
    state.muhafadzohLimits = Api.mergeMuhafadzohLimits(state.db.settings?.customMuhafadzohLimits);
    state.taftisyCurriculum = Api.mergeTaftisyCurriculum(state.db.settings?.customTaftisyCurriculum);
    if (state.session) {
      const prof = (state.db.userProfiles || []).find((p) => p.accountKey === state.session.accountKey);
      if (prof) {
        if (prof.displayName) state.session.displayName = prof.displayName;
        if (prof.photoUrl) state.session.photoUrl = prof.photoUrl;
        saveSession(state.session);
      }
    }
  }

  function saveSession(session) {
    state.session = session;
    if (session) localStorage.setItem(Api.STORAGE_KEYS.SESSION, JSON.stringify(session));
    else localStorage.removeItem(Api.STORAGE_KEYS.SESSION);
  }

  function applyThemeAndVisuals() {
    const preset = Api.THEME_PRESETS.find((t) => t.id === state.themeId) || Api.THEME_PRESETS[0];
    document.body.setAttribute('data-theme', preset.id);
    localStorage.setItem(Api.STORAGE_KEYS.THEME, preset.id);

    const metaTheme = document.querySelector('meta[name="theme-color"]');
    if (metaTheme) metaTheme.setAttribute('content', preset.bg);

    if (state.visuals?.appBackground) {
      const overlay = preset.isDark ? 'rgba(6,11,22,0.72)' : 'rgba(255,255,255,0.76)';
      document.body.style.backgroundImage = `linear-gradient(${overlay}, ${overlay}), url("${state.visuals.appBackground}")`;
      document.body.style.backgroundSize = 'cover';
      document.body.style.backgroundPosition = 'center';
      document.body.style.backgroundAttachment = 'fixed';
    } else {
      document.body.style.backgroundImage = '';
    }
  }

  hydrateDerivedState();
  applyThemeAndVisuals();

  let toastTimer = null;
  function showToast(msg) {
    let el = document.getElementById('app-toast');
    if (!el) {
      el = document.createElement('div');
      el.id = 'app-toast';
      el.className = 'toast';
      document.body.appendChild(el);
    }
    el.textContent = msg;
    el.classList.remove('hidden');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.add('hidden'), 3200);
  }

  async function copyToClipboard(text, successMsg) {
    try {
      await navigator.clipboard.writeText(text);
      showToast(successMsg);
    } catch (_) {
      const ta = document.createElement('textarea');
      ta.value = text;
      ta.style.position = 'fixed';
      ta.style.opacity = '0';
      document.body.appendChild(ta);
      ta.select();
      document.execCommand('copy');
      ta.remove();
      showToast(successMsg);
    }
  }

  function compressImageFile(file, maxWidth = 480, quality = 0.82) {
    return new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = () => {
        const img = new Image();
        img.onload = () => {
          const scale = Math.min(1, maxWidth / Math.max(1, img.width));
          const canvas = document.createElement('canvas');
          canvas.width = Math.round(img.width * scale);
          canvas.height = Math.round(img.height * scale);
          const ctx = canvas.getContext('2d');
          ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
          resolve(canvas.toDataURL('image/jpeg', quality));
        };
        img.onerror = () => resolve(String(reader.result || ''));
        img.src = String(reader.result || '');
      };
      reader.onerror = reject;
      reader.readAsDataURL(file);
    });
  }

  let lastAutoSyncAt = 0;
  async function syncDatabase(silent = false) {
    if (state.syncing) return;
    state.syncing = true;
    render();
    try {
      const flushRes = await Api.flushOfflineQueue();
      if (flushRes.remaining > 0) {
        if (!silent) showToast(`Masih ada ${flushRes.remaining} antrean offline belum terkirim. Data lokal dipertahankan.`);
        return;
      }
      const fresh = await Api.fetchDatabase();
      state.db = fresh;
      hydrateDerivedState();
      lastAutoSyncAt = Date.now();
      state.lastSyncText = `Sinkron ${Api.formatTimeHms()}`;
      if (!silent) showToast('Database berhasil disinkronkan dari Google Sheets');
    } catch (err) {
      if (!silent) showToast(`Mode offline / gagal sinkron: ${err.message}`);
    } finally {
      state.syncing = false;
      render();
    }
  }

  function allowedMenusForRole(role) {
    const list = state.menuAccess?.[role] || Api.DEFAULT_MENU_ACCESS[role] || Api.DEFAULT_MENU_ACCESS.Panitia;
    if (role === 'Admin' && !list.includes('set')) return [...list, 'set'];
    return list;
  }

  // -----------------------------------------------------------------------
  // AUTH SCREEN (LOGIN & REGISTRASI)
  // -----------------------------------------------------------------------
  function renderAuth() {
    const isReg = state.ui.authMode === 'register';
    const profiles = state.db.userProfiles || [];
    const roleOptions = Api.ROLES;
    const logoSrc = state.visuals?.appLogo || './icon.svg';
    const bioEnrolled = Api.getBiometricState();
    const bioReady = Boolean(state.biometricSupported);

    return `
      <div class="login-wrap">
        <div class="login-card col" style="gap:14px;">
          <div class="row" style="gap:12px;">
            <img src="${esc(logoSrc)}" alt="PUMPAKTAB" width="52" height="52" style="border-radius:14px;object-fit:cover;" />
            <div>
              <div style="font-size:20px;font-weight:900;">PUMPAKTAB</div>
              <div style="font-size:12px;color:var(--muted);">1 Database Bersama APK Android & PWA</div>
            </div>
          </div>

          <div class="row">
            <button class="chip ${!isReg ? 'active' : ''}" data-action="set-auth-mode" data-value="login">Masuk Akun</button>
            <button class="chip ${isReg ? 'active' : ''}" data-action="set-auth-mode" data-value="register">Daftar Akun Baru</button>
            <button class="btn btn-sm" style="margin-left:auto;" data-action="sync-now">${state.syncing ? '⏳...' : '🔄 Sinkron'}</button>
          </div>

          ${
            !isReg
              ? `<form id="login-form" class="col" style="gap:10px;">
                  <div>
                    <label class="label">Pilih Role / Username Terdaftar</label>
                    <input class="input" name="accountKey" list="known-accounts" placeholder="Admin / Panitia / username..." value="${esc(bioEnrolled?.accountKey || 'Admin')}" required />
                    <datalist id="known-accounts">
                      ${roleOptions.map((r) => `<option value="${esc(r)}"></option>`).join('')}
                      ${profiles.map((p) => `<option value="${esc(p.accountKey)}">${esc(p.displayName)} (${esc(p.role)})</option>`).join('')}
                    </datalist>
                  </div>
                  <div>
                    <label class="label">Kata Sandi</label>
                    <input class="input" type="password" name="password" placeholder="Default: 123" required />
                  </div>
                  ${
                    bioReady
                      ? `<label class="row" style="font-size:12px;color:var(--muted);cursor:pointer;">
                          <input type="checkbox" name="enableBiometric" ${bioEnrolled ? 'checked' : ''} />
                          <span>Aktifkan Login Cepat Biometrik di perangkat ini</span>
                        </label>`
                      : ''
                  }
                  <button type="submit" class="btn btn-primary" style="width:100%;">Masuk ke PUMPAKTAB</button>
                  ${
                    bioReady && bioEnrolled
                      ? `<button type="button" class="btn btn-success" style="width:100%;" data-action="biometric-login">🔐 Login Cepat Biometrik: ${esc(bioEnrolled.displayName)} (${esc(bioEnrolled.role)})</button>`
                      : ''
                  }
                </form>`
              : `<form id="register-form" class="col" style="gap:10px;">
                  <div>
                    <label class="label">Nama Lengkap</label>
                    <input class="input" name="displayName" placeholder="Contoh: Ust. Ahmad Fauzi" required />
                  </div>
                  <div>
                    <label class="label">Username Login (Unik)</label>
                    <input class="input" name="accountKey" placeholder="Contoh: ahmad_penyimak" required />
                  </div>
                  <div>
                    <label class="label">Peran (Role)</label>
                    <select class="input" name="role">
                      ${roleOptions.map((r) => `<option value="${esc(r)}">${esc(r)}</option>`).join('')}
                    </select>
                  </div>
                  <div>
                    <label class="label">Kata Sandi</label>
                    <input class="input" type="password" name="password" minlength="3" required />
                  </div>
                  ${
                    bioReady
                      ? `<label class="row" style="font-size:12px;color:var(--muted);cursor:pointer;">
                          <input type="checkbox" name="enableBiometric" checked />
                          <span>Aktifkan Login Cepat Biometrik di perangkat ini</span>
                        </label>`
                      : ''
                  }
                  <button type="submit" class="btn btn-primary" style="width:100%;">Daftar & Masuk</button>
                </form>`
          }
        </div>
      </div>
    `;
  }

  // -----------------------------------------------------------------------
  // MAIN SHELL RENDER
  // -----------------------------------------------------------------------
  function render() {
    const root = document.getElementById('app-root');
    if (!root) return;

    if (!state.session) {
      root.innerHTML = renderAuth();
      bindEvents();
      return;
    }

    const allowed = allowedMenusForRole(state.session.role);
    if (!allowed.includes(state.activeTab)) state.activeTab = allowed[0] || 'dash';
    const navList = NAV_ITEMS.filter((n) => allowed.includes(n.id));
    const queueCount = Api.getOfflineQueue().length;
    const activeTheme = Api.THEME_PRESETS.find((t) => t.id === state.themeId) || Api.THEME_PRESETS[0];
    const logoSrc = state.visuals?.appLogo || './icon.svg';
    const avatarSrc = state.session.photoUrl || state.visuals?.profilePhoto || '';
    const pendingNotifCount = (state.db.pengingatSuratData || []).filter((r) => !r.acknowledged).length;

    let pageHtml = '';
    if (state.activeTab === 'dash') pageHtml = Core.renderDashboard(state);
    else if (state.activeTab === 'nilai') pageHtml = Core.renderPenilaian(state);
    else if (state.activeTab === 'data') pageHtml = Core.renderDataSantri(state);
    else if (state.activeTab === 'agenda') pageHtml = Mods.renderAgenda(state);
    else if (state.activeTab === 'keuangan') pageHtml = Mods.renderKeuangan(state);
    else if (state.activeTab === 'surat') pageHtml = Mods.renderSurat(state);
    else if (state.activeTab === 'feed') pageHtml = Mods.renderFeed(state);
    else if (state.activeTab === 'set') pageHtml = Mods.renderSettings(state);

    root.innerHTML = `
      <div class="app-shell">
        <aside class="sidebar no-print">
          <div class="brand-row">
            <img src="${esc(logoSrc)}" alt="Logo PUMPAKTAB" />
            <div style="min-width:0;">
              <div class="brand-title">PUMPAKTAB</div>
              <div class="brand-sub" style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${esc(state.session.displayName)} • ${esc(state.session.role)}</div>
            </div>
          </div>
          ${navList
            .map(
              (n) =>
                `<button class="nav-btn ${state.activeTab === n.id ? 'active' : ''}" data-action="go-tab" data-value="${n.id}">
                  <span>${n.icon}</span>
                  <span style="flex:1;text-align:left;">${n.label}</span>
                  ${n.id === 'feed' && pendingNotifCount > 0 ? `<span class="badge badge-danger">${pendingNotifCount}</span>` : ''}
                </button>`
            )
            .join('')}
          <div style="margin-top:auto;padding-top:10px;border-top:1px solid var(--border);" class="col">
            <div style="font-size:11px;color:var(--muted);padding:0 6px;">${esc(state.lastSyncText)}</div>
            <button class="btn btn-sm" data-action="sync-now">${state.syncing ? '⏳ Sinkron...' : '🔄 Sinkron Sheets'}</button>
            ${queueCount > 0 ? `<button class="btn btn-sm btn-warning" data-action="flush-queue">☁️ Kirim Antrean (${queueCount})</button>` : ''}
          </div>
        </aside>

        <div class="main-area">
          <header class="topbar no-print">
            <div class="row">
              ${
                avatarSrc
                  ? `<img src="${esc(avatarSrc)}" alt="Profil" class="avatar" style="width:30px;height:30px;" />`
                  : `<span class="avatar" style="width:30px;height:30px;font-size:11px;background:${esc(Api.distinctColorForKey(state.session.displayName))};">${esc(Api.initialsOf(state.session.displayName))}</span>`
              }
              <strong>${esc(NAV_ITEMS.find((n) => n.id === state.activeTab)?.label || 'PUMPAKTAB')}</strong>
              <span class="badge badge-success">${esc(state.session.role)}</span>
            </div>
            <div class="row">
              ${state.installPromptEvent ? `<button class="btn btn-sm btn-primary" data-action="install-pwa">📲 Install</button>` : ''}
              <button class="btn btn-sm" data-action="sync-now" title="Sinkronkan">${state.syncing ? '⏳' : '🔄'}</button>
              <button class="btn btn-sm" data-action="toggle-theme-polarity" title="Ganti Gelap/Terang">${activeTheme.isDark ? '☀️' : '🌙'}</button>
            </div>
          </header>

          <main class="content">
            ${pageHtml}
          </main>
        </div>

        <nav class="bottom-nav no-print">
          ${navList
            .map(
              (n) =>
                `<button class="${state.activeTab === n.id ? 'active' : ''}" data-action="go-tab" data-value="${n.id}">
                  <span style="font-size:16px;">${n.icon}</span><span>${n.label.split(' ')[0]}</span>
                </button>`
            )
            .join('')}
        </nav>
      </div>
    `;

    bindEvents();
  }

  // -----------------------------------------------------------------------
  // MODALS HELPER
  // -----------------------------------------------------------------------
  function openModal(title, bodyHtml, { wide = false } = {}) {
    closeModal();
    const wrap = document.createElement('div');
    wrap.id = 'app-modal-root';
    wrap.className = 'modal-backdrop';
    wrap.innerHTML = `
      <div class="modal-card ${wide ? 'modal-card-wide' : ''} col" style="gap:12px;">
        <div class="row-between no-print">
          <h3 class="card-title">${esc(title)}</h3>
          <button class="btn btn-sm" id="modal-close-btn">✕</button>
        </div>
        <div>${bodyHtml}</div>
      </div>
    `;
    document.body.appendChild(wrap);
    document.body.classList.add('printing-modal');
    wrap.addEventListener('click', (e) => {
      if (e.target === wrap) closeModal();
    });
    document.getElementById('modal-close-btn').onclick = closeModal;
    return wrap;
  }

  function closeModal() {
    const el = document.getElementById('app-modal-root');
    if (el) el.remove();
    document.body.classList.remove('printing-modal');
  }

  // -----------------------------------------------------------------------
  // DETEKSI PEROLEHAN SANTRI DETAIL (FASE PRA, UTAMA & REMIDI — PARITY APK)
  // -----------------------------------------------------------------------
  function renderPhaseAchievementBlock({ phaseTitle, accentVar, scoreObj, checksObj, curriculum, treatEmptyAsGhoib, emptySubtitle = 'Belum dinilai' }) {
    const bayanRaw = String(scoreObj?.bayan || '').trim().toUpperCase();
    const scoreRaw = String(scoreObj?.score || '').trim();
    const bayanFullLabel =
      bayanRaw === 'J'
        ? 'Jayyid (J)'
        : bayanRaw === 'M'
        ? 'Mutawasit (M)'
        : bayanRaw === 'R'
        ? "Rodi' (R)"
        : bayanRaw === 'G'
        ? 'Ghoib (G)'
        : treatEmptyAsGhoib
        ? 'Ghoib (Belum Ujian)'
        : emptySubtitle;
    const muhBadgeCls =
      bayanRaw === 'J'
        ? 'badge-success'
        : bayanRaw === 'M'
        ? 'badge-info'
        : bayanRaw === 'R'
        ? 'badge-secondary'
        : bayanRaw === 'G' || treatEmptyAsGhoib
        ? 'badge-danger'
        : 'badge-info';

    const checks = checksObj || {};
    const hasChecks = Object.keys(checks).length > 0;
    const checkedCount = curriculum.filter((b) => checks[b] === true).length;
    const missingBooks = curriculum.filter((b) => checks[b] !== true);
    const tafStatus = !hasChecks
      ? treatEmptyAsGhoib
        ? 'Ghoib'
        : emptySubtitle
      : curriculum.length && checkedCount === curriculum.length
      ? 'Tam'
      : `Naqish (${checkedCount}/${curriculum.length})`;
    const tafBadgeCls =
      tafStatus === 'Tam'
        ? 'badge-success'
        : tafStatus.startsWith('Naqish')
        ? 'badge-warning'
        : tafStatus === 'Ghoib'
        ? 'badge-danger'
        : 'badge-info';

    return `
      <div class="stat-tile col" style="gap:10px;border-color:color-mix(in srgb,${accentVar} 42%,transparent);">
        <div style="font-weight:900;font-size:13px;color:${accentVar};">🎓 ${esc(phaseTitle)}</div>

        <div class="card row-between" style="padding:10px 12px;">
          <div>
            <div style="font-size:11px;color:var(--muted);">Muhafadzoh</div>
            <div style="font-weight:800;font-size:14px;">Hafalan: ${esc(bayanRaw === 'G' || !scoreRaw ? '-' : scoreRaw)}</div>
          </div>
          <span class="badge ${muhBadgeCls}" style="font-size:12px;padding:5px 10px;">${esc(bayanFullLabel)}</span>
        </div>

        <div class="card col" style="padding:10px 12px;gap:8px;">
          <div class="row-between">
            <div>
              <div style="font-size:11px;color:var(--muted);">Taftisy Kitab</div>
              <div style="font-weight:800;font-size:13px;">Tuntas: ${hasChecks ? checkedCount : 0} / ${curriculum.length} kitab</div>
            </div>
            <span class="badge ${tafBadgeCls}" style="font-size:12px;padding:5px 10px;">${esc(tafStatus)}</span>
          </div>
          ${
            curriculum.length
              ? `<div class="row" style="gap:6px;">
                  ${curriculum
                    .map((book) => {
                      const ok = checks[book] === true;
                      return `<span class="kitab-chip ${ok ? 'kitab-chip-ok' : 'kitab-chip-miss'}">${ok ? '✓' : '✕'} ${esc(book)}</span>`;
                    })
                    .join('')}
                </div>`
              : ''
          }
          ${
            hasChecks && missingBooks.length
              ? `<div style="font-size:11px;color:var(--danger);font-weight:700;">Kitab kurang: ${esc(missingBooks.join(', '))}</div>`
              : ''
          }
        </div>
      </div>`;
  }

  function openStudentAchievementDetail(student) {
    if (!student) return;
    const typeKey = Api.getStudentTypeKey(student, state.taftisyCurriculum);
    const curriculum = state.taftisyCurriculum[typeKey] || [];
    const accent = Api.distinctColorForKey(student.id || student.name);
    const exam = state.db.examData || {};

    const praScore = exam?.pra?.scores?.[student.id] || null;
    const praChecks = exam?.pra?.checks?.[student.id] || {};
    const utamaScore = exam?.utama?.scores?.[student.id] || null;
    const utamaChecks = exam?.utama?.checks?.[student.id] || {};
    const remidiScore = exam?.remidi?.scores?.[student.id] || null;
    const remidiChecks = exam?.remidi?.checks?.[student.id] || {};

    const needRemidiMuh = Api.isMuhafadzohRemidiParticipant(utamaScore?.bayan);
    const needRemidiTaf = Api.isTaftisyRemidiParticipant(student, utamaChecks, state.taftisyCurriculum);
    const isRemidiParticipant = needRemidiMuh || needRemidiTaf;
    const hasRemidiData =
      Boolean(remidiScore && (String(remidiScore.score || '').trim() || String(remidiScore.bayan || '').trim())) ||
      Object.keys(remidiChecks).length > 0;

    const remidiReasons = [];
    if (needRemidiMuh) {
      const b = String(utamaScore?.bayan || '').trim().toUpperCase();
      remidiReasons.push(`Muhafadzoh Utama (${b === 'R' ? "Rodi'" : 'Ghoib'})`);
    }
    if (needRemidiTaf) {
      const reason = !Object.keys(utamaChecks).length ? 'Ghoib' : 'Naqish';
      remidiReasons.push(`Taftisy Utama (${reason})`);
    }

    const mergedRemidiChecks = { ...utamaChecks };
    Object.keys(remidiChecks).forEach((k) => {
      if (remidiChecks[k]) mergedRemidiChecks[k] = true;
    });

    const modal = openModal(
      'Detail Perolehan Santri',
      `
      <div class="col" style="gap:12px;">
        <div class="stat-tile row" style="gap:12px;border-color:${esc(accent)};background:color-mix(in srgb,${esc(accent)} 14%,transparent);">
          <div class="avatar" style="width:46px;height:46px;font-size:15px;background:${esc(accent)};">${esc(Api.initialsOf(student.name))}</div>
          <div style="min-width:0;flex:1;">
            <div style="font-weight:900;font-size:16px;">${esc(student.name)}</div>
            <div style="font-size:12px;color:var(--muted);">Kelas ${esc(student.classId)} • ${esc(student.gender)} • Tipe ${esc(typeKey)} • ID ${esc(student.id)}</div>
          </div>
        </div>

        <div class="stat-tile col" style="gap:3px;border-color:${isRemidiParticipant ? 'var(--warning)' : 'var(--success)'};background:color-mix(in srgb,${isRemidiParticipant ? 'var(--warning)' : 'var(--success)'} 13%,transparent);">
          <div style="font-weight:800;font-size:13px;color:${isRemidiParticipant ? 'var(--warning)' : 'var(--success)'};">
            ${isRemidiParticipant ? '⚠️ Peserta Remidi Ujian Utama' : '✅ Tuntas Ujian Utama'}
          </div>
          <div style="font-size:12px;color:var(--muted);">
            ${
              isRemidiParticipant
                ? `Wajib remidi: ${esc(remidiReasons.join(' & '))}`
                : 'Muhafadzoh Utama & Taftisy Utama sudah memenuhi syarat lulus.'
            }
          </div>
        </div>

        ${renderPhaseAchievementBlock({
          phaseTitle: 'FASE PRA (Pra Muhafadzoh & Pra Taftisy)',
          accentVar: 'var(--primary)',
          scoreObj: praScore,
          checksObj: praChecks,
          curriculum,
          treatEmptyAsGhoib: false,
        })}

        ${renderPhaseAchievementBlock({
          phaseTitle: 'FASE UTAMA (Muhafadzoh & Taftisy Utama)',
          accentVar: 'var(--accent)',
          scoreObj: utamaScore,
          checksObj: utamaChecks,
          curriculum,
          treatEmptyAsGhoib: true,
        })}

        ${
          isRemidiParticipant || hasRemidiData
            ? renderPhaseAchievementBlock({
                phaseTitle: 'HASIL REMIDI (Perbaikan Ujian Utama)',
                accentVar: 'var(--warning)',
                scoreObj: remidiScore,
                checksObj: Object.keys(remidiChecks).length ? mergedRemidiChecks : {},
                curriculum,
                treatEmptyAsGhoib: false,
                emptySubtitle: 'Belum ada catatan nilai remidi',
              })
            : ''
        }

        <div class="col no-print" style="gap:8px;margin-top:4px;">
          <div class="row">
            <button type="button" class="btn btn-primary" id="ach-detail-download-pdf" style="flex:1.4;">📄 Unduh PDF Perolehan</button>
            <button type="button" class="btn btn-success" id="ach-detail-share-qr" style="flex:1;">📤 Bagikan QR</button>
          </div>
          <div class="row">
            <button type="button" class="btn" id="ach-detail-close" style="flex:1;">Tutup</button>
            <button type="button" class="btn" id="ach-detail-scan-another" style="flex:1.4;">📷 Scan QR Lain</button>
          </div>
        </div>
      </div>`,
      { wide: true }
    );

    modal.querySelector('#ach-detail-download-pdf').onclick = () => {
      openStudentAchievementPdfReport(student);
    };
    modal.querySelector('#ach-detail-share-qr').onclick = async () => {
      await shareStudentQrCard(student);
    };
    modal.querySelector('#ach-detail-close').onclick = closeModal;
    modal.querySelector('#ach-detail-scan-another').onclick = () => {
      closeModal();
      launchAchievementScanner();
    };
  }

  async function shareStudentQrCard(student) {
    if (!student) return;
    try {
      showToast('Menyiapkan Kartu QR Santri...');
      const res = await Api.shareOrDownloadQrCard({
        title: 'KARTU QR & BARCODE SANTRI',
        subtitle: `PUMPAKTAB • KELAS ${String(student.classId || '').toUpperCase()} (${String(student.gender || '').toUpperCase()})`,
        payload: Api.buildStudentQrPayload(student),
        codeLabel: `SNT-${student.id}`,
        name: student.name,
        meta: `Kelas ${student.classId} • ${student.gender} • ID ${student.id}`,
        footer: 'Scan QR untuk Absensi Cepat & Deteksi Perolehan Santri',
        accentColor: Api.distinctColorForKey(student.id || student.name),
        filenameBase: `QR_Santri_${student.name}_${student.id}`,
        shareText: `Kartu QR Santri PUMPAKTAB: ${student.name} (Kelas ${student.classId})`,
      });
      if (res.method === 'download') showToast(`Kartu QR diunduh (${res.fileName}) — siap dibagikan!`);
      else if (res.method === 'share') showToast(`Kartu QR ${student.name} dibagikan!`);
    } catch (err) {
      showToast(`Gagal membagikan QR: ${err.message || err}`);
    }
  }

  async function shareOfficerQrCard(officer) {
    if (!officer) return;
    try {
      showToast('Menyiapkan Kartu QR Petugas...');
      const res = await Api.shareOrDownloadQrCard({
        title: 'KARTU QR ABSENSI PETUGAS',
        subtitle: `PUMPAKTAB • ${String(officer.dutyRole || 'PETUGAS').toUpperCase()} (${String(officer.phase || '').toUpperCase()})`,
        payload: Api.buildOfficerQrPayload(officer),
        name: officer.officerName,
        meta: `${officer.classOrRegu || '-'} • ${officer.examType || ''}`,
        footer: 'Scan QR di menu Absensi untuk otomatis tercatat HADIR',
        accentColor: '#0f172a',
        filenameBase: `QR_Petugas_${officer.officerName}_${officer.id}`,
        shareText: `Kartu QR Petugas PUMPAKTAB: ${officer.officerName} (${officer.dutyRole})`,
      });
      if (res.method === 'download') showToast(`Kartu QR petugas diunduh (${res.fileName})`);
      else if (res.method === 'share') showToast(`Kartu QR ${officer.officerName} dibagikan!`);
    } catch (err) {
      showToast(`Gagal membagikan QR: ${err.message || err}`);
    }
  }

  function openStudentAchievementPdfReport(student) {
    if (!student) return;
    const typeKey = Api.getStudentTypeKey(student, state.taftisyCurriculum);
    const curriculum = state.taftisyCurriculum[typeKey] || [];
    const exam = state.db.examData || {};
    const praScore = exam?.pra?.scores?.[student.id] || null;
    const praChecks = exam?.pra?.checks?.[student.id] || {};
    const utamaScore = exam?.utama?.scores?.[student.id] || null;
    const utamaChecks = exam?.utama?.checks?.[student.id] || {};
    const remidiScore = exam?.remidi?.scores?.[student.id] || null;
    const remidiChecks = exam?.remidi?.checks?.[student.id] || {};

    const needRemidiMuh = Api.isMuhafadzohRemidiParticipant(utamaScore?.bayan);
    const needRemidiTaf = Api.isTaftisyRemidiParticipant(student, utamaChecks, state.taftisyCurriculum);
    const isRemidiParticipant = needRemidiMuh || needRemidiTaf;
    const remidiReasons = [];
    if (needRemidiMuh) {
      const b = String(utamaScore?.bayan || '').trim().toUpperCase();
      remidiReasons.push(`Muhafadzoh Utama (${b === 'R' ? "Rodi'" : 'Ghoib'})`);
    }
    if (needRemidiTaf) {
      remidiReasons.push(`Taftisy Utama (${!Object.keys(utamaChecks).length ? 'Ghoib' : 'Naqish'})`);
    }
    const mergedRemidiChecks = { ...utamaChecks };
    Object.keys(remidiChecks).forEach((k) => { if (remidiChecks[k]) mergedRemidiChecks[k] = true; });

    const logo = state.visuals?.blangkoLogo || state.visuals?.appLogo || './icon.svg';
    const printedAt = `${Api.formatDateIso()} ${Api.formatTimeHms()}`;

    const renderPdfPhase = (headerTitle, headerBg, scoreObj, checksObj, treatEmptyAsGhoib, emptySubtitle = 'Belum dinilai') => {
      const b = String(scoreObj?.bayan || '').trim().toUpperCase();
      const sc = String(scoreObj?.score || '').trim();
      const bayanLbl =
        b === 'J' ? 'Jayyid (J)' : b === 'M' ? 'Mutawasit (M)' : b === 'R' ? "Rodi' (R)" : b === 'G' ? 'Ghoib (G)' : treatEmptyAsGhoib ? 'Ghoib (Belum Ujian)' : emptySubtitle;
      const hafalan = b === 'G' || !sc ? '-' : sc;
      const checks = checksObj || {};
      const hasChecks = Object.keys(checks).length > 0;
      const cnt = curriculum.filter((k) => checks[k] === true).length;
      const missing = curriculum.filter((k) => checks[k] !== true);
      const tafStatus = !hasChecks
        ? treatEmptyAsGhoib ? 'Ghoib' : emptySubtitle
        : curriculum.length && cnt === curriculum.length ? 'Tam' : `Naqish (${cnt}/${curriculum.length})`;

      return `
        <div style="border:1px solid #cbd5e1;border-radius:10px;overflow:hidden;margin-bottom:12px;page-break-inside:avoid;">
          <div style="background:${headerBg};color:#fff;padding:7px 12px;font-weight:800;font-size:12px;">${esc(headerTitle)}</div>
          <div style="padding:10px 12px;background:#fff;color:#0f172a;font-size:12px;">
            <div style="display:flex;justify-content:space-between;padding:4px 0;border-bottom:1px solid #e2e8f0;">
              <span><strong>Muhafadzoh:</strong> Hafalan ${esc(hafalan)}</span>
              <span><strong>Al-Bayan:</strong> ${esc(bayanLbl)}</span>
            </div>
            <div style="display:flex;justify-content:space-between;padding:6px 0 4px;">
              <span><strong>Taftisy Kitab:</strong> Tuntas ${hasChecks ? cnt : 0}/${curriculum.length} kitab</span>
              <span><strong>Status:</strong> ${esc(tafStatus)}</span>
            </div>
            ${
              curriculum.length
                ? `<div style="display:flex;flex-wrap:wrap;gap:5px;margin-top:6px;">
                    ${curriculum
                      .map((bk) => {
                        const ok = checks[bk] === true;
                        return `<span style="padding:2px 7px;border-radius:6px;font-size:10.5px;font-weight:700;border:1px solid ${ok ? '#16a34a' : '#dc2626'};background:${ok ? '#f0fdf4' : '#fef2f2'};color:${ok ? '#15803d' : '#b91c1c'};">${ok ? '✓' : '✕'} ${esc(bk)}</span>`;
                      })
                      .join('')}
                  </div>`
                : ''
            }
            ${
              hasChecks && missing.length
                ? `<div style="margin-top:6px;font-size:11px;color:#b91c1c;font-weight:700;">Kitab kurang: ${esc(missing.join(', '))}</div>`
                : ''
            }
          </div>
        </div>`;
    };

    const modal = openModal(
      `PDF Perolehan — ${student.name}`,
      `
      <style>@media print { @page { size: A4 portrait; margin: 12mm; } }</style>
      <div class="row-between no-print" style="margin-bottom:10px;">
        <span style="font-size:12px;color:var(--muted);">Pilih <strong>Simpan sebagai PDF</strong> pada dialog cetak untuk mengunduh berkas PDF.</span>
        <div class="row">
          <button type="button" class="btn btn-sm" id="pdf-back-detail">← Kembali</button>
          <button type="button" class="btn btn-primary" id="pdf-trigger-print">📄 Unduh / Simpan PDF</button>
        </div>
      </div>
      <div style="background:#fff;color:#0f172a;padding:18px;border-radius:12px;border:1px solid #cbd5e1;">
        <div style="display:flex;align-items:center;gap:12px;border-bottom:2px solid #0b4f3a;padding-bottom:10px;margin-bottom:12px;">
          <img src="${esc(logo)}" alt="Logo" width="44" height="44" style="object-fit:contain;" />
          <div style="flex:1;text-align:center;">
            <div style="font-weight:900;font-size:15px;color:#0b4f3a;">LAPORAN DETAIL PEROLEHAN SANTRI PUMPAKTAB</div>
            <div style="font-size:11px;color:#475569;">Rincian Lengkap Fase Pra, Fase Utama, dan Hasil Remidi</div>
            <div style="font-size:10px;color:#64748b;">Dicetak: ${esc(printedAt)}</div>
          </div>
        </div>

        <div style="background:#f8fafc;border:1px solid #cbd5e1;border-radius:10px;padding:10px 12px;margin-bottom:12px;">
          <div style="font-weight:900;font-size:15px;">${esc(student.name)}</div>
          <div style="font-size:11.5px;color:#334155;margin-top:2px;">ID Santri: ${esc(student.id)} • Kelas ${esc(student.classId)} • ${esc(student.gender)} • Tipe Kurikulum ${esc(typeKey)}</div>
          <div style="margin-top:5px;font-size:11.5px;font-weight:800;color:${isRemidiParticipant ? '#b45309' : '#047857'};">
            ${isRemidiParticipant ? `STATUS: PESERTA REMIDI — Wajib: ${esc(remidiReasons.join(' & '))}` : 'STATUS: TUNTAS UJIAN UTAMA (Muhafadzoh & Taftisy Utama lulus)'}
          </div>
        </div>

        ${renderPdfPhase('FASE PRA (Pra Muhafadzoh & Pra Taftisy)', '#0369a1', praScore, praChecks, false)}
        ${renderPdfPhase('FASE UTAMA (Muhafadzoh & Taftisy Utama)', '#0b4f3a', utamaScore, utamaChecks, true)}
        ${renderPdfPhase(
          'HASIL REMIDI (Perbaikan Ujian Utama)',
          '#b45309',
          remidiScore,
          Object.keys(remidiChecks).length ? mergedRemidiChecks : {},
          false,
          isRemidiParticipant ? 'Belum ada catatan nilai remidi' : 'Tidak perlu remidi'
        )}

        <div style="font-size:10px;color:#64748b;margin-top:8px;">
          Dokumen resmi hasil deteksi QR PUMPAKTAB • Peserta remidi mencakup santri Rodi' (R), Naqish, dan Ghoib pada Ujian Utama.
        </div>
      </div>`,
      { wide: true }
    );

    modal.querySelector('#pdf-back-detail').onclick = () => openStudentAchievementDetail(student);
    modal.querySelector('#pdf-trigger-print').onclick = () => window.print();
    setTimeout(() => {
      try { window.print(); } catch (_) {}
    }, 250);
  }

  function launchAchievementScanner() {
    Scanner.openAchievementScanner({
      students: state.db.students || [],
      onStudentSelected: (student) => {
        openStudentAchievementDetail(student);
      },
      onClose: () => {},
    });
  }

  // -----------------------------------------------------------------------
  // PERSISTENCE HELPERS (SYNC WITH APK KEYS)
  // -----------------------------------------------------------------------
  async function persistSettingKey(key, value) {
    if (!state.db.settings) state.db.settings = {};
    state.db.settings[key] = value;
    Api.saveCachedDatabase(state.db);
    return Api.postAction('saveSetting', { key, value });
  }

  async function persistStudentAttendanceList(updatedList) {
    state.studentAttendance = updatedList;
    await persistSettingKey('student_attendance_json', JSON.stringify(updatedList));
  }

  async function saveAttendanceTimePolicy(studentLateCutoff, officerLateCutoff, autoDetect = true) {
    const normalized = {
      studentLateCutoff: Api.normalizeCutoffTime(studentLateCutoff, '07:30'),
      officerLateCutoff: Api.normalizeCutoffTime(officerLateCutoff, '07:15'),
      autoDetectLateOnScan: autoDetect,
      updatedBy: state.session?.displayName || 'Admin',
      updatedAt: Date.now(),
    };
    state.timePolicy = normalized;
    const res = await persistSettingKey('attendance_time_policy_json', JSON.stringify(normalized));
    showToast(
      res.queued
        ? `Batas telat disimpan lokal (antrean offline): Santri ${normalized.studentLateCutoff}`
        : `Batas telat sinkron: Santri ${normalized.studentLateCutoff} • Petugas ${normalized.officerLateCutoff}`
    );
    render();
  }

  async function persistMuhafadzohLimits() {
    const encoded = Api.encodeMuhafadzohLimits(state.muhafadzohLimits);
    await persistSettingKey('customMuhafadzohLimits', encoded);
    render();
  }

  async function persistTaftisyCurriculum() {
    const encoded = Api.encodeTaftisyCurriculum(state.taftisyCurriculum);
    await persistSettingKey('customTaftisyCurriculum', encoded);
    render();
  }

  // -----------------------------------------------------------------------
  // RAPID GRADING POPUP (100% PARITY DENGAN PenilaianScreen.kt)
  // -----------------------------------------------------------------------
  function openGradingPopup(index) {
    const scope = state._penilaianScope || Core.computePenilaianScope(state);
    const list = scope.displayStudents || [];
    if (!list.length || index < 0 || index >= list.length) {
      closeModal();
      return;
    }

    const student = list[index];
    const phase = scope.phase;
    const typeKey = Api.getStudentTypeKey(student, state.taftisyCurriculum);
    if (!state.db.examData) state.db.examData = {};
    if (!state.db.examData[phase]) state.db.examData[phase] = { scores: {}, checks: {} };

    let utamaRefText = '';
    if (scope.isRemidi) {
      if (scope.isTaftisy) {
        const curr = state.taftisyCurriculum[typeKey] || [];
        const uChecks = state.db.examData?.utama?.checks?.[student.id] || {};
        const missing = curr.filter((k) => uChecks[k] !== true);
        utamaRefText = !Object.keys(uChecks).length
          ? 'Nilai Utama: Ghoib'
          : !missing.length
          ? 'Nilai Utama: Tam'
          : `Utama Kurang: ${missing.join(', ')}`;
      } else {
        const uSc = state.db.examData?.utama?.scores?.[student.id];
        utamaRefText = `Nilai Utama: ${uSc?.score || '-'} (${uSc?.bayan || 'G'})`;
      }
    }

    if (!scope.isTaftisy) {
      const lim = state.muhafadzohLimits[typeKey]?.[scope.semester] || null;
      const arab = Api.isArabicLimit(lim);
      const existing = state.db.examData[phase].scores[student.id] || { score: '', bayan: '' };
      let currentScore = existing.score || '';
      let currentBayan = String(existing.bayan || '').toUpperCase();

      const modal = openModal(
        `Nilai Muhafadzoh (${index + 1}/${list.length})`,
        `
        <div class="col" style="gap:12px;">
          <div class="stat-tile col" style="gap:3px;">
            <strong style="font-size:16px;">${esc(student.name)}</strong>
            <div style="font-size:12px;color:var(--muted);">Kelas ${esc(student.classId)} • Tipe ${esc(typeKey)} • ${esc(scope.examKind.label)}</div>
            ${utamaRefText ? `<div><span class="badge badge-warning" style="margin-top:4px;">${esc(utamaRefText)}</span></div>` : ''}
            ${
              lim
                ? `<div class="${arab ? 'rtl-arabic' : ''}" style="font-size:12px;color:var(--primary);margin-top:4px;">
                    ${esc(lim.nadhom)} — R: ${esc(lim.r)} | M: ${esc(lim.m)} | J: ${esc(lim.j)}
                   </div>`
                : ''
            }
          </div>

          <div>
            <label class="label">${arab ? "Maqro' / Lafadz Tasrif" : 'Jumlah Bait / Angka Hafalan (Auto-Bayan)'}</label>
            <input id="popup-muh-score" class="input ${arab ? 'rtl-arabic' : ''}" value="${esc(currentScore)}" ${currentBayan === 'G' ? 'disabled' : ''} placeholder="${arab ? 'Ketik lafadz...' : 'Contoh: 92'}" />
          </div>

          <div>
            <label class="label">Pilih Predikat Al-Bayan</label>
            <div class="grid-4" id="popup-bayan-grid">
              ${[
                ['R', "Rodi'", 'var(--secondary)'],
                ['M', 'Mutawasit', 'var(--primary)'],
                ['J', 'Jayyid', 'var(--success)'],
                ['G', 'Ghoib', 'var(--danger)'],
              ]
                .map(
                  ([code, lbl, clr]) => `
                  <button type="button" class="btn" data-pick-bayan="${code}" style="flex-direction:column;padding:12px 6px;border-color:${currentBayan === code ? clr : 'var(--border)'};background:${currentBayan === code ? `color-mix(in srgb,${clr} 22%,transparent)` : 'var(--surface-2)'};">
                    <span style="font-size:18px;font-weight:900;color:${clr};">${code}</span>
                    <span style="font-size:10px;color:var(--muted);">${lbl}</span>
                  </button>`
                )
                .join('')}
            </div>
          </div>

          <div class="row" style="justify-content:flex-end;">
            <button type="button" class="btn" id="popup-save-close">Tutup</button>
            ${
              index + 1 < list.length
                ? `<button type="button" class="btn btn-primary" id="popup-save-next">Simpan & Lanjut →</button>`
                : `<button type="button" class="btn btn-primary" id="popup-save-next">Selesai ✓</button>`
            }
          </div>
        </div>`
      );

      const refreshBayanHighlight = () => {
        const colors = { R: 'var(--secondary)', M: 'var(--primary)', J: 'var(--success)', G: 'var(--danger)' };
        modal.querySelectorAll('[data-pick-bayan]').forEach((b) => {
          const code = b.getAttribute('data-pick-bayan');
          const clr = colors[code];
          b.style.borderColor = currentBayan === code ? clr : 'var(--border)';
          b.style.background = currentBayan === code ? `color-mix(in srgb,${clr} 22%,transparent)` : 'var(--surface-2)';
        });
        scoreInp.disabled = currentBayan === 'G';
      };

      const scoreInp = modal.querySelector('#popup-muh-score');
      if (currentBayan !== 'G') {
        scoreInp.focus();
        scoreInp.select();
      }
      scoreInp.oninput = () => {
        currentScore = scoreInp.value;
        const auto = Api.calculateAlBayan(currentScore, lim);
        if (auto) {
          currentBayan = auto;
          refreshBayanHighlight();
        }
      };

      modal.querySelectorAll('[data-pick-bayan]').forEach((b) => {
        b.onclick = () => {
          const picked = b.getAttribute('data-pick-bayan');
          currentBayan = currentBayan === picked ? '' : picked;
          if (currentBayan === 'G') {
            currentScore = '';
            scoreInp.value = '';
          }
          refreshBayanHighlight();
        };
      });

      const commit = () => {
        state.db.examData[phase].scores[student.id] = {
          score: currentBayan === 'G' ? '' : String(currentScore || '').trim(),
          bayan: currentBayan,
        };
        Api.saveCachedDatabase(state.db);
        render();
      };

      modal.querySelector('#popup-save-close').onclick = () => {
        commit();
        closeModal();
      };
      modal.querySelector('#popup-save-next').onclick = () => {
        commit();
        if (index + 1 < list.length) openGradingPopup(index + 1);
        else closeModal();
      };
    } else {
      // TAFTISY POPUP
      const curr = state.taftisyCurriculum[typeKey] || [];
      const existing = { ...(state.db.examData[phase].checks[student.id] || {}) };
      const modal = openModal(
        `Ceklis Taftisy (${index + 1}/${list.length})`,
        `
        <div class="col" style="gap:12px;">
          <div class="stat-tile col" style="gap:3px;">
            <strong style="font-size:16px;">${esc(student.name)}</strong>
            <div style="font-size:12px;color:var(--muted);">Kelas ${esc(student.classId)} • Tipe ${esc(typeKey)} • ${curr.length} Kitab</div>
            ${utamaRefText ? `<div><span class="badge badge-warning" style="margin-top:4px;">${esc(utamaRefText)}</span></div>` : ''}
          </div>

          <div class="row">
            <button type="button" class="btn btn-sm btn-success" id="taf-check-all" style="flex:1;">✓ Tandai Semua Tam</button>
            <button type="button" class="btn btn-sm btn-danger" id="taf-clear-all" style="flex:1;">✕ Kosongkan</button>
          </div>

          <div class="col" style="gap:8px;" id="taf-kitab-list">
            ${curr
              .map(
                (book, bi) => `
                <label class="stat-tile row-between" style="cursor:pointer;">
                  <span style="font-weight:700;font-size:13px;">${bi + 1}. ${esc(book)}</span>
                  <input type="checkbox" data-taf-book="${esc(book)}" ${existing[book] === true ? 'checked' : ''} style="width:22px;height:22px;accent-color:var(--success);" />
                </label>`
              )
              .join('')}
          </div>

          <div class="row" style="justify-content:flex-end;">
            <button type="button" class="btn" id="popup-save-close">Simpan</button>
            ${
              index + 1 < list.length
                ? `<button type="button" class="btn btn-primary" id="popup-save-next">Simpan & Lanjut →</button>`
                : `<button type="button" class="btn btn-primary" id="popup-save-next">Selesai ✓</button>`
            }
          </div>
        </div>`
      );

      modal.querySelector('#taf-check-all').onclick = () => {
        modal.querySelectorAll('[data-taf-book]').forEach((c) => { c.checked = true; });
      };
      modal.querySelector('#taf-clear-all').onclick = () => {
        modal.querySelectorAll('[data-taf-book]').forEach((c) => { c.checked = false; });
      };

      const commit = () => {
        const nextChecks = {};
        let anyChecked = false;
        modal.querySelectorAll('[data-taf-book]').forEach((c) => {
          const book = c.getAttribute('data-taf-book');
          nextChecks[book] = c.checked;
          if (c.checked) anyChecked = true;
        });
        // Keep explicitly set map even if all false (Naqish) unless cleared intentionally
        state.db.examData[phase].checks[student.id] = anyChecked || Object.keys(existing).length ? nextChecks : {};
        Api.saveCachedDatabase(state.db);
        render();
      };

      modal.querySelector('#popup-save-close').onclick = () => {
        commit();
        closeModal();
      };
      modal.querySelector('#popup-save-next').onclick = () => {
        commit();
        if (index + 1 < list.length) openGradingPopup(index + 1);
        else closeModal();
      };
    }
  }

  // -----------------------------------------------------------------------
  // SIGNATURE CANVAS CONTROLLER (SURAT BUAT & TTD DIGITAL)
  // -----------------------------------------------------------------------
  function initSignatureCanvas() {
    const canvas = document.getElementById('surat-sig-canvas');
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    ctx.lineWidth = 2.6;
    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';
    ctx.strokeStyle = '#0f172a';
    let drawing = false;
    let hasStroke = false;

    const getPos = (e) => {
      const rect = canvas.getBoundingClientRect();
      const clientX = e.touches ? e.touches[0].clientX : e.clientX;
      const clientY = e.touches ? e.touches[0].clientY : e.clientY;
      return {
        x: ((clientX - rect.left) * canvas.width) / rect.width,
        y: ((clientY - rect.top) * canvas.height) / rect.height,
      };
    };

    const start = (e) => {
      e.preventDefault();
      drawing = true;
      const p = getPos(e);
      ctx.beginPath();
      ctx.moveTo(p.x, p.y);
    };
    const move = (e) => {
      if (!drawing) return;
      e.preventDefault();
      const p = getPos(e);
      ctx.lineTo(p.x, p.y);
      ctx.stroke();
      hasStroke = true;
    };
    const end = () => {
      if (!drawing) return;
      drawing = false;
      if (hasStroke) state.signatureDataUrl = canvas.toDataURL('image/png');
    };

    canvas.addEventListener('mousedown', start);
    canvas.addEventListener('mousemove', move);
    window.addEventListener('mouseup', end);
    canvas.addEventListener('touchstart', start, { passive: false });
    canvas.addEventListener('touchmove', move, { passive: false });
    canvas.addEventListener('touchend', end);

    const clearBtn = document.getElementById('clear-sig-btn');
    if (clearBtn) {
      clearBtn.onclick = () => {
        ctx.clearRect(0, 0, canvas.width, canvas.height);
        state.signatureDataUrl = '';
        hasStroke = false;
      };
    }
  }

  function openSuratPrintModal(s, signatureImg = '') {
    const logo = state.visuals?.blangkoLogo || state.visuals?.appLogo || './icon.svg';
    openModal(
      'Pratinjau Cetak Surat Resmi',
      `
      <div style="background:#fff;color:#000;padding:24px;border-radius:10px;line-height:1.6;">
        <div style="display:flex;align-items:center;gap:14px;border-bottom:3px double #000;padding-bottom:10px;margin-bottom:16px;">
          <img src="${esc(logo)}" alt="Logo" style="width:54px;height:54px;object-fit:contain;" />
          <div style="flex:1;text-align:center;">
            <div style="font-weight:900;font-size:16px;">PANITIA UJIAN MUHAFADZOH & TAFTISY (PUMPAKTAB)</div>
            <div style="font-size:12px;">Nomor: ${esc(s.letterNumber)} • Kategori: ${esc(s.category || 'Surat')}</div>
          </div>
        </div>
        <div><strong>Perihal:</strong> ${esc(s.title)}</div>
        <div><strong>Kepada Yth:</strong> ${esc(s.recipients)}</div>
        <div style="margin-top:16px;white-space:pre-wrap;">${esc(s.bodyContent)}</div>
        <div style="margin-top:28px;text-align:right;">
          <div>Hormat kami,</div>
          ${signatureImg ? `<img src="${esc(signatureImg)}" alt="TTD" style="height:74px;margin:6px 0;object-fit:contain;" />` : `<div style="height:54px;"></div>`}
          <div style="font-weight:800;text-decoration:underline;">${esc(s.sender)}</div>
        </div>
      </div>
      <div class="row no-print" style="margin-top:12px;justify-content:flex-end;">
        <button class="btn btn-primary" onclick="window.print()">🖨️ Cetak / Simpan PDF</button>
      </div>`
    );
  }

  // -----------------------------------------------------------------------
  // EVENT BINDINGS
  // -----------------------------------------------------------------------
  function bindEvents() {
    initSignatureCanvas();

    // Auth forms
    const loginForm = document.getElementById('login-form');
    if (loginForm) {
      loginForm.onsubmit = async (e) => {
        e.preventDefault();
        const fd = new FormData(loginForm);
        const key = String(fd.get('accountKey') || '').trim();
        const pwd = String(fd.get('password') || '');
        const stored = state.db.users?.[key];
        if (!stored) return showToast('Akun tidak ditemukan. Coba tekan Sinkron dulu.');
        const ok = await Api.verifyPassword(pwd, stored);
        if (!ok) return showToast('Kata sandi salah!');
        const prof = (state.db.userProfiles || []).find((p) => p.accountKey === key);
        const role = prof?.role || (Api.ROLES.includes(key) ? key : 'Panitia');
        const newSession = { accountKey: key, displayName: prof?.displayName || key, role, photoUrl: prof?.photoUrl || '' };
        saveSession(newSession);
        if (fd.get('enableBiometric') === 'on' && state.biometricSupported) {
          try {
            await Api.enrollBiometric(newSession);
            showToast(`Selamat datang, ${newSession.displayName} (Biometrik aktif)`);
          } catch (_) {
            showToast(`Selamat datang, ${newSession.displayName}`);
          }
        } else {
          showToast(`Selamat datang, ${newSession.displayName}`);
        }
        render();
        syncDatabase(true);
      };
    }

    const regForm = document.getElementById('register-form');
    if (regForm) {
      regForm.onsubmit = async (e) => {
        e.preventDefault();
        const fd = new FormData(regForm);
        const displayName = String(fd.get('displayName') || '').trim();
        const accountKey = String(fd.get('accountKey') || '').trim();
        const role = String(fd.get('role') || 'Panitia');
        const password = String(fd.get('password') || '');
        if (!displayName || !accountKey || password.length < 3) return showToast('Lengkapi data registrasi (sandi min. 3 karakter)');
        const passwordHash = await Api.sha256Hex(password);
        await Api.postAction('registerUser', { accountKey, displayName, role, passwordHash, photoUrl: '' });
        if (!state.db.users) state.db.users = {};
        state.db.users[accountKey] = passwordHash;
        const newSession = { accountKey, displayName, role, photoUrl: '' };
        saveSession(newSession);
        if (fd.get('enableBiometric') === 'on' && state.biometricSupported) {
          try {
            await Api.enrollBiometric(newSession);
            showToast('Akun terdaftar & Biometrik aktif!');
          } catch (_) {
            showToast('Akun terdaftar & tersinkron ke database!');
          }
        } else {
          showToast('Akun terdaftar & tersinkron ke database!');
        }
        render();
        syncDatabase(true);
      };
    }

    // Settings forms
    const apiUrlForm = document.getElementById('api-url-form');
    if (apiUrlForm) {
      apiUrlForm.onsubmit = (e) => {
        e.preventDefault();
        Api.setApiUrl(new FormData(apiUrlForm).get('apiUrl'));
        syncDatabase(false);
      };
    }

    const profileNameForm = document.getElementById('profile-name-form');
    if (profileNameForm) {
      profileNameForm.onsubmit = async (e) => {
        e.preventDefault();
        const newName = String(new FormData(profileNameForm).get('displayName') || '').trim();
        if (newName.length < 2) return showToast('Nama minimal 2 karakter');
        state.session.displayName = newName;
        saveSession(state.session);
        const profs = [...(state.db.userProfiles || [])];
        const idx = profs.findIndex((p) => p.accountKey === state.session.accountKey);
        const updatedProf = {
          accountKey: state.session.accountKey,
          displayName: newName,
          role: state.session.role,
          photoUrl: state.session.photoUrl || '',
        };
        if (idx >= 0) profs[idx] = updatedProf;
        else profs.push(updatedProf);
        state.db.userProfiles = profs;
        Api.saveCachedDatabase(state.db);
        render();
        await Api.postAction('updateProfile', updatedProf);
        showToast('Nama profil diperbarui & tersinkron!');
      };
    }

    const loadingTextForm = document.getElementById('loading-text-form');
    if (loadingTextForm) {
      loadingTextForm.onsubmit = async (e) => {
        e.preventDefault();
        const txt = String(new FormData(loadingTextForm).get('loadingText') || '').trim();
        if (!txt) return;
        await persistSettingKey('loadingText', txt);
        showToast('Teks loading overlay tersimpan!');
        render();
      };
    }

    const cutoffForm = document.getElementById('cutoff-settings-form');
    if (cutoffForm) {
      cutoffForm.onsubmit = async (e) => {
        e.preventDefault();
        const fd = new FormData(cutoffForm);
        await saveAttendanceTimePolicy(fd.get('studentLateCutoff'), fd.get('officerLateCutoff'), true);
      };
    }

    const resetPwdForm = document.getElementById('reset-pwd-form');
    if (resetPwdForm) {
      resetPwdForm.onsubmit = async (e) => {
        e.preventDefault();
        const fd = new FormData(resetPwdForm);
        const role = String(fd.get('targetRole') || '').trim();
        const newPassword = String(fd.get('newPassword') || '').trim();
        if (!role || !newPassword) return showToast('Masukkan password baru');
        if (!state.db.users) state.db.users = {};
        state.db.users[role] = newPassword;
        Api.saveCachedDatabase(state.db);
        resetPwdForm.reset();
        await Api.postAction('updatePassword', { role, newPassword });
        showToast(`Password role ${role} berhasil diperbarui!`);
      };
    }

    // Visual asset uploads (appLogo, blangkoLogo, profilePhoto, appBackground)
    document.querySelectorAll('[data-visual-upload]').forEach((inp) => {
      inp.onchange = async () => {
        const kind = inp.getAttribute('data-visual-upload');
        const file = inp.files?.[0];
        if (!file) return;
        showToast('Memproses gambar...');
        const maxW = kind === 'appBackground' ? 1080 : 380;
        const dataUrl = await compressImageFile(file, maxW, 0.82);
        if (kind === 'profilePhoto') {
          state.visuals.profilePhoto = dataUrl;
          state.session.photoUrl = dataUrl;
          Api.saveVisualAssets(state.visuals);
          saveSession(state.session);
          render();
          try {
            showToast('Mengunggah foto profil ke Drive...');
            const up = await Api.postAction('uploadImageToDrive', { base64: dataUrl, filename: `profile_${state.session.accountKey}.jpg` }, { queueOnFailure: false });
            const driveUrl = up.data || '';
            if (driveUrl) {
              state.session.photoUrl = driveUrl;
              saveSession(state.session);
              await Api.postAction('updateProfile', {
                accountKey: state.session.accountKey,
                displayName: state.session.displayName,
                role: state.session.role,
                photoUrl: driveUrl,
              });
              showToast('Foto profil tersinkron ke APK & PWA!');
              render();
            }
          } catch (_) {
            showToast('Foto profil disimpan lokal');
          }
        } else {
          state.visuals[kind] = dataUrl;
          Api.saveVisualAssets(state.visuals);
          applyThemeAndVisuals();
          showToast('Kustomisasi visual berhasil diperbarui!');
          render();
        }
      };
    });

    // Inline Surat form (Buat & TTD Digital)
    const inlineSuratForm = document.getElementById('inline-surat-form');
    if (inlineSuratForm) {
      inlineSuratForm.onsubmit = async (e) => {
        e.preventDefault();
        const fd = new FormData(inlineSuratForm);
        const letterId = Api.genId('SRT');
        const recipientsRaw = String(fd.get('recipients') || '');
        const reminders = recipientsRaw
          .split(',')
          .map((x) => x.trim())
          .filter(Boolean)
          .map((name) => ({
            id: Api.genId('REM'),
            recipientName: name,
            recipientRoleOrClass: 'Penerima',
            recipientContact: '',
            acknowledged: false,
            acknowledgedAt: 0,
            nextReminderAt: Date.now() + 86400000,
            reminderCount: 0,
            dueDateMillis: Date.now() + 172800000,
          }));
        const surat = {
          id: letterId,
          letterNumber: String(fd.get('letterNumber') || '').trim(),
          title: String(fd.get('title') || '').trim(),
          category: String(fd.get('category') || 'Undangan'),
          direction: 'KELUAR',
          sender: state.session.displayName,
          recipients: recipientsRaw,
          bodyContent: String(fd.get('bodyContent') || ''),
          status: reminders.length ? 'Menunggu Konfirmasi' : 'Arsip',
          dueDateMillis: Date.now() + 172800000,
          reminderIntervalHours: 24,
          createdAt: Date.now(),
          reminders,
        };
        const sigCopy = state.signatureDataUrl || '';
        state.db.suratData = [surat, ...(state.db.suratData || [])];
        state.db.pengingatSuratData = [
          ...reminders.map((r) => ({ ...r, letterId, letterNumber: surat.letterNumber, letterTitle: surat.title })),
          ...(state.db.pengingatSuratData || []),
        ];
        Api.saveCachedDatabase(state.db);
        state.ui.suratDraftTitle = '';
        state.ui.suratDraftBody = '';
        state.ui.suratSub = 'arsip';
        render();
        openSuratPrintModal(surat, sigCopy);
        await Api.postAction('saveSurat', surat);
        showToast('Surat resmi & pengingat tersimpan ke database!');
      };
    }

    // Feed post form
    const feedForm = document.getElementById('feed-post-form');
    if (feedForm) {
      feedForm.onsubmit = async (e) => {
        e.preventDefault();
        const fd = new FormData(feedForm);
        const text = String(fd.get('text') || '').trim();
        const file = fd.get('image');
        if (!text) return;
        let imageUrl = '';
        if (file && file.size > 0) {
          showToast('Mengunggah foto ke Google Drive...');
          const b64 = await compressImageFile(file, 1080, 0.84);
          const up = await Api.postAction('uploadImageToDrive', { base64: b64, filename: file.name }, { queueOnFailure: false });
          imageUrl = up.data || '';
        }
        const post = {
          id: Api.genId('POST'),
          authorName: state.session.displayName,
          authorRole: state.session.role,
          time: `${Api.formatDateIso()} ${Api.formatTimeHms().slice(0, 5)}`,
          text,
          imageUrl,
          likes: [],
          comments: [],
        };
        state.db.feedData = [post, ...(state.db.feedData || [])];
        Api.saveCachedDatabase(state.db);
        render();
        await Api.postAction('saveFeedPost', post);
        showToast('Pengumuman berhasil dikirim!');
      };
    }

    // Comment forms
    document.querySelectorAll('[data-form="add-comment"]').forEach((form) => {
      form.onsubmit = async (e) => {
        e.preventDefault();
        const postId = form.getAttribute('data-id');
        const text = String(new FormData(form).get('comment') || '').trim();
        if (!text) return;
        const commentObj = {
          author: state.session.displayName,
          role: state.session.role,
          text,
          time: Api.formatTimeHms().slice(0, 5),
        };
        const p = (state.db.feedData || []).find((x) => x.id === postId);
        if (p) {
          p.comments = [...(p.comments || []), commentObj];
          Api.saveCachedDatabase(state.db);
          render();
        }
        await Api.postAction('addCommentPost', { postId, commentObj });
      };
    });

    // Live text search inputs (preserve caret!)
    document.querySelectorAll('[data-input]').forEach((inp) => {
      inp.oninput = () => {
        const key = inp.getAttribute('data-input');
        const pos = inp.selectionStart;
        if (key === 'data-search') state.ui.dataSearch = inp.value;
        else if (key === 'fin-search') state.ui.finSearch = inp.value;
        render();
        const nextInp = document.querySelector(`[data-input="${key}"]`);
        if (nextInp) {
          nextInp.focus();
          nextInp.setSelectionRange(pos, pos);
        }
      };
    });

    // Selects / date changes
    document.querySelectorAll('[data-change]').forEach((el) => {
      el.onchange = () => {
        const act = el.getAttribute('data-change');
        if (act === 'set-dash-class') state.ui.dashClass = el.value;
        else if (act === 'set-nilai-regu') state.ui.nilaiRegu = el.value;
        else if (act === 'set-nilai-class') state.ui.nilaiClass = el.value;
        else if (act === 'set-data-class') state.ui.dataClass = el.value;
        else if (act === 'set-session-date') state.ui.sessionDate = el.value;
        else if (act === 'set-phase') state.ui.phase = el.value;
        else if (act === 'set-att-class') state.ui.attClass = el.value;
        else if (act === 'set-att-gender') state.ui.attGender = el.value;
        render();
      };
    });

    // Click actions (stopPropagation so nested button inside clickable card doesn't double-fire)
    document.querySelectorAll('[data-action]').forEach((btn) => {
      btn.onclick = (e) => {
        e.stopPropagation();
        handleAction(btn.getAttribute('data-action'), btn);
      };
    });
  }

  // -----------------------------------------------------------------------
  // ACTION DISPATCHER
  // -----------------------------------------------------------------------
  async function handleAction(action, btn) {
    const val = btn.getAttribute('data-value');
    const id = btn.getAttribute('data-id');

    // Navigation & Global
    if (action === 'set-auth-mode') {
      state.ui.authMode = val;
      render();
    } else if (action === 'go-tab') {
      state.activeTab = val;
      render();
    } else if (action === 'go-batasan') {
      state.activeTab = 'agenda';
      state.ui.agendaSub = 'batasan';
      render();
    } else if (action === 'toggle-theme-polarity') {
      const cur = Api.THEME_PRESETS.find((t) => t.id === state.themeId) || Api.THEME_PRESETS[0];
      state.themeId = cur.isDark ? 'aurora_sky_light' : 'midnight_neon';
      applyThemeAndVisuals();
      render();
    } else if (action === 'set-theme-preset') {
      state.themeId = val;
      applyThemeAndVisuals();
      const preset = Api.THEME_PRESETS.find((t) => t.id === val);
      showToast(`Tema diubah ke ${preset?.title || val}`);
      render();
    } else if (action === 'reset-visual') {
      const kind = btn.getAttribute('data-kind');
      delete state.visuals[kind];
      Api.saveVisualAssets(state.visuals);
      if (kind === 'profilePhoto') {
        state.session.photoUrl = '';
        saveSession(state.session);
        await Api.postAction('updateProfile', {
          accountKey: state.session.accountKey,
          displayName: state.session.displayName,
          role: state.session.role,
          photoUrl: '',
        });
      }
      applyThemeAndVisuals();
      showToast('Kustomisasi visual direset ke bawaan');
      render();
    } else if (action === 'sync-now') {
      await syncDatabase(false);
    } else if (action === 'flush-queue') {
      const r = await Api.flushOfflineQueue();
      showToast(`Terkirim: ${r.sent} item • Sisa antrean: ${r.remaining}`);
      render();
    } else if (action === 'install-pwa' && state.installPromptEvent) {
      state.installPromptEvent.prompt();
      await state.installPromptEvent.userChoice;
      state.installPromptEvent = null;
      render();
    } else if (action === 'logout') {
      saveSession(null);
      render();
    } else if (action === 'print-page') {
      window.print();

      // ---------------- DASHBOARD ----------------
    } else if (action === 'set-dash-exam') {
      state.ui.dashExam = val;
      if (val.startsWith('remidi_') && state.ui.dashRemidiFilter === 'selected') {
        state.ui.dashRemidiFilter = 'remidi_only';
      } else if (val.startsWith('pra_')) {
        state.ui.dashRemidiFilter = 'selected';
      }
      render();
    } else if (action === 'set-dash-remidi') {
      state.ui.dashRemidiFilter = val;
      render();
    } else if (action === 'set-dash-gender') {
      state.ui.dashGender = val;
      state.ui.dashClass = 'Semua Kelas';
      render();
    } else if (action === 'toggle-dash-semester') {
      state.ui.dashSemester = state.ui.dashSemester === '1' ? '2' : '1';
      render();
    } else if (action === 'toggle-dash-radar') {
      state.ui.dashRadarOpen = !state.ui.dashRadarOpen;
      render();
    } else if (action === 'copy-radar-wa') {
      const a = state._lastAnalytics;
      if (!a) return;
      const lines = [
        `*RADAR SANTRI BERMASALAH PUMPAKTAB*`,
        `${a.examKind.label} • ${state.ui.dashGender} • ${state.ui.dashClass}`,
        `Total Bermasalah: ${a.problematic.length} santri`,
        `---`,
        ...a.problematic.map((p, i) => `${i + 1}. ${p.student.name} (${p.student.classId}) — ${p.status}`),
      ];
      await copyToClipboard(lines.join('\n'), 'Laporan Radar Santri disalin ke WhatsApp!');

      // ---------------- PENILAIAN ----------------
    } else if (action === 'set-nilai-exam') {
      state.ui.nilaiExam = val;
      render();
    } else if (action === 'set-nilai-gender') {
      state.ui.nilaiGender = val;
      state.ui.nilaiRegu = 'Regu 1';
      state.ui.nilaiClass = 'Semua Kelas';
      render();
    } else if (action === 'toggle-nilai-semester') {
      state.ui.nilaiSemester = state.ui.nilaiSemester === '1' ? '2' : '1';
      render();
    } else if (action === 'set-nilai-remidi-only') {
      state.ui.nilaiOnlyRemidi = val === 'true';
      state.ui.nilaiClass = 'Semua Kelas';
      render();
    } else if (action === 'open-grade-popup') {
      const idx = parseInt(btn.getAttribute('data-index') || '0', 10);
      openGradingPopup(idx);
    } else if (action === 'save-nilai-bulk') {
      const scope = state._penilaianScope || Core.computePenilaianScope(state);
      const phase = scope.phase;
      const examPhase = state.db.examData?.[phase] || { scores: {}, checks: {} };
      if (!scope.displayStudents.length) return;
      if (scope.isTaftisy) {
        const payload = scope.displayStudents
          .filter((s) => examPhase.checks?.[s.id])
          .map((s) => ({ id: s.id, name: s.name, classId: s.classId, phase, checks: examPhase.checks[s.id] }));
        if (!payload.length) return showToast('Belum ada ceklis Taftisy pada daftar ini.');
        const res = await Api.postAction('saveBulkTaftisy', payload);
        showToast(res.queued ? `${payload.length} Taftisy masuk antrean offline` : `${payload.length} data Taftisy tersimpan ke Sheets!`);
      } else {
        const payload = scope.displayStudents
          .filter((s) => examPhase.scores?.[s.id] && (examPhase.scores[s.id].bayan || examPhase.scores[s.id].score))
          .map((s) => ({
            id: s.id,
            name: s.name,
            classId: s.classId,
            phase,
            score: examPhase.scores[s.id].score || '',
            bayan: examPhase.scores[s.id].bayan || '',
          }));
        if (!payload.length) return showToast('Belum ada nilai Muhafadzoh pada daftar ini.');
        const res = await Api.postAction('saveBulkMuhafadzoh', payload);
        showToast(res.queued ? `${payload.length} nilai masuk antrean offline` : `${payload.length} nilai Muhafadzoh tersimpan ke Sheets!`);
      }
      render();
    } else if (action === 'open-achievement-qr') {
      launchAchievementScanner();
    } else if (action === 'open-student-achievement') {
      const st = (state.db.students || []).find((s) => String(s.id) === String(id));
      if (st) openStudentAchievementDetail(st);
    } else if (action === 'export-blangko-pdf') {
      const scope = state._penilaianScope || Core.computePenilaianScope(state);
      const examPhase = state.db.examData?.[scope.phase] || { scores: {}, checks: {} };
      const logo = state.visuals?.blangkoLogo || state.visuals?.appLogo || './icon.svg';
      const groupTitle = scope.useReguFilter ? `${scope.selectedRegu} (${scope.gender})` : `${scope.selectedClass} (${scope.gender})`;
      openModal(
        `Blangko Penilaian F4 — ${scope.examKind.label}`,
        `
        <div class="row-between no-print" style="margin-bottom:10px;">
          <span style="font-size:12px;color:var(--muted);">Gunakan Ctrl+P / tombol Cetak untuk simpan PDF F4.</span>
          <button class="btn btn-primary" onclick="window.print()">🖨️ Cetak / Simpan PDF</button>
        </div>
        <div style="background:#fff;color:#000;padding:18px;border-radius:10px;">
          <div style="display:flex;align-items:center;gap:12px;border-bottom:2px solid #000;padding-bottom:8px;margin-bottom:12px;">
            <img src="${esc(logo)}" alt="Logo" style="width:46px;height:46px;object-fit:contain;" />
            <div style="flex:1;text-align:center;">
              <div style="font-weight:900;font-size:15px;">BLANGKO PENILAIAN ${esc(scope.examKind.label.toUpperCase())}</div>
              <div style="font-size:12px;">${esc(groupTitle)} • Semester ${esc(scope.semester)}</div>
            </div>
          </div>
          <table style="color:#000;border-collapse:collapse;width:100%;font-size:12px;">
            <thead>
              <tr>
                <th style="border:1px solid #000;padding:6px;color:#000;">No</th>
                <th style="border:1px solid #000;padding:6px;color:#000;">Nama Santri</th>
                <th style="border:1px solid #000;padding:6px;color:#000;">Kelas</th>
                ${
                  scope.isTaftisy
                    ? `<th style="border:1px solid #000;padding:6px;color:#000;">Kitab Lulus</th><th style="border:1px solid #000;padding:6px;color:#000;">Predikat</th>`
                    : `<th style="border:1px solid #000;padding:6px;color:#000;">Hafalan</th><th style="border:1px solid #000;padding:6px;color:#000;">Al-Bayan</th>`
                }
                <th style="border:1px solid #000;padding:6px;color:#000;">Ket</th>
              </tr>
            </thead>
            <tbody>
              ${scope.displayStudents
                .map((s, i) => {
                  if (scope.isTaftisy) {
                    const curr = state.taftisyCurriculum[Api.getStudentTypeKey(s, state.taftisyCurriculum)] || [];
                    const ch = examPhase.checks?.[s.id] || {};
                    const cnt = curr.filter((k) => ch[k] === true).length;
                    const pred = !Object.keys(ch).length ? '-' : cnt === curr.length ? 'Tam' : 'Naqish';
                    return `<tr><td style="border:1px solid #000;padding:5px;text-align:center;">${i + 1}</td><td style="border:1px solid #000;padding:5px;">${esc(s.name)}</td><td style="border:1px solid #000;padding:5px;text-align:center;">${esc(s.classId)}</td><td style="border:1px solid #000;padding:5px;text-align:center;">${cnt}/${curr.length}</td><td style="border:1px solid #000;padding:5px;text-align:center;">${esc(pred)}</td><td style="border:1px solid #000;padding:5px;"></td></tr>`;
                  }
                  const sc = examPhase.scores?.[s.id] || { score: '', bayan: '' };
                  return `<tr><td style="border:1px solid #000;padding:5px;text-align:center;">${i + 1}</td><td style="border:1px solid #000;padding:5px;">${esc(s.name)}</td><td style="border:1px solid #000;padding:5px;text-align:center;">${esc(s.classId)}</td><td style="border:1px solid #000;padding:5px;text-align:center;">${esc(sc.score || '')}</td><td style="border:1px solid #000;padding:5px;text-align:center;">${esc(sc.bayan || '')}</td><td style="border:1px solid #000;padding:5px;"></td></tr>`;
                })
                .join('')}
            </tbody>
          </table>
        </div>`
      );

      // ---------------- DATA SANTRI ----------------
    } else if (action === 'set-data-phase') {
      state.ui.dataPhase = val;
      render();
    } else if (action === 'set-data-gender') {
      state.ui.dataGender = val;
      state.ui.dataClass = 'Semua Kelas';
      render();
    } else if (action === 'copy-data-wa') {
      const ds = state._dataSantriScope || Core.computeDataSantriDisplay(state);
      const lines = [
        `*DATA PEROLEHAN SANTRI PUMPAKTAB*`,
        `Fase: ${ds.phase === 'gabungan' ? 'AKHIR (UTAMA+REMIDI)' : ds.phase.toUpperCase()} • ${ds.gender} • ${ds.selectedClass}`,
        `---`,
        ...ds.list.map((r, i) => `${i + 1}. ${r.student.name} (${r.student.classId}) | Muh: ${r.hafalan} (${r.bayan}) | Taf: ${r.predikat}${r.predikat === 'Naqish' ? ' [Kurang: ' + r.missing + ']' : ''}`),
      ];
      await copyToClipboard(lines.join('\n'), 'Rekap Perolehan Santri disalin ke WhatsApp!');
    } else if (action === 'export-data-pdf') {
      const ds = state._dataSantriScope || Core.computeDataSantriDisplay(state);
      const logo = state.visuals?.blangkoLogo || state.visuals?.appLogo || './icon.svg';
      const exam = state.db.examData || {};

      const formatMuhPdf = (sc, fallbackGhoib = false) => {
        const b = String(sc?.bayan || '').trim().toUpperCase();
        const sVal = String(sc?.score || '').trim();
        if (b === 'G') return 'Ghoib';
        if (sVal || b) return `${sVal || '-'} (${b || '-'})`;
        return fallbackGhoib ? 'Ghoib' : '-';
      };

      const formatTafPdf = (student, checks, fallbackGhoib = false) => {
        const curr = state.taftisyCurriculum[Api.getStudentTypeKey(student, state.taftisyCurriculum)] || [];
        if (!checks || !Object.keys(checks).length) return fallbackGhoib ? 'Ghoib' : '-';
        const cnt = curr.filter((k) => checks[k] === true).length;
        return curr.length && cnt === curr.length ? 'Tam' : `Naqish (${cnt}/${curr.length})`;
      };

      const pdfRows = ds.list.map((row) => {
        const st = row.student;
        const curr = state.taftisyCurriculum[Api.getStudentTypeKey(st, state.taftisyCurriculum)] || [];
        const praSc = exam?.pra?.scores?.[st.id];
        const praChk = exam?.pra?.checks?.[st.id] || {};
        const utamaSc = exam?.utama?.scores?.[st.id];
        const utamaChk = exam?.utama?.checks?.[st.id] || {};
        const remidiSc = exam?.remidi?.scores?.[st.id];
        const remidiChk = exam?.remidi?.checks?.[st.id] || {};

        const needRemMuh = Api.isMuhafadzohRemidiParticipant(utamaSc?.bayan);
        const needRemTaf = Api.isTaftisyRemidiParticipant(st, utamaChk, state.taftisyCurriculum);

        const hasRemMuh = Boolean(remidiSc && (String(remidiSc.score || '').trim() || String(remidiSc.bayan || '').trim()));
        const remMuhLabel = hasRemMuh ? formatMuhPdf(remidiSc) : needRemMuh ? 'Wajib' : '-';

        const mergedRemidiChecks = { ...utamaChk };
        Object.keys(remidiChk).forEach((k) => {
          if (remidiChk[k]) mergedRemidiChecks[k] = true;
        });
        const remTafLabel = Object.keys(remidiChk).length
          ? formatTafPdf(st, mergedRemidiChecks)
          : needRemTaf
          ? 'Wajib'
          : '-';

        const remainingMissing = curr.filter((k) => mergedRemidiChecks[k] !== true);
        let ketLabel = 'Tuntas';
        if (row.predikat === 'Naqish' && row.missing !== '-') {
          ketLabel = row.missing;
        } else if (needRemTaf && remainingMissing.length && Object.keys(mergedRemidiChecks).length) {
          ketLabel = `Kurang: ${remainingMissing.join(', ')}`;
        } else if (needRemMuh || needRemTaf) {
          const tags = [];
          if (needRemMuh) tags.push('Muh');
          if (needRemTaf) tags.push('Taf');
          ketLabel = `Remidi: ${tags.join('/')}`;
        }

        return {
          name: st.name,
          classId: st.classId,
          praMuh: formatMuhPdf(praSc, false),
          praTaf: formatTafPdf(st, praChk, false),
          utamaMuh: formatMuhPdf(utamaSc, true),
          utamaTaf: formatTafPdf(st, utamaChk, true),
          remidiMuh: remMuhLabel,
          remidiTaf: remTafLabel,
          ket: ketLabel,
        };
      });

      openModal(
        `Data Perolehan Santri (${pdfRows.length}) — PRA, UTAMA & REMIDI`,
        `
        <style media="print">@page { size: A4 landscape; margin: 10mm; }</style>
        <div class="row-between no-print" style="margin-bottom:10px;">
          <span style="font-size:12px;color:var(--muted);">Format A4 Landscape mencakup Fase Pra, Fase Utama, Remidi & Keterangan.</span>
          <button class="btn btn-primary" onclick="window.print()">🖨️ Cetak / Simpan PDF</button>
        </div>
        <div style="background:#fff;color:#000;padding:16px;border-radius:10px;overflow-x:auto;">
          <div style="display:flex;align-items:center;gap:12px;border-bottom:2px solid #000;padding-bottom:8px;margin-bottom:10px;">
            <img src="${esc(logo)}" alt="Logo" style="width:42px;height:42px;object-fit:contain;" />
            <div style="flex:1;text-align:center;">
              <div style="font-weight:900;font-size:15px;">DATA PEROLEHAN SANTRI PUMPAKTAB</div>
              <div style="font-size:11px;">Fase PRA, UTAMA &amp; REMIDI • ${esc(ds.gender)} • ${esc(ds.selectedClass)}</div>
            </div>
          </div>
          <table style="width:100%;border-collapse:collapse;font-size:10.5px;color:#000;">
            <thead>
              <tr>
                <th colspan="3" style="border:1px solid #000;padding:4px;text-align:center;background:#0f172a;color:#fff;">IDENTITAS SANTRI</th>
                <th colspan="2" style="border:1px solid #000;padding:4px;text-align:center;background:#0369a1;color:#fff;">FASE PRA</th>
                <th colspan="2" style="border:1px solid #000;padding:4px;text-align:center;background:#047857;color:#fff;">FASE UTAMA</th>
                <th colspan="2" style="border:1px solid #000;padding:4px;text-align:center;background:#b45309;color:#fff;">REMIDI</th>
                <th style="border:1px solid #000;padding:4px;text-align:center;background:#334155;color:#fff;">KETERANGAN</th>
              </tr>
              <tr>
                <th style="border:1px solid #000;padding:4px;text-align:center;background:#e2e8f0;color:#000;">NO</th>
                <th style="border:1px solid #000;padding:4px;text-align:left;background:#e2e8f0;color:#000;">NAMA SANTRI</th>
                <th style="border:1px solid #000;padding:4px;text-align:center;background:#e2e8f0;color:#000;">KLS</th>
                <th style="border:1px solid #000;padding:4px;text-align:center;background:#e2e8f0;color:#000;">MUHAFADZOH</th>
                <th style="border:1px solid #000;padding:4px;text-align:center;background:#e2e8f0;color:#000;">TAFTISY</th>
                <th style="border:1px solid #000;padding:4px;text-align:center;background:#e2e8f0;color:#000;">MUHAFADZOH</th>
                <th style="border:1px solid #000;padding:4px;text-align:center;background:#e2e8f0;color:#000;">TAFTISY</th>
                <th style="border:1px solid #000;padding:4px;text-align:center;background:#e2e8f0;color:#000;">MUHAFADZOH</th>
                <th style="border:1px solid #000;padding:4px;text-align:center;background:#e2e8f0;color:#000;">TAFTISY</th>
                <th style="border:1px solid #000;padding:4px;text-align:left;background:#e2e8f0;color:#000;">KURANG KITAB / STATUS</th>
              </tr>
            </thead>
            <tbody>
              ${pdfRows
                .map(
                  (r, i) => `
                  <tr style="background:${i % 2 === 1 ? '#f8fafc' : '#fff'};">
                    <td style="border:1px solid #000;padding:4px;text-align:center;">${i + 1}</td>
                    <td style="border:1px solid #000;padding:4px;font-weight:700;">${esc(r.name)}</td>
                    <td style="border:1px solid #000;padding:4px;text-align:center;">${esc(r.classId)}</td>
                    <td style="border:1px solid #000;padding:4px;text-align:center;">${esc(r.praMuh)}</td>
                    <td style="border:1px solid #000;padding:4px;text-align:center;">${esc(r.praTaf)}</td>
                    <td style="border:1px solid #000;padding:4px;text-align:center;">${esc(r.utamaMuh)}</td>
                    <td style="border:1px solid #000;padding:4px;text-align:center;">${esc(r.utamaTaf)}</td>
                    <td style="border:1px solid #000;padding:4px;text-align:center;${r.remidiMuh === 'Wajib' ? 'color:#b45309;font-weight:700;' : ''}">${esc(r.remidiMuh)}</td>
                    <td style="border:1px solid #000;padding:4px;text-align:center;${r.remidiTaf === 'Wajib' ? 'color:#b45309;font-weight:700;' : ''}">${esc(r.remidiTaf)}</td>
                    <td style="border:1px solid #000;padding:4px;">${esc(r.ket)}</td>
                  </tr>`
                )
                .join('')}
            </tbody>
          </table>
        </div>`,
        { wide: true }
      );
    } else if (action === 'show-student-qr') {
      const st = (state.db.students || []).find((s) => s.id === id);
      if (!st) return;
      const logo = state.visuals?.blangkoLogo || state.visuals?.appLogo || './icon.svg';
      const qrModal = openModal(
        `Kartu QR Santri — ${st.name}`,
        `
        <div class="qr-card-box">
          <img src="${esc(logo)}" alt="Logo" width="32" height="32" style="object-fit:contain;margin-bottom:4px;" />
          <div style="font-weight:900;font-size:15px;">PUMPAKTAB</div>
          <div style="font-size:11px;color:#475569;margin-bottom:8px;">Kartu Ujian & Absensi Santri</div>
          ${Api.renderQrSvg(Api.buildStudentQrPayload(st), 180)}
          <div style="font-weight:800;font-size:16px;margin-top:8px;">${esc(st.name)}</div>
          <div style="font-size:12px;">Kelas ${esc(st.classId)} • ${esc(st.gender)} • ID: ${esc(st.id)}</div>
        </div>
        <div class="row no-print" style="margin-top:12px;justify-content:flex-end;">
          <button type="button" class="btn btn-success" id="btn-share-student-qr" style="flex:1;">📤 Bagikan QR</button>
          <button type="button" class="btn btn-primary" onclick="window.print()" style="flex:1;">🖨️ Cetak Kartu</button>
        </div>`
      );
      qrModal.querySelector('#btn-share-student-qr').onclick = () => shareStudentQrCard(st);
    } else if (action === 'open-student-qr-sheet') {
      const ds = state._dataSantriScope || Core.computeDataSantriDisplay(state);
      const list = ds.list.map((x) => x.student).slice(0, 60);
      openModal(
        `Cetak Kartu QR Santri (${list.length} kartu)`,
        `
        <div class="row-between no-print" style="margin-bottom:10px;">
          <span style="font-size:12px;color:var(--muted);">Kompatibel 100% dengan scanner APK & PWA.</span>
          <button class="btn btn-primary" onclick="window.print()">🖨️ Cetak / Simpan PDF</button>
        </div>
        <div class="qr-print-grid">
          ${list
            .map(
              (s) => `
              <div class="qr-card-box">
                <div style="font-weight:800;font-size:11px;">PUMPAKTAB</div>
                ${Api.renderQrSvg(Api.buildStudentQrPayload(s), 100)}
                <div style="font-weight:800;font-size:12px;margin-top:4px;">${esc(s.name)}</div>
                <div style="font-size:10px;">${esc(s.classId)} • ID ${esc(s.id)}</div>
              </div>`
            )
            .join('')}
        </div>`
      );

      // ---------------- AGENDA & ABSENSI ----------------
    } else if (action === 'set-agenda-sub') {
      state.ui.agendaSub = val;
      render();
    } else if (action === 'open-student-scanner') {
      const sessionDate = state.ui.sessionDate || Api.formatDateIso();
      const phase = state.ui.phase || 'utama';
      let dirtyList = [...state.studentAttendance];
      Scanner.open({
        target: 'student',
        students: state.db.students || [],
        policy: state.timePolicy,
        sessionDate,
        phase,
        recordedBy: state.session.displayName,
        isAlreadyScanned: (sid) => dirtyList.some((r) => r.studentId === sid && r.sessionDate === sessionDate && r.phase === phase),
        onRecordStudent: (record) => {
          dirtyList = [record, ...dirtyList.filter((r) => r.id !== record.id)];
          state.studentAttendance = dirtyList;
        },
        onClose: async (count) => {
          if (count > 0) {
            await persistStudentAttendanceList(dirtyList);
            showToast(`${count} absensi santri tersimpan & tersinkron!`);
          }
          render();
        },
      });
    } else if (action === 'open-officer-scanner') {
      const sessionDate = state.ui.sessionDate || Api.formatDateIso();
      const phase = state.ui.phase || 'utama';
      const batch = [];
      Scanner.open({
        target: 'officer',
        officers: state.db.petugasUjianData || [],
        policy: state.timePolicy,
        sessionDate,
        phase,
        recordedBy: state.session.displayName,
        onRecordOfficer: (record) => {
          batch.push(record);
          state.db.absensiPetugasData = [record, ...(state.db.absensiPetugasData || []).filter((r) => r.id !== record.id)];
        },
        onClose: async (count) => {
          if (batch.length > 0) {
            Api.saveCachedDatabase(state.db);
            await Api.postAction('saveAbsensiPetugas', batch);
            showToast(`${count} absensi petugas tersimpan ke Sheets!`);
          }
          render();
        },
      });
    } else if (action === 'quick-student-att') {
      const status = btn.getAttribute('data-status');
      const st = (state.db.students || []).find((s) => s.id === id);
      if (!st) return;
      const sessionDate = state.ui.sessionDate || Api.formatDateIso();
      const phase = state.ui.phase || 'utama';
      const scanTime = Api.formatTimeHms();
      const lateMinutes = status === 'Telat' ? Api.computeLateMinutes(scanTime, state.timePolicy.studentLateCutoff) : 0;
      const rec = {
        id: `ABS_${sessionDate}_${phase}_${st.id}`,
        studentId: st.id,
        studentName: st.name,
        classId: st.classId,
        gender: st.gender,
        phase,
        sessionDate,
        status,
        scanTime,
        lateMinutes,
        cutoffTime: state.timePolicy.studentLateCutoff,
        notes: `Input manual pukul ${scanTime}`,
        recordedBy: state.session.displayName,
        recordedAt: Date.now(),
      };
      const updated = [rec, ...state.studentAttendance.filter((r) => r.id !== rec.id)];
      await persistStudentAttendanceList(updated);
      showToast(`${st.name} tercatat ${status} (${scanTime})`);
      render();
    } else if (action === 'open-cutoff-modal') {
      const p = state.timePolicy;
      const modal = openModal(
        'Pengaturan Batas Waktu Telat (Admin)',
        `
        <form id="modal-cutoff-form" class="col" style="gap:10px;">
          <div><label class="label">Batas Telat Santri (HH:mm)</label><input type="time" class="input" name="studentLateCutoff" value="${esc(p.studentLateCutoff)}" required /></div>
          <div><label class="label">Batas Telat Petugas (HH:mm)</label><input type="time" class="input" name="officerLateCutoff" value="${esc(p.officerLateCutoff)}" required /></div>
          <label class="row" style="font-size:13px;"><input type="checkbox" name="autoDetect" ${p.autoDetectLateOnScan ? 'checked' : ''} /> Otomatis tandai TELAT jika scan melewati batas jam</label>
          <button type="submit" class="btn btn-primary">Simpan & Sinkronkan</button>
        </form>`
      );
      modal.querySelector('#modal-cutoff-form').onsubmit = async (e) => {
        e.preventDefault();
        const fd = new FormData(e.target);
        closeModal();
        await saveAttendanceTimePolicy(fd.get('studentLateCutoff'), fd.get('officerLateCutoff'), fd.get('autoDetect') === 'on');
      };
    } else if (action === 'copy-wa-student-recap') {
      const phase = state.ui.phase || 'utama';
      const recaps = Api.computeStudentRecaps(state.db.students || [], state.studentAttendance.filter((r) => r.phase === phase), state.timePolicy.studentLateCutoff);
      const lines = [
        `*REKAP ABSENSI SANTRI PUMPAKTAB*`,
        `Fase: ${phase.toUpperCase()} | Batas Telat: ${state.timePolicy.studentLateCutoff}`,
        `---`,
        ...recaps.filter((r) => r.total > 0).map((r, i) => `${i + 1}. ${r.student.name} (${r.student.classId}) — H:${r.hadir} T:${r.telat} | Avg: ${r.averageScanTime} | Telat: ${r.totalLateMinutes}m`),
      ];
      await copyToClipboard(lines.join('\n'), 'Rekap WA santri disalin!');
    } else if (action === 'copy-wa-officer-recap') {
      const recaps = Api.computeOfficerRecaps(state.db.petugasUjianData || [], state.db.absensiPetugasData || [], state.timePolicy.officerLateCutoff);
      const lines = [
        `*REKAP ABSENSI PETUGAS PUMPAKTAB*`,
        `Batas Telat Petugas: ${state.timePolicy.officerLateCutoff}`,
        `---`,
        ...recaps.map((r, i) => `${i + 1}. ${r.officerName} (${r.dutyRole}) — H:${r.hadir} T:${r.telat} B:${r.badal} | Avg: ${r.averageScanTime} | Telat: ${r.totalLateMinutes}m`),
      ];
      await copyToClipboard(lines.join('\n'), 'Rekap WA petugas disalin!');

      // ---------------- JADWAL ----------------
    } else if (action === 'set-jadwal-filter') {
      state.ui.jadwalFilter = val;
      render();
    } else if (action === 'open-jadwal-modal' || action === 'edit-jadwal') {
      const existing = action === 'edit-jadwal' ? (state.db.jadwalUjianData || []).find((x) => x.id === id) : null;
      const modal = openModal(
        existing ? 'Edit Jadwal Ujian' : 'Tambah Jadwal Ujian',
        `
        <form id="modal-jadwal-form" class="col" style="gap:8px;">
          <input class="input" name="title" placeholder="Judul Sesi Ujian" value="${esc(existing?.title || '')}" required />
          <div class="grid-2">
            <select class="input" name="phase">
              ${['pra', 'utama', 'remidi'].map((p) => `<option value="${p}" ${(existing?.phase || 'utama') === p ? 'selected' : ''}>${p.toUpperCase()}</option>`).join('')}
            </select>
            <select class="input" name="examType">
              ${['Muhafadzoh', 'Taftisy'].map((t) => `<option value="${t}" ${(existing?.examType || 'Muhafadzoh') === t ? 'selected' : ''}>${t}</option>`).join('')}
            </select>
          </div>
          <div class="grid-2">
            <input class="input" name="dayName" placeholder="Hari (Senin)" value="${esc(existing?.dayName || Api.formatDayIndo())}" />
            <input class="input" type="date" name="dateText" value="${esc(existing?.dateText || Api.formatDateIso())}" />
          </div>
          <div class="grid-2">
            <input class="input" type="time" name="startTime" value="${esc(existing?.startTime || '07:30')}" />
            <input class="input" type="time" name="endTime" value="${esc(existing?.endTime || '10:30')}" />
          </div>
          <input class="input" name="location" placeholder="Tempat / Aula / Ruang" value="${esc(existing?.location || '')}" />
          <input class="input" name="targetGroup" placeholder="Sasaran (Semua Kelas / Kelas 1-3)" value="${esc(existing?.targetGroup || '')}" />
          <textarea class="input" name="notes" placeholder="Catatan tambahan">${esc(existing?.notes || '')}</textarea>
          <button type="submit" class="btn btn-primary">${existing ? 'Perbarui Jadwal' : 'Simpan Jadwal'}</button>
        </form>`
      );
      modal.querySelector('#modal-jadwal-form').onsubmit = async (e) => {
        e.preventDefault();
        const fd = new FormData(e.target);
        const item = {
          id: existing?.id || Api.genId('JDW'),
          phase: fd.get('phase'),
          examType: fd.get('examType'),
          title: fd.get('title'),
          dayName: fd.get('dayName'),
          dateText: fd.get('dateText'),
          startTime: fd.get('startTime'),
          endTime: fd.get('endTime'),
          location: fd.get('location'),
          targetGroup: fd.get('targetGroup'),
          notes: fd.get('notes'),
          updatedAt: Date.now(),
        };
        state.db.jadwalUjianData = [item, ...(state.db.jadwalUjianData || []).filter((x) => x.id !== item.id)];
        Api.saveCachedDatabase(state.db);
        closeModal();
        render();
        await Api.postAction('saveJadwalUjian', item);
        showToast('Jadwal ujian tersimpan!');
      };
    } else if (action === 'delete-jadwal') {
      state.db.jadwalUjianData = (state.db.jadwalUjianData || []).filter((x) => x.id !== id);
      Api.saveCachedDatabase(state.db);
      render();
      await Api.postAction('deleteJadwalUjian', { id });
      showToast('Jadwal dihapus');

      // ---------------- PETUGAS ----------------
    } else if (action === 'set-petugas-role') {
      state.ui.petugasRoleFilter = val;
      render();
    } else if (action === 'open-petugas-modal' || action === 'edit-petugas') {
      const existing = action === 'edit-petugas' ? (state.db.petugasUjianData || []).find((x) => x.id === id) : null;
      const modal = openModal(
        existing ? 'Edit Petugas Ujian' : 'Tambah Petugas Ujian',
        `
        <form id="modal-petugas-form" class="col" style="gap:8px;">
          <input class="input" name="officerName" placeholder="Nama Petugas" value="${esc(existing?.officerName || '')}" required />
          <div class="grid-2">
            <select class="input" name="dutyRole">
              ${['Penyimak', 'Korektor', 'Badal', 'Panitia', 'Pengawas'].map((r) => `<option ${(existing?.dutyRole || 'Penyimak') === r ? 'selected' : ''}>${r}</option>`).join('')}
            </select>
            <select class="input" name="gender">
              <option ${(existing?.gender || 'Putra') === 'Putra' ? 'selected' : ''}>Putra</option>
              <option ${existing?.gender === 'Putri' ? 'selected' : ''}>Putri</option>
            </select>
          </div>
          <div class="grid-2">
            <select class="input" name="phase">
              ${['pra', 'utama', 'remidi'].map((p) => `<option value="${p}" ${(existing?.phase || 'utama') === p ? 'selected' : ''}>${p.toUpperCase()}</option>`).join('')}
            </select>
            <input class="input" name="classOrRegu" placeholder="Kelas / Regu (1A / Regu 1)" value="${esc(existing?.classOrRegu || '')}" />
          </div>
          <div class="grid-2">
            <input class="input" name="dayName" placeholder="Hari" value="${esc(existing?.dayName || Api.formatDayIndo())}" />
            <input class="input" type="date" name="dateText" value="${esc(existing?.dateText || Api.formatDateIso())}" />
          </div>
          <div class="grid-2">
            <input class="input" name="timeRange" placeholder="07:15 - 10:30" value="${esc(existing?.timeRange || '07:15 - 10:30')}" />
            <input class="input" name="location" placeholder="Ruang / Tempat" value="${esc(existing?.location || '')}" />
          </div>
          <input class="input" name="replacingOfficer" placeholder="Menggantikan petugas (opsional untuk Badal)" value="${esc(existing?.replacingOfficer || '')}" />
          <button type="submit" class="btn btn-primary">${existing ? 'Perbarui Petugas' : 'Simpan Petugas'}</button>
        </form>`
      );
      modal.querySelector('#modal-petugas-form').onsubmit = async (e) => {
        e.preventDefault();
        const fd = new FormData(e.target);
        const item = {
          id: existing?.id || Api.genId('PTG'),
          officerName: fd.get('officerName'),
          dutyRole: fd.get('dutyRole'),
          phase: fd.get('phase'),
          examType: existing?.examType || 'Muhafadzoh',
          classOrRegu: fd.get('classOrRegu'),
          gender: fd.get('gender'),
          dayName: fd.get('dayName'),
          dateText: fd.get('dateText'),
          timeRange: fd.get('timeRange'),
          location: fd.get('location'),
          replacingOfficer: fd.get('replacingOfficer') || '',
          notes: existing?.notes || '',
          updatedAt: Date.now(),
        };
        state.db.petugasUjianData = [item, ...(state.db.petugasUjianData || []).filter((x) => x.id !== item.id)];
        Api.saveCachedDatabase(state.db);
        closeModal();
        render();
        await Api.postAction('savePetugasUjian', item);
        showToast('Data petugas tersimpan!');
      };
    } else if (action === 'delete-petugas') {
      state.db.petugasUjianData = (state.db.petugasUjianData || []).filter((x) => x.id !== id);
      Api.saveCachedDatabase(state.db);
      render();
      await Api.postAction('deletePetugasUjian', { id });
      showToast('Petugas dihapus');
    } else if (action === 'show-officer-qr') {
      const o = (state.db.petugasUjianData || []).find((x) => x.id === id);
      if (!o) return;
      const oModal = openModal(
        `Kartu QR Petugas — ${o.officerName}`,
        `
        <div class="qr-card-box">
          <div style="font-weight:900;font-size:15px;">PUMPAKTAB • ${esc(o.dutyRole)}</div>
          ${Api.renderQrSvg(Api.buildOfficerQrPayload(o), 180)}
          <div style="font-weight:800;font-size:16px;margin-top:8px;">${esc(o.officerName)}</div>
          <div style="font-size:12px;">${esc(o.classOrRegu)} • Fase ${esc(o.phase)}</div>
        </div>
        <div class="row no-print" style="margin-top:12px;justify-content:flex-end;">
          <button type="button" class="btn btn-success" id="btn-share-officer-qr" style="flex:1;">📤 Bagikan QR</button>
          <button type="button" class="btn btn-primary" onclick="window.print()" style="flex:1;">🖨️ Cetak</button>
        </div>`
      );
      oModal.querySelector('#btn-share-officer-qr').onclick = () => shareOfficerQrCard(o);
    } else if (action === 'open-officer-qr-sheet') {
      const list = state.db.petugasUjianData || [];
      openModal(
        `Cetak Kartu QR Petugas (${list.length})`,
        `
        <div class="row-between no-print" style="margin-bottom:10px;">
          <span style="font-size:12px;color:var(--muted);">Kartu QR kompatibel dengan APK & PWA.</span>
          <button class="btn btn-primary" onclick="window.print()">🖨️ Cetak / PDF</button>
        </div>
        <div class="qr-print-grid">
          ${list
            .map(
              (o) => `
              <div class="qr-card-box">
                <div style="font-weight:800;font-size:11px;">PETUGAS • ${esc(o.dutyRole)}</div>
                ${Api.renderQrSvg(Api.buildOfficerQrPayload(o), 100)}
                <div style="font-weight:800;font-size:12px;margin-top:4px;">${esc(o.officerName)}</div>
                <div style="font-size:10px;">${esc(o.classOrRegu)}</div>
              </div>`
            )
            .join('')}
        </div>`
      );

      // ---------------- JUKNIS PDF ----------------
    } else if (action === 'set-juknis-cat') {
      state.ui.juknisCat = val;
      render();
    } else if (action === 'open-juknis-modal') {
      const modal = openModal(
        'Upload Dokumen Juknis PDF',
        `
        <form id="modal-juknis-form" class="col" style="gap:8px;">
          <input class="input" name="title" placeholder="Judul Juknis" required />
          <div class="grid-2">
            <select class="input" name="category">
              <option>Juknis Ujian</option><option>Petunjuk Teknis</option><option>Tata Tertib</option><option>Panduan Penilaian</option>
            </select>
            <select class="input" name="phase"><option>Semua</option><option value="pra">Pra</option><option value="utama">Utama</option><option value="remidi">Remidi</option></select>
          </div>
          <textarea class="input" name="description" placeholder="Ringkasan isi dokumen"></textarea>
          <input type="file" name="pdfFile" accept="application/pdf" required />
          <button type="submit" class="btn btn-primary">Upload ke Drive & Simpan</button>
        </form>`
      );
      modal.querySelector('#modal-juknis-form').onsubmit = async (e) => {
        e.preventDefault();
        const fd = new FormData(e.target);
        const file = fd.get('pdfFile');
        if (!file || !file.size) return;
        showToast('Mengunggah PDF ke Google Drive...');
        const b64 = await Api.fileToBase64DataUrl(file);
        const up = await Api.postAction('uploadFileToDrive', { base64: b64, filename: file.name }, { queueOnFailure: false });
        const doc = {
          id: Api.genId('JKN'),
          title: fd.get('title'),
          category: fd.get('category'),
          phase: fd.get('phase'),
          description: fd.get('description'),
          fileName: file.name,
          fileSizeBytes: file.size,
          pageCount: 1,
          driveUrl: up.data || '',
          uploadedBy: state.session.displayName,
          uploadedAt: Date.now(),
        };
        state.db.juknisData = [doc, ...(state.db.juknisData || [])];
        Api.saveCachedDatabase(state.db);
        closeModal();
        render();
        await Api.postAction('saveJuknisDokumen', doc);
        showToast('Juknis PDF berhasil diunggah!');
      };
    } else if (action === 'delete-juknis') {
      state.db.juknisData = (state.db.juknisData || []).filter((x) => x.id !== id);
      Api.saveCachedDatabase(state.db);
      render();
      await Api.postAction('deleteJuknisDokumen', { id });
      showToast('Dokumen juknis dihapus');

      // ---------------- BATASAN MUHAFADZOH & TAFTISY ----------------
    } else if (action === 'set-batasan-mode') {
      state.ui.batasanMode = val;
      render();
    } else if (action === 'open-muh-limit-modal' || action === 'edit-muh-limit') {
      const ting = btn.getAttribute('data-tingkatan') || '';
      const sem = btn.getAttribute('data-semester') || '1';
      const cur = ting ? state.muhafadzohLimits[ting]?.[sem] : null;
      const modal = openModal(
        cur ? `Ubah Batasan Tingkatan ${ting} (Smt ${sem})` : 'Tambah Batasan Muhafadzoh',
        `
        <form id="modal-muh-limit-form" class="col" style="gap:8px;">
          <div class="grid-2">
            <div><label class="label">Tingkatan / Tipe (1, 4I, 6)</label><input class="input" name="tingkatan" value="${esc(ting)}" ${cur ? 'readonly' : ''} required /></div>
            <div><label class="label">Semester</label><select class="input" name="semester"><option value="1" ${sem === '1' ? 'selected' : ''}>1</option><option value="2" ${sem === '2' ? 'selected' : ''}>2</option></select></div>
          </div>
          <div><label class="label">Nama Nadhom / Kitab</label><input class="input" name="nadhom" value="${esc(cur?.nadhom || '')}" placeholder="Contoh: AL-IMRITHY" required /></div>
          <div class="grid-3">
            <div><label class="label">Rodi' (R)</label><input class="input" name="r" value="${esc(cur?.r || '')}" placeholder="1-76" required /></div>
            <div><label class="label">Mutawasit (M)</label><input class="input" name="m" value="${esc(cur?.m || '')}" placeholder="77-86" required /></div>
            <div><label class="label">Jayyid (J)</label><input class="input" name="j" value="${esc(cur?.j || '')}" placeholder="87-100" required /></div>
          </div>
          <button type="submit" class="btn btn-primary">Simpan Batasan ke Sheets</button>
        </form>`
      );
      modal.querySelector('#modal-muh-limit-form').onsubmit = async (e) => {
        e.preventDefault();
        const fd = new FormData(e.target);
        const t = String(fd.get('tingkatan') || '').trim().toUpperCase();
        const s = String(fd.get('semester') || '1').trim();
        if (!state.muhafadzohLimits[t]) state.muhafadzohLimits[t] = {};
        state.muhafadzohLimits[t][s] = {
          nadhom: String(fd.get('nadhom') || '').trim(),
          r: String(fd.get('r') || '').trim(),
          m: String(fd.get('m') || '').trim(),
          j: String(fd.get('j') || '').trim(),
        };
        closeModal();
        await persistMuhafadzohLimits();
        showToast(`Batasan Tingkatan ${t} Smt ${s} tersimpan!`);
      };
    } else if (action === 'delete-muh-limit') {
      const t = btn.getAttribute('data-tingkatan');
      const s = btn.getAttribute('data-semester');
      if (state.muhafadzohLimits[t]) {
        delete state.muhafadzohLimits[t][s];
        if (!Object.keys(state.muhafadzohLimits[t]).length) delete state.muhafadzohLimits[t];
        await persistMuhafadzohLimits();
        showToast(`Batasan ${t} Smt ${s} dihapus`);
      }
    } else if (action === 'reset-muh-limits') {
      state.muhafadzohLimits = Api.mergeMuhafadzohLimits('{}');
      await persistSettingKey('customMuhafadzohLimits', '{}');
      showToast('Batasan Muhafadzoh direset ke default!');
      render();
    } else if (action === 'open-taf-limit-modal' || action === 'edit-taf-limit') {
      const ang = btn.getAttribute('data-angkatan') || '';
      const books = ang ? state.taftisyCurriculum[ang] || [] : [];
      const modal = openModal(
        ang ? `Ubah Kurikulum Taftisy ${ang}` : 'Tambah Angkatan / Tipe Taftisy',
        `
        <form id="modal-taf-limit-form" class="col" style="gap:8px;">
          <div><label class="label">Angkatan / Tipe (Contoh: 1, 4N, 6)</label><input class="input" name="angkatan" value="${esc(ang)}" ${ang ? 'readonly' : ''} required /></div>
          <div><label class="label">Daftar Kitab Wajib (1 kitab per baris atau pisahkan koma)</label><textarea class="input" name="books" rows="6" required>${esc(books.join('\n'))}</textarea></div>
          <button type="submit" class="btn btn-primary">Simpan Kurikulum ke Sheets</button>
        </form>`
      );
      modal.querySelector('#modal-taf-limit-form').onsubmit = async (e) => {
        e.preventDefault();
        const fd = new FormData(e.target);
        const a = String(fd.get('angkatan') || '').trim().toUpperCase();
        const list = String(fd.get('books') || '')
          .split(/[\n,]/)
          .map((x) => x.trim())
          .filter(Boolean);
        if (!a || !list.length) return showToast('Isi minimal 1 kitab');
        state.taftisyCurriculum[a] = list;
        closeModal();
        await persistTaftisyCurriculum();
        showToast(`Kurikulum Taftisy ${a} tersimpan!`);
      };
    } else if (action === 'delete-taf-limit') {
      const a = btn.getAttribute('data-angkatan');
      if (state.taftisyCurriculum[a]) {
        delete state.taftisyCurriculum[a];
        await persistTaftisyCurriculum();
        showToast(`Kurikulum ${a} dihapus`);
      }
    } else if (action === 'reset-taf-limits') {
      state.taftisyCurriculum = Api.mergeTaftisyCurriculum('{}');
      await persistSettingKey('customTaftisyCurriculum', '{}');
      showToast('Kurikulum Taftisy direset ke default!');
      render();

      // ---------------- KEUANGAN ----------------
    } else if (action === 'set-fin-chart') {
      state.ui.finChartMode = val;
      render();
    } else if (action === 'set-fin-type') {
      state.ui.finType = val;
      render();
    } else if (action === 'set-fin-status') {
      state.ui.finStatus = val;
      render();
    } else if (action === 'open-keuangan-modal' || action === 'edit-keuangan') {
      const existing = action === 'edit-keuangan' ? (state.db.keuanganData || []).find((x) => x.id === id) : null;
      const initType = existing?.type || 'PENGELUARAN';
      const catsFor = (tp) => (tp === 'PEMASUKAN' ? Api.INCOME_CATEGORIES : Api.EXPENSE_CATEGORIES);
      const modal = openModal(
        existing ? 'Edit Transaksi Keuangan' : 'Catat Transaksi Keuangan',
        `
        <form id="modal-keu-form" class="col" style="gap:8px;">
          <input class="input" name="title" placeholder="Keterangan transaksi" value="${esc(existing?.title || '')}" required />
          <div class="grid-2">
            <select class="input" name="type" id="keu-type-select">
              <option value="PEMASUKAN" ${initType === 'PEMASUKAN' ? 'selected' : ''}>PEMASUKAN</option>
              <option value="PENGELUARAN" ${initType === 'PENGELUARAN' ? 'selected' : ''}>PENGELUARAN</option>
            </select>
            <input class="input" type="number" name="amount" placeholder="Nominal (Rp)" value="${esc(existing?.amount || '')}" required />
          </div>
          <div class="grid-2">
            <select class="input" name="category" id="keu-cat-select">
              ${catsFor(initType).map((c) => `<option value="${esc(c)}" ${existing?.category === c ? 'selected' : ''}>${esc(c)}</option>`).join('')}
            </select>
            <input class="input" type="date" name="dateText" value="${esc(existing?.dateText || Api.formatDateIso())}" />
          </div>
          <div class="grid-2">
            <input class="input" name="personInCharge" placeholder="Penanggung Jawab" value="${esc(existing?.personInCharge || state.session.displayName)}" />
            <select class="input" name="status">
              <option value="Lunas" ${(existing?.status || 'Lunas') === 'Lunas' ? 'selected' : ''}>Lunas</option>
              <option value="Tertunda" ${existing?.status === 'Tertunda' ? 'selected' : ''}>Tertunda</option>
            </select>
          </div>
          <input class="input" name="receiptRef" placeholder="No. Kwitansi / Bukti (opsional)" value="${esc(existing?.receiptRef || '')}" />
          <textarea class="input" name="notes" placeholder="Catatan tambahan">${esc(existing?.notes || '')}</textarea>
          <button type="submit" class="btn btn-primary">${existing ? 'Perbarui Transaksi' : 'Simpan Transaksi'}</button>
        </form>`
      );
      const typeSel = modal.querySelector('#keu-type-select');
      const catSel = modal.querySelector('#keu-cat-select');
      typeSel.onchange = () => {
        catSel.innerHTML = catsFor(typeSel.value).map((c) => `<option value="${esc(c)}">${esc(c)}</option>`).join('');
      };
      modal.querySelector('#modal-keu-form').onsubmit = async (e) => {
        e.preventDefault();
        const fd = new FormData(e.target);
        const item = {
          id: existing?.id || Api.genId('KEU'),
          title: fd.get('title'),
          type: fd.get('type'),
          category: fd.get('category'),
          amount: Number(fd.get('amount') || 0),
          dateText: fd.get('dateText'),
          personInCharge: fd.get('personInCharge'),
          notes: fd.get('notes'),
          status: fd.get('status'),
          receiptRef: fd.get('receiptRef') || '',
          recordedBy: existing?.recordedBy || state.session.displayName,
          updatedAt: Date.now(),
        };
        state.db.keuanganData = [item, ...(state.db.keuanganData || []).filter((x) => x.id !== item.id)];
        Api.saveCachedDatabase(state.db);
        closeModal();
        render();
        await Api.postAction('saveKeuangan', item);
        showToast('Transaksi keuangan tersimpan!');
      };
    } else if (action === 'delete-keuangan') {
      state.db.keuanganData = (state.db.keuanganData || []).filter((x) => x.id !== id);
      Api.saveCachedDatabase(state.db);
      render();
      await Api.postAction('deleteKeuangan', { id });
      showToast('Transaksi dihapus');
    } else if (action === 'copy-wa-finance') {
      const f = state._filteredFinance || { summary: Api.computeFinanceSummary(state.db.keuanganData || []), filtered: state.db.keuanganData || [] };
      const s = f.summary;
      const lines = [
        `*LAPORAN KEUANGAN PUMPAKTAB*`,
        `Saldo Bersih (Lunas): ${Api.formatRupiah(s.balance)}`,
        `Pemasukan: ${Api.formatRupiah(s.totalIncome)}`,
        `Pengeluaran: ${Api.formatRupiah(s.totalExpense)}`,
        `---`,
        ...f.filtered.slice(0, 30).map((t, i) => `${i + 1}. [${t.type === 'PEMASUKAN' ? '+' : '-'}${Api.formatRupiah(t.amount)}] ${t.title} (${t.category} • ${t.status || 'Lunas'})`),
      ];
      await copyToClipboard(lines.join('\n'), 'Ringkasan Keuangan disalin ke WhatsApp!');

      // ---------------- SURAT ----------------
    } else if (action === 'set-surat-sub') {
      state.ui.suratSub = val;
      render();
    } else if (action === 'use-surat-template') {
      const idx = parseInt(btn.getAttribute('data-index') || '0', 10);
      const tpl = SURAT_TEMPLATES[idx];
      if (!tpl) return;
      state.ui.suratDraftNum = tpl.num;
      state.ui.suratDraftCat = tpl.cat;
      state.ui.suratDraftTitle = tpl.name;
      state.ui.suratDraftBody = tpl.body;
      state.ui.suratSub = 'buat';
      render();
      showToast(`Template "${tpl.name}" siap diedit & ditandatangani!`);
    } else if (action === 'ack-reminder') {
      const letterId = btn.getAttribute('data-letter-id');
      const r = (state.db.pengingatSuratData || []).find((x) => x.id === id);
      if (r) {
        r.acknowledged = true;
        r.acknowledgedAt = Date.now();
      }
      Api.saveCachedDatabase(state.db);
      render();
      await Api.postAction('acknowledgeSuratReminder', { reminderId: id, letterId, acknowledgedAt: Date.now() });
      showToast('Konfirmasi surat dicatat!');
    } else if (action === 'print-surat') {
      const s = (state.db.suratData || []).find((x) => x.id === id);
      if (s) openSuratPrintModal(s, '');

      // ---------------- BERITA & NOTIFIKASI ----------------
    } else if (action === 'set-feed-sub') {
      state.ui.feedSub = val;
      render();
    } else if (action === 'toggle-like') {
      const p = (state.db.feedData || []).find((x) => x.id === id);
      if (!p) return;
      const me = state.session.displayName;
      const likes = Array.isArray(p.likes) ? [...p.likes] : [];
      const idx = likes.indexOf(me);
      if (idx > -1) likes.splice(idx, 1);
      else likes.push(me);
      p.likes = likes;
      Api.saveCachedDatabase(state.db);
      render();
      await Api.postAction('toggleLikePost', { postId: id, userName: me });
    } else if (action === 'share-feed-wa') {
      const p = (state.db.feedData || []).find((x) => x.id === id);
      if (!p) return;
      const text = `*INFO PUMPAKTAB*\nDari: ${p.authorName} (${p.authorRole})\nWaktu: ${p.time}\n\n${p.text}${p.imageUrl ? '\n\nLampiran: ' + p.imageUrl : ''}`;
      await copyToClipboard(text, 'Pengumuman disalin untuk WhatsApp!');

      // ---------------- BIOMETRIK (WebAuthn — Parity APK) ----------------
    } else if (action === 'biometric-login') {
      try {
        const unlocked = await Api.authenticateBiometric();
        const prof = (state.db.userProfiles || []).find((p) => p.accountKey === unlocked.accountKey);
        saveSession({
          accountKey: unlocked.accountKey,
          displayName: prof?.displayName || unlocked.displayName || unlocked.accountKey,
          role: prof?.role || unlocked.role || 'Panitia',
          photoUrl: prof?.photoUrl || unlocked.photoUrl || '',
        });
        showToast(`Login biometrik berhasil: ${state.session.displayName}`);
        render();
        syncDatabase(true);
      } catch (err) {
        showToast(err?.message || 'Verifikasi biometrik dibatalkan atau gagal.');
      }
    } else if (action === 'enable-biometric') {
      try {
        await Api.enrollBiometric(state.session);
        showToast('Autentikasi Biometrik berhasil diaktifkan di perangkat ini!');
        render();
      } catch (err) {
        showToast(err?.message || 'Gagal mengaktifkan biometrik.');
      }
    } else if (action === 'disable-biometric') {
      Api.disableBiometric();
      showToast('Autentikasi Biometrik dinonaktifkan.');
      render();

      // ---------------- PENGATURAN AKSES MENU ROLE ----------------
    } else if (action === 'toggle-menu-access') {
      const role = btn.getAttribute('data-role');
      const menu = btn.getAttribute('data-menu');
      if (role === 'Admin' && menu === 'set') return showToast('Menu Pengaturan tidak dapat dinonaktifkan untuk Admin');
      const current = [...(state.menuAccess[role] || [])];
      const idx = current.indexOf(menu);
      if (idx > -1) current.splice(idx, 1);
      else current.push(menu);
      state.menuAccess[role] = current;
      await persistSettingKey('menuAccess', JSON.stringify(state.menuAccess));
      showToast(`Akses menu ${role} diperbarui & tersinkron!`);
      render();
    }
  }

  // PWA Install & Network events
  window.addEventListener('beforeinstallprompt', (e) => {
    e.preventDefault();
    state.installPromptEvent = e;
    render();
  });

  window.addEventListener('online', () => {
    Api.flushOfflineQueue().then((r) => {
      if (r.sent > 0) showToast(`Online kembali: ${r.sent} antrean terkirim!`);
      syncDatabase(true);
    });
  });

  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible' && navigator.onLine && Date.now() - lastAutoSyncAt > 20000) {
      syncDatabase(true);
    }
  });

  // Boot
  Api.isBiometricSupported().then((ok) => {
    state.biometricSupported = ok;
    render();
  });
  render();
  syncDatabase(true);
})();
