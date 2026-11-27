// =========================================================================
// PUMPAKTAB PWA - FAST MULTI-BARCODE & QR ATTENDANCE SCANNER
// Mendukung: Multi-scan simultan (BarcodeDetector API + jsQR fallback),
// Scanner Gun USB/Bluetooth, AR Bounding Box berwarna per santri,
// deteksi jam scan otomatis & status Telat berdasarkan batas Admin.
// =========================================================================

window.PumpaktabScanner = (function () {
  const Api = window.PumpaktabApi;

  let active = false;
  let stream = null;
  let rafId = null;
  let clockInterval = null;
  let facingMode = 'environment';
  let detector = null;
  let offscreenCanvas = null;
  let offscreenCtx = null;

  let config = null;
  let statusMode = 'Otomatis';
  let soundEnabled = true;
  let voiceEnabled = true;
  let cooldownMap = new Map();
  let recentTicker = [];
  let scannedCount = 0;
  let lastOverlayBoxes = [];

  function stopCamera() {
    if (rafId) {
      cancelAnimationFrame(rafId);
      rafId = null;
    }
    if (stream) {
      stream.getTracks().forEach((t) => t.stop());
      stream = null;
    }
  }

  function close() {
    active = false;
    stopCamera();
    if (clockInterval) {
      clearInterval(clockInterval);
      clockInterval = null;
    }
    const modal = document.getElementById('scanner-modal-root');
    if (modal) modal.remove();
    if (config && typeof config.onClose === 'function') {
      config.onClose(scannedCount);
    }
  }

  function getActiveCutoff() {
    if (!config) return '07:30';
    return config.target === 'officer'
      ? config.policy.officerLateCutoff
      : config.policy.studentLateCutoff;
  }

  function computeEffectiveStatus(scanTime) {
    const cutoff = getActiveCutoff();
    if (statusMode === 'Otomatis') {
      return Api.evaluateScanAttendance(scanTime, cutoff, config.policy.autoDetectLateOnScan);
    }
    if (statusMode === 'Telat') {
      return {
        status: 'Telat',
        lateMinutes: Api.computeLateMinutes(scanTime, cutoff),
        cutoffTime: cutoff,
      };
    }
    return { status: statusMode, lateMinutes: 0, cutoffTime: cutoff };
  }

  function handleDecodedValue(rawValue, bbox = null) {
    const code = String(rawValue || '').trim();
    if (!code || !config) return null;

    const nowMs = Date.now();
    const lastSeen = cooldownMap.get(code) || 0;
    if (nowMs - lastSeen < 2200) {
      return { skip: true };
    }
    cooldownMap.set(code, nowMs);

    const nowDate = new Date();
    const scanTime = Api.formatTimeHms(nowDate);
    const evalResult = computeEffectiveStatus(scanTime);

    if (config.target === 'student') {
      const student = Api.resolveStudentBarcode(code, config.students);
      if (!student) {
        Api.playDistinctFeedback({ kind: 'unknown', key: code, soundEnabled, voiceEnabled: false });
        updateFeedbackBanner({
          color: '#ef4444',
          initials: '?',
          title: 'Kode Tidak Dikenali',
          subtitle: `${code.slice(0, 36)} • Pukul ${scanTime}`,
          badge: 'TIDAK VALID',
          badgeClass: 'badge-danger',
        });
        return { color: '#ef4444', label: 'Tidak Dikenal', bbox };
      }

      const alreadyToday = config.isAlreadyScanned(student.id);
      const color = Api.distinctColorForKey(`${student.id}_${student.name}`);

      if (alreadyToday && statusMode === 'Otomatis') {
        Api.playDistinctFeedback({
          kind: 'duplicate',
          key: student.id,
          name: student.name,
          statusText: 'sudah absen',
          soundEnabled,
          voiceEnabled,
        });
        updateFeedbackBanner({
          color: '#38bdf8',
          initials: Api.initialsOf(student.name),
          title: student.name,
          subtitle: `${student.classId} (${student.gender}) • Sudah tercatat hari ini`,
          badge: 'SUDAH ABSEN',
          badgeClass: 'badge-info',
        });
        return { color: '#38bdf8', label: `${student.name} (Sudah)`, bbox };
      }

      const lateSuffix = evalResult.lateMinutes > 0 ? ` (+${evalResult.lateMinutes} mnt)` : '';
      const record = {
        id: `ABS_${config.sessionDate}_${config.phase}_${student.id}`,
        studentId: student.id,
        studentName: student.name,
        classId: student.classId,
        gender: student.gender,
        phase: config.phase,
        sessionDate: config.sessionDate,
        status: evalResult.status,
        scanTime,
        lateMinutes: evalResult.lateMinutes,
        cutoffTime: evalResult.cutoffTime,
        notes: `Scan QR/Barcode pukul ${scanTime} (Batas ${evalResult.cutoffTime})${lateSuffix}`,
        recordedBy: config.recordedBy,
        recordedAt: nowMs,
      };

      config.onRecordStudent(record);
      scannedCount++;

      const kind = evalResult.status === 'Telat' ? 'telat' : 'hadir';
      Api.playDistinctFeedback({
        kind,
        key: `${student.id}_${student.name}`,
        name: student.name,
        statusText: evalResult.status === 'Telat' ? `terlambat ${evalResult.lateMinutes} menit` : evalResult.status,
        soundEnabled,
        voiceEnabled,
      });

      updateFeedbackBanner({
        color: evalResult.status === 'Telat' ? '#f59e0b' : color,
        initials: Api.initialsOf(student.name),
        title: student.name,
        subtitle: `${student.classId} (${student.gender}) • Pukul ${scanTime} • Batas ${evalResult.cutoffTime}`,
        badge: `${evalResult.status.toUpperCase()}${lateSuffix}`,
        badgeClass: evalResult.status === 'Telat' ? 'badge-warning' : 'badge-success',
      });

      recentTicker.unshift({
        name: student.name,
        meta: `${student.classId} • ${scanTime}`,
        status: evalResult.status,
        lateMinutes: evalResult.lateMinutes,
        color,
      });
      recentTicker = recentTicker.slice(0, 12);
      renderTicker();
      return { color, label: `${student.name} • ${scanTime}`, bbox };
    } else {
      const officer = Api.resolveOfficerQr(code, config.officers);
      if (!officer) {
        Api.playDistinctFeedback({ kind: 'unknown', key: code, soundEnabled, voiceEnabled: false });
        updateFeedbackBanner({
          color: '#ef4444',
          initials: '?',
          title: 'QR Petugas Tidak Dikenali',
          subtitle: `${code.slice(0, 36)} • Pukul ${scanTime}`,
          badge: 'TIDAK VALID',
          badgeClass: 'badge-danger',
        });
        return { color: '#ef4444', label: 'Tidak Dikenal', bbox };
      }

      const color = Api.distinctColorForKey(`${officer.id}_${officer.officerName}`);
      const lateSuffix = evalResult.lateMinutes > 0 ? ` (+${evalResult.lateMinutes} mnt)` : '';
      const record = {
        id: `ABSP_${config.sessionDate}_${officer.id}`,
        assignmentId: officer.id,
        officerName: officer.officerName,
        dutyRole: officer.dutyRole || 'Penyimak',
        phase: officer.phase || config.phase,
        classOrRegu: officer.classOrRegu || '-',
        sessionDate: config.sessionDate,
        dayName: officer.dayName || Api.formatDayIndo(nowDate),
        timeRange: officer.timeRange || '-',
        status: evalResult.status,
        substituteName: '',
        notes: `Scan QR pukul ${scanTime} • Batas ${evalResult.cutoffTime}${lateSuffix}`,
        recordedBy: config.recordedBy,
        recordedAt: nowMs,
      };

      config.onRecordOfficer(record);
      scannedCount++;

      const kind = evalResult.status === 'Telat' ? 'telat' : 'hadir';
      Api.playDistinctFeedback({
        kind,
        key: officer.id,
        name: officer.officerName,
        statusText: evalResult.status === 'Telat' ? `terlambat ${evalResult.lateMinutes} menit` : evalResult.status,
        soundEnabled,
        voiceEnabled,
      });

      updateFeedbackBanner({
        color: evalResult.status === 'Telat' ? '#f59e0b' : color,
        initials: Api.initialsOf(officer.officerName),
        title: officer.officerName,
        subtitle: `${officer.dutyRole} • ${officer.classOrRegu || '-'} • Pukul ${scanTime}`,
        badge: `${evalResult.status.toUpperCase()}${lateSuffix}`,
        badgeClass: evalResult.status === 'Telat' ? 'badge-warning' : 'badge-success',
      });

      recentTicker.unshift({
        name: officer.officerName,
        meta: `${officer.dutyRole} • ${scanTime}`,
        status: evalResult.status,
        lateMinutes: evalResult.lateMinutes,
        color,
      });
      recentTicker = recentTicker.slice(0, 12);
      renderTicker();
      return { color, label: `${officer.officerName} • ${scanTime}`, bbox };
    }
  }

  function updateFeedbackBanner({ color, initials, title, subtitle, badge, badgeClass }) {
    const box = document.getElementById('scanner-feedback-banner');
    if (!box) return;
    box.style.borderColor = color;
    box.innerHTML = `
      <div class="row-between">
        <div class="row" style="flex:1;min-width:0;">
          <div class="avatar" style="background:${Api.esc(color)};">${Api.esc(initials)}</div>
          <div style="min-width:0;">
            <div style="font-weight:800;font-size:15px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${Api.esc(title)}</div>
            <div style="font-size:11px;color:#cbd5e1;">${Api.esc(subtitle)}</div>
          </div>
        </div>
        <span class="badge ${Api.esc(badgeClass)}">${Api.esc(badge)}</span>
      </div>
    `;
    const counter = document.getElementById('scanner-count-badge');
    if (counter) counter.textContent = `${scannedCount} tercatat`;
  }

  function renderTicker() {
    const el = document.getElementById('scanner-ticker');
    if (!el) return;
    if (!recentTicker.length) {
      el.innerHTML = `<span style="font-size:11px;color:#94a3b8;">Arahkan kamera ke beberapa QR / barcode santri sekaligus, atau pakai scanner USB/ketik ID...</span>`;
      return;
    }
    el.innerHTML = recentTicker
      .map(
        (t) => `
        <span class="chip" style="border-color:${Api.esc(t.color)};color:#fff;background:rgba(15,23,42,0.9);white-space:nowrap;">
          <span style="width:8px;height:8px;border-radius:50%;background:${Api.esc(t.color)};display:inline-block;"></span>
          ${Api.esc(t.name)} • ${Api.esc(t.meta)} (${Api.esc(t.status)}${t.lateMinutes > 0 ? ' +' + t.lateMinutes + 'm' : ''})
        </span>`
      )
      .join('');
  }

  function drawOverlay(video, canvas) {
    if (!canvas || !video) return;
    const w = canvas.clientWidth || window.innerWidth;
    const h = canvas.clientHeight || window.innerHeight;
    if (canvas.width !== w || canvas.height !== h) {
      canvas.width = w;
      canvas.height = h;
    }
    const ctx = canvas.getContext('2d');
    ctx.clearRect(0, 0, w, h);

    // Subtle targeting corners
    const padX = Math.min(w * 0.12, 64);
    const padY = Math.min(h * 0.22, 130);
    const bw = w - padX * 2;
    const bh = h - padY * 2;
    ctx.strokeStyle = 'rgba(16, 185, 129, 0.55)';
    ctx.lineWidth = 3;
    ctx.setLineDash([12, 10]);
    ctx.strokeRect(padX, padY, bw, bh);
    ctx.setLineDash([]);

    const now = Date.now();
    lastOverlayBoxes = lastOverlayBoxes.filter((b) => now - b.ts < 1400);
    const vw = video.videoWidth || 1;
    const vh = video.videoHeight || 1;
    const scale = Math.max(w / vw, h / vh);
    const offsetX = (w - vw * scale) / 2;
    const offsetY = (h - vh * scale) / 2;

    for (const item of lastOverlayBoxes) {
      if (!item.bbox) continue;
      const x = item.bbox.x * scale + offsetX;
      const y = item.bbox.y * scale + offsetY;
      const rw = item.bbox.width * scale;
      const rh = item.bbox.height * scale;

      ctx.strokeStyle = item.color || '#10b981';
      ctx.lineWidth = 4;
      ctx.strokeRect(x, y, rw, rh);

      if (item.label) {
        ctx.font = 'bold 13px system-ui, sans-serif';
        const tw = ctx.measureText(item.label).width + 14;
        ctx.fillStyle = item.color || '#10b981';
        ctx.fillRect(x, Math.max(4, y - 26), tw, 22);
        ctx.fillStyle = '#04130d';
        ctx.fillText(item.label, x + 7, Math.max(19, y - 11));
      }
    }
  }

  async function scanLoop() {
    if (!active) return;
    const video = document.getElementById('scanner-video');
    const canvas = document.getElementById('scanner-canvas');
    if (video && video.readyState >= 2) {
      try {
        if (detector) {
          const barcodes = await detector.detect(video);
          for (const b of barcodes) {
            const res = handleDecodedValue(b.rawValue, b.boundingBox);
            if (res && !res.skip && b.boundingBox) {
              lastOverlayBoxes.push({ ...res, ts: Date.now() });
            }
          }
        } else if (typeof window.jsQR === 'function') {
          if (!offscreenCanvas) {
            offscreenCanvas = document.createElement('canvas');
            offscreenCtx = offscreenCanvas.getContext('2d', { willReadFrequently: true });
          }
          const vw = video.videoWidth;
          const vh = video.videoHeight;
          if (vw > 0 && vh > 0) {
            const scale = Math.min(1, 640 / vw);
            offscreenCanvas.width = Math.floor(vw * scale);
            offscreenCanvas.height = Math.floor(vh * scale);
            offscreenCtx.drawImage(video, 0, 0, offscreenCanvas.width, offscreenCanvas.height);
            const imgData = offscreenCtx.getImageData(0, 0, offscreenCanvas.width, offscreenCanvas.height);
            const qr = window.jsQR(imgData.data, imgData.width, imgData.height, { inversionAttempts: 'dontInvert' });
            if (qr && qr.data) {
              const loc = qr.location;
              const minX = Math.min(loc.topLeftCorner.x, loc.bottomLeftCorner.x) / scale;
              const minY = Math.min(loc.topLeftCorner.y, loc.topRightCorner.y) / scale;
              const maxX = Math.max(loc.topRightCorner.x, loc.bottomRightCorner.x) / scale;
              const maxY = Math.max(loc.bottomLeftCorner.y, loc.bottomRightCorner.y) / scale;
              const bbox = { x: minX, y: minY, width: maxX - minX, height: maxY - minY };
              const res = handleDecodedValue(qr.data, bbox);
              if (res && !res.skip) {
                lastOverlayBoxes.push({ ...res, ts: Date.now() });
              }
            }
          }
        }
      } catch (_) {}
      drawOverlay(video, canvas);
    }
    rafId = requestAnimationFrame(scanLoop);
  }

  async function startCamera() {
    stopCamera();
    const statusEl = document.getElementById('scanner-cam-status');
    const video = document.getElementById('scanner-video');
    if (!video) return;

    detector = null;
    if ('BarcodeDetector' in window) {
      try {
        detector = new window.BarcodeDetector({
          formats: ['qr_code', 'code_128', 'code_39', 'ean_13', 'ean_8', 'data_matrix'],
        });
      } catch (_) {
        detector = null;
      }
    }

    if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
      if (statusEl) statusEl.textContent = 'Kamera tidak tersedia — gunakan Scanner USB / input kode di bawah.';
      return;
    }

    try {
      stream = await navigator.mediaDevices.getUserMedia({
        video: {
          facingMode: { ideal: facingMode },
          width: { ideal: 1280 },
          height: { ideal: 720 },
        },
        audio: false,
      });
      video.srcObject = stream;
      await video.play();
      if (statusEl) {
        statusEl.textContent = detector
          ? 'Mode Multi-Barcode Cepat Aktif (QR + Code128 simultan)'
          : typeof window.jsQR === 'function'
          ? 'Mode Kamera QR Aktif (jsQR) + Support Scanner USB'
          : 'Kamera aktif • Gunakan input Scanner USB/Manual di bawah';
      }
      rafId = requestAnimationFrame(scanLoop);
    } catch (err) {
      if (statusEl) {
        statusEl.textContent = `Izin kamera ditolak/tidak tersedia (${err.message}). Gunakan input Scanner USB / ID manual.`;
      }
    }
  }

  function open(opts) {
    config = opts;
    active = true;
    statusMode = 'Otomatis';
    cooldownMap = new Map();
    recentTicker = [];
    scannedCount = 0;
    lastOverlayBoxes = [];

    const cutoff = getActiveCutoff();
    const modes =
      opts.target === 'officer'
        ? ['Otomatis', 'Hadir', 'Telat', 'Badal']
        : ['Otomatis', 'Hadir', 'Telat', 'Izin', 'Sakit'];

    const existing = document.getElementById('scanner-modal-root');
    if (existing) existing.remove();

    const modal = document.createElement('div');
    modal.id = 'scanner-modal-root';
    modal.className = 'scanner-modal';
    modal.innerHTML = `
      <div class="scanner-stage">
        <video id="scanner-video" class="scanner-video" playsinline muted></video>
        <canvas id="scanner-canvas" class="scanner-canvas"></canvas>

        <div class="scanner-hud-top">
          <div class="scanner-pill row-between">
            <div>
              <div style="font-weight:900;font-size:15px;">
                ${opts.target === 'officer' ? 'Scan QR Absensi Petugas' : 'Scan Cepat Multi-Barcode Santri'}
              </div>
              <div id="scanner-cam-status" style="font-size:11px;color:#94a3b8;">Membuka kamera...</div>
            </div>
            <div class="row">
              <span id="scanner-clock-badge" class="badge badge-info">${Api.formatTimeHms()} • ≤ ${Api.esc(cutoff)}</span>
              <span id="scanner-count-badge" class="badge badge-success">0 tercatat</span>
              <button class="btn btn-sm" id="scanner-flip-btn" title="Ganti Kamera">🔄</button>
              <button class="btn btn-sm" id="scanner-sound-btn" title="Suara Nada">🔊</button>
              <button class="btn btn-sm" id="scanner-voice-btn" title="Sebut Nama">🗣️</button>
              <button class="btn btn-sm btn-danger" id="scanner-close-btn">✕ Selesai</button>
            </div>
          </div>

          <div id="scanner-feedback-banner" class="scanner-pill" style="border-color:rgba(16,185,129,0.5);">
            <div style="font-size:13px;font-weight:700;">Siap Memindai — Waktu scan terdeteksi otomatis</div>
            <div style="font-size:11px;color:#94a3b8;">Scan setelah pukul ${Api.esc(cutoff)} otomatis tercatat TELAT (dapat diubah Admin).</div>
          </div>
        </div>

        <div class="scanner-hud-bottom">
          <div class="scanner-pill col">
            <div class="row" id="scanner-mode-chips">
              ${modes
                .map(
                  (m) => `
                  <button class="chip ${m === statusMode ? 'active' : ''}" data-scan-mode="${Api.esc(m)}">
                    ${m === 'Otomatis' ? `⚡ Auto ≤ ${Api.esc(cutoff)}` : Api.esc(m)}
                  </button>`
                )
                .join('')}
            </div>

            <div class="ticker-row" id="scanner-ticker"></div>

            <form id="scanner-manual-form" class="row" style="flex-wrap:nowrap;">
              <input id="scanner-manual-input" class="input" placeholder="Scanner USB / ketik ID Santri atau kode QR lalu Enter..." autocomplete="off" />
              <button type="submit" class="btn btn-primary">Absen</button>
            </form>
          </div>
        </div>
      </div>
    `;

    document.body.appendChild(modal);
    renderTicker();

    document.getElementById('scanner-close-btn').onclick = close;
    document.getElementById('scanner-flip-btn').onclick = () => {
      facingMode = facingMode === 'environment' ? 'user' : 'environment';
      startCamera();
    };
    const soundBtn = document.getElementById('scanner-sound-btn');
    soundBtn.onclick = () => {
      soundEnabled = !soundEnabled;
      soundBtn.textContent = soundEnabled ? '🔊' : '🔇';
    };
    const voiceBtn = document.getElementById('scanner-voice-btn');
    voiceBtn.onclick = () => {
      voiceEnabled = !voiceEnabled;
      voiceBtn.textContent = voiceEnabled ? '🗣️' : '🤫';
    };

    modal.querySelectorAll('[data-scan-mode]').forEach((btn) => {
      btn.onclick = () => {
        statusMode = btn.getAttribute('data-scan-mode');
        modal.querySelectorAll('[data-scan-mode]').forEach((b) => b.classList.toggle('active', b === btn));
      };
    });

    const manualForm = document.getElementById('scanner-manual-form');
    const manualInput = document.getElementById('scanner-manual-input');
    manualForm.onsubmit = (e) => {
      e.preventDefault();
      const val = manualInput.value.trim();
      if (!val) return;
      cooldownMap.delete(val);
      handleDecodedValue(val, null);
      manualInput.value = '';
      manualInput.focus();
    };

    clockInterval = setInterval(() => {
      const badge = document.getElementById('scanner-clock-badge');
      if (badge) {
        const nowStr = Api.formatTimeHms();
        const isLateNow = Api.computeLateMinutes(nowStr, cutoff) > 0;
        badge.textContent = `${nowStr} • ≤ ${cutoff}`;
        badge.className = `badge ${isLateNow ? 'badge-warning' : 'badge-info'}`;
      }
    }, 1000);

    startCamera();
  }

  // =========================================================================
  // STUDENT ACHIEVEMENT QR/BARCODE DETECTOR (PARITY DENGAN StudentAchievementQrDialog.kt)
  // =========================================================================
  function openAchievementScanner({ students = [], onStudentSelected, onClose }) {
    let achActive = true;
    let achStream = null;
    let achRafId = null;
    let achFacing = 'environment';
    let achTorch = false;
    let achDetector = null;
    let achCanvas = null;
    let achCtx = null;
    let lastScanAt = 0;

    function stopAchCam() {
      if (achRafId) {
        cancelAnimationFrame(achRafId);
        achRafId = null;
      }
      if (achStream) {
        achStream.getTracks().forEach((t) => t.stop());
        achStream = null;
      }
    }

    function closeAch(invokeCallback = true) {
      achActive = false;
      stopAchCam();
      const el = document.getElementById('achievement-scanner-modal-root');
      if (el) el.remove();
      if (invokeCallback && typeof onClose === 'function') onClose();
    }

    function setError(msg) {
      const box = document.getElementById('ach-scan-status-box');
      if (!box) return;
      if (!msg) {
        box.style.borderColor = 'rgba(255,255,255,0.16)';
        box.style.background = 'rgba(9,15,30,0.86)';
        box.innerHTML = `<div style="font-size:12px;color:#e2e8f0;text-align:center;">Arahkan kamera ke QR Kartu Ujian / Kartu Barcode Santri untuk melihat rincian perolehan Fase Pra, Utama, dan Remidi.</div>`;
      } else {
        box.style.borderColor = '#ef4444';
        box.style.background = 'rgba(127,29,29,0.92)';
        box.innerHTML = `<div style="font-size:12px;color:#fff;font-weight:700;">⚠️ ${Api.esc(msg)}</div>`;
      }
    }

    function showCandidates(studentName, candidates) {
      const wrap = document.getElementById('ach-ambiguous-wrap');
      if (!wrap) return;
      if (!candidates || !candidates.length) {
        wrap.innerHTML = '';
        return;
      }
      wrap.innerHTML = `
        <div class="scanner-pill col" style="border-color:#f59e0b;gap:6px;">
          <div style="font-weight:800;font-size:13px;color:#fbbf24;">Pilih Santri (${Api.esc(studentName)})</div>
          ${candidates
            .map(
              (c) => `
              <button type="button" class="btn btn-sm" data-pick-ach-student="${Api.esc(c.id)}" style="justify-content:space-between;width:100%;background:rgba(255,255,255,0.08);color:#fff;">
                <span>${Api.esc(c.name)} (${Api.esc(c.id)})</span>
                <span style="color:#93c5fd;font-size:11px;">Kelas ${Api.esc(c.classId)} • ${Api.esc(c.gender)}</span>
              </button>`
            )
            .join('')}
        </div>`;
      wrap.querySelectorAll('[data-pick-ach-student]').forEach((btn) => {
        btn.onclick = () => {
          const pickedId = btn.getAttribute('data-pick-ach-student');
          const picked = candidates.find((x) => String(x.id) === String(pickedId));
          if (picked) {
            closeAch(false);
            if (typeof onStudentSelected === 'function') onStudentSelected(picked);
          }
        };
      });
    }

    function processCode(raw, fromManual = false) {
      const clean = String(raw || '').trim();
      if (!clean) return;
      const now = Date.now();
      if (!fromManual && now - lastScanAt < 1200) return;
      lastScanAt = now;

      const res = Api.resolveStudentBarcodeResult(clean, students);
      if (res.status === 'matched') {
        Api.playDistinctFeedback({
          kind: 'hadir',
          key: res.student.id,
          name: res.student.name,
          soundEnabled: true,
          voiceEnabled: false,
        });
        closeAch(false);
        if (typeof onStudentSelected === 'function') onStudentSelected(res.student);
      } else if (res.status === 'multiple') {
        setError('');
        showCandidates(res.studentName, res.candidates);
      } else {
        showCandidates('', []);
        setError(res.reason || 'QR santri tidak ditemukan.');
        if (fromManual) {
          Api.playDistinctFeedback({ kind: 'unknown', key: clean, soundEnabled: true, voiceEnabled: false });
        }
      }
    }

    function drawGuide(video, canvas) {
      if (!canvas || !video) return;
      const w = canvas.clientWidth || window.innerWidth;
      const h = canvas.clientHeight || window.innerHeight;
      if (canvas.width !== w || canvas.height !== h) {
        canvas.width = w;
        canvas.height = h;
      }
      const ctx = canvas.getContext('2d');
      ctx.clearRect(0, 0, w, h);
      const box = Math.min(w, h) * 0.62;
      const left = (w - box) / 2;
      const top = (h - box) / 2;
      ctx.strokeStyle = '#34d399';
      ctx.lineWidth = 4;
      ctx.strokeRect(left, top, box, box);
    }

    async function achLoop() {
      if (!achActive) return;
      const video = document.getElementById('ach-scanner-video');
      const canvas = document.getElementById('ach-scanner-canvas');
      if (video && video.readyState >= 2) {
        try {
          if (achDetector) {
            const found = await achDetector.detect(video);
            if (found && found.length) {
              processCode(found[0].rawValue, false);
            }
          } else if (typeof window.jsQR === 'function') {
            if (!achCanvas) {
              achCanvas = document.createElement('canvas');
              achCtx = achCanvas.getContext('2d', { willReadFrequently: true });
            }
            const vw = video.videoWidth;
            const vh = video.videoHeight;
            if (vw > 0 && vh > 0) {
              const scale = Math.min(1, 640 / vw);
              achCanvas.width = Math.floor(vw * scale);
              achCanvas.height = Math.floor(vh * scale);
              achCtx.drawImage(video, 0, 0, achCanvas.width, achCanvas.height);
              const imgData = achCtx.getImageData(0, 0, achCanvas.width, achCanvas.height);
              const qr = window.jsQR(imgData.data, imgData.width, imgData.height, { inversionAttempts: 'dontInvert' });
              if (qr && qr.data) {
                processCode(qr.data, false);
              }
            }
          }
        } catch (_) {}
        drawGuide(video, canvas);
      }
      if (achActive) achRafId = requestAnimationFrame(achLoop);
    }

    async function startAchCam() {
      stopAchCam();
      const statusEl = document.getElementById('ach-cam-status');
      const video = document.getElementById('ach-scanner-video');
      if (!video) return;

      achDetector = null;
      if ('BarcodeDetector' in window) {
        try {
          achDetector = new window.BarcodeDetector({
            formats: ['qr_code', 'code_128', 'code_39', 'ean_13', 'ean_8', 'data_matrix'],
          });
        } catch (_) {
          achDetector = null;
        }
      }

      if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
        if (statusEl) statusEl.textContent = 'Kamera tidak tersedia — gunakan input Manual/USB di bawah.';
        return;
      }

      try {
        achStream = await navigator.mediaDevices.getUserMedia({
          video: { facingMode: { ideal: achFacing }, width: { ideal: 1280 }, height: { ideal: 720 } },
          audio: false,
        });
        video.srcObject = achStream;
        await video.play();
        if (statusEl) {
          statusEl.textContent = achDetector
            ? 'Detail nilai Pra & Utama otomatis tampil (QR + Barcode)'
            : typeof window.jsQR === 'function'
            ? 'Detail nilai Pra & Utama otomatis tampil (Kamera QR)'
            : 'Kamera aktif • Gunakan input Manual/USB';
        }
        achRafId = requestAnimationFrame(achLoop);
      } catch (err) {
        if (statusEl) statusEl.textContent = `Kamera tidak tersedia (${err.message}). Gunakan input Manual/USB.`;
      }
    }

    const existing = document.getElementById('achievement-scanner-modal-root');
    if (existing) existing.remove();

    const modal = document.createElement('div');
    modal.id = 'achievement-scanner-modal-root';
    modal.className = 'scanner-modal';
    modal.innerHTML = `
      <div class="scanner-stage">
        <video id="ach-scanner-video" class="scanner-video" playsinline muted></video>
        <canvas id="ach-scanner-canvas" class="scanner-canvas"></canvas>

        <div class="scanner-hud-top">
          <div class="scanner-pill row-between">
            <div style="min-width:0;">
              <div style="font-weight:900;font-size:15px;">📷 Deteksi Perolehan QR Santri</div>
              <div id="ach-cam-status" style="font-size:11px;color:#94a3b8;">Membuka kamera...</div>
            </div>
            <div class="row">
              <button type="button" class="btn btn-sm" id="ach-torch-btn" title="Flash">🔦 Flash</button>
              <button type="button" class="btn btn-sm" id="ach-flip-btn" title="Ganti Kamera">🔄 Kamera</button>
              <button type="button" class="btn btn-sm btn-danger" id="ach-close-btn">✕ Tutup</button>
            </div>
          </div>

          <form id="ach-manual-form" class="scanner-pill row" style="flex-wrap:nowrap;">
            <input id="ach-manual-input" class="input" placeholder="Tempel QR / SNT-ID / ID / Nama Santri lalu Enter..." autocomplete="off" />
            <button type="submit" class="btn btn-primary">Cek</button>
          </form>
        </div>

        <div class="scanner-hud-bottom">
          <div id="ach-ambiguous-wrap"></div>
          <div id="ach-scan-status-box" class="scanner-pill">
            <div style="font-size:12px;color:#e2e8f0;text-align:center;">Arahkan kamera ke QR Kartu Ujian / Kartu Barcode Santri untuk melihat rincian perolehan Fase Pra, Utama, dan Remidi.</div>
          </div>
        </div>
      </div>
    `;

    document.body.appendChild(modal);

    document.getElementById('ach-close-btn').onclick = () => closeAch(true);
    document.getElementById('ach-flip-btn').onclick = () => {
      achFacing = achFacing === 'environment' ? 'user' : 'environment';
      achTorch = false;
      startAchCam();
    };
    document.getElementById('ach-torch-btn').onclick = async () => {
      const track = achStream?.getVideoTracks?.()[0];
      if (!track || typeof track.applyConstraints !== 'function') return;
      try {
        achTorch = !achTorch;
        await track.applyConstraints({ advanced: [{ torch: achTorch }] });
        document.getElementById('ach-torch-btn').classList.toggle('btn-warning', achTorch);
      } catch (_) {
        achTorch = false;
      }
    };

    const form = document.getElementById('ach-manual-form');
    const inp = document.getElementById('ach-manual-input');
    form.onsubmit = (e) => {
      e.preventDefault();
      const val = inp.value.trim();
      if (!val) return;
      processCode(val, true);
    };

    startAchCam();
  }

  return { open, close, openAchievementScanner };
})();
