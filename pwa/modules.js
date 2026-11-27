// =========================================================================
// PUMPAKTAB PWA - MODUL OPERASIONAL LENGKAP (100% PARITY DENGAN APK)
// Agenda (Absensi Santri/Petugas, Jadwal, Petugas, Juknis PDF, Batasan),
// Keuangan (Donut Chart, Cashflow, Edit), Surat (3 Tab + TTD Digital),
// Berita & Notifikasi, dan Pengaturan Lengkap (9 Tema, Visual, Role, Reset).
// =========================================================================

window.PumpaktabModules = (function () {
  const Api = window.PumpaktabApi;
  const { esc } = Api;

  // -----------------------------------------------------------------------
  // 1. AGENDA & JUKNIS (6 SUB-TABS SAMA PERSIS DENGAN APK)
  // -----------------------------------------------------------------------
  function renderAgenda(state) {
    const sub = state.ui.agendaSub || 'absensi_santri';
    const tabs = [
      { id: 'absensi_santri', label: '📷 Absensi Santri' },
      { id: 'absensi_petugas', label: '🪪 Absensi Petugas' },
      { id: 'jadwal', label: '📅 Jadwal' },
      { id: 'petugas', label: '🧑‍🏫 Petugas' },
      { id: 'juknis', label: '📄 Juknis PDF' },
      { id: 'batasan', label: '📖 Batasan' },
    ];
    let body = '';
    if (sub === 'absensi_santri') body = renderStudentAttendance(state);
    else if (sub === 'absensi_petugas') body = renderOfficerAttendance(state);
    else if (sub === 'jadwal') body = renderJadwal(state);
    else if (sub === 'petugas') body = renderPetugas(state);
    else if (sub === 'juknis') body = renderJuknis(state);
    else if (sub === 'batasan') body = renderBatasan(state);

    return `
      <div class="card no-print">
        <div class="h-scroll">
          ${tabs
            .map(
              (t) => `<button class="chip ${sub === t.id ? 'active' : ''}" data-action="set-agenda-sub" data-value="${t.id}">${t.label}</button>`
            )
            .join('')}
        </div>
      </div>
      ${body}
    `;
  }

  function renderStudentAttendance(state) {
    const policy = state.timePolicy;
    const isAdmin = state.session?.role === 'Admin';
    const phase = state.ui.phase || 'utama';
    const sessionDate = state.ui.sessionDate || Api.formatDateIso();
    const classFilter = state.ui.attClass || 'ALL';
    const genderFilter = state.ui.attGender || 'ALL';

    const classes = [...new Set((state.db.students || []).map((s) => s.classId).filter(Boolean))].sort();
    const filteredStudents = (state.db.students || []).filter((s) => {
      if (classFilter !== 'ALL' && s.classId !== classFilter) return false;
      if (genderFilter !== 'ALL' && s.gender !== genderFilter) return false;
      return true;
    });

    const allAtt = state.studentAttendance || [];
    const todayAtt = allAtt.filter((r) => r.sessionDate === sessionDate && r.phase === phase);
    const todayMap = {};
    todayAtt.forEach((r) => { todayMap[r.studentId] = r; });

    const hadirCount = todayAtt.filter((r) => r.status === 'Hadir').length;
    const telatCount = todayAtt.filter((r) => r.status === 'Telat').length;
    const izinSakitCount = todayAtt.filter((r) => r.status === 'Izin' || r.status === 'Sakit').length;
    const belumCount = Math.max(0, filteredStudents.length - filteredStudents.filter((s) => todayMap[s.id]).length);
    const recaps = Api.computeStudentRecaps(filteredStudents, allAtt.filter((r) => r.phase === phase), policy.studentLateCutoff);

    return `
      <div class="card card-accent">
        <div class="card-header">
          <div>
            <h3 class="card-title">📷 Absensi Cepat QR / Barcode Santri</h3>
            <div class="card-sub">Waktu scan terdeteksi otomatis • Batas Telat Santri: <strong>${esc(policy.studentLateCutoff)}</strong> (${policy.autoDetectLateOnScan ? 'Auto-Telat Aktif' : 'Manual'})</div>
          </div>
          <div class="row no-print">
            <button class="btn btn-primary" data-action="open-student-scanner">📷 Scan Multi-Barcode</button>
            ${isAdmin ? `<button class="btn btn-warning" data-action="open-cutoff-modal">⏱️ Atur Batas Telat</button>` : ''}
            <button class="btn" data-action="copy-wa-student-recap">📋 Salin WA</button>
            <button class="btn" data-action="print-page">🖨️ PDF</button>
          </div>
        </div>

        <div class="row no-print" style="margin-bottom:12px;">
          <input type="date" class="input" style="max-width:170px;" value="${esc(sessionDate)}" data-change="set-session-date" />
          <select class="input" style="max-width:140px;" data-change="set-phase">
            <option value="pra" ${phase === 'pra' ? 'selected' : ''}>Fase: Pra</option>
            <option value="utama" ${phase === 'utama' ? 'selected' : ''}>Fase: Utama</option>
            <option value="remidi" ${phase === 'remidi' ? 'selected' : ''}>Fase: Remidi</option>
          </select>
          <select class="input" style="max-width:140px;" data-change="set-att-class">
            <option value="ALL">Semua Kelas</option>
            ${classes.map((c) => `<option value="${esc(c)}" ${classFilter === c ? 'selected' : ''}>Kelas ${esc(c)}</option>`).join('')}
          </select>
          <select class="input" style="max-width:140px;" data-change="set-att-gender">
            <option value="ALL">Putra & Putri</option>
            <option value="Putra" ${genderFilter === 'Putra' ? 'selected' : ''}>Putra</option>
            <option value="Putri" ${genderFilter === 'Putri' ? 'selected' : ''}>Putri</option>
          </select>
        </div>

        <div class="grid-4" style="margin-bottom:14px;">
          <div class="stat-tile"><div class="stat-value" style="color:var(--success);">${hadirCount}</div><div class="stat-label">Hadir Tepat Waktu</div></div>
          <div class="stat-tile"><div class="stat-value" style="color:var(--warning);">${telatCount}</div><div class="stat-label">Telat (&gt; ${esc(policy.studentLateCutoff)})</div></div>
          <div class="stat-tile"><div class="stat-value" style="color:var(--primary);">${izinSakitCount}</div><div class="stat-label">Izin / Sakit</div></div>
          <div class="stat-tile"><div class="stat-value" style="color:var(--danger);">${belumCount}</div><div class="stat-label">Belum Scan (${esc(sessionDate)})</div></div>
        </div>

        <h4 style="margin:6px 0 8px;">Kehadiran Sesi ${esc(sessionDate)}</h4>
        <div class="table-wrap" style="margin-bottom:16px;">
          <table>
            <thead><tr><th>Santri</th><th>Kelas</th><th>Jam Scan</th><th>Status</th><th class="no-print">Aksi Cepat</th></tr></thead>
            <tbody>
              ${
                filteredStudents.length
                  ? filteredStudents.slice(0, 120).map((s) => {
                      const r = todayMap[s.id];
                      const color = Api.distinctColorForKey(`${s.id}_${s.name}`);
                      const badgeCls = !r ? 'badge-danger' : r.status === 'Hadir' ? 'badge-success' : r.status === 'Telat' ? 'badge-warning' : 'badge-info';
                      const lateTxt = r && r.lateMinutes > 0 ? ` (+${r.lateMinutes}m)` : '';
                      return `
                        <tr>
                          <td>
                            <div class="row-nowrap">
                              <span class="avatar" style="width:30px;height:30px;font-size:11px;background:${esc(color)};">${esc(Api.initialsOf(s.name))}</span>
                              <div><div style="font-weight:700;">${esc(s.name)}</div><div style="font-size:11px;color:var(--muted);">ID: ${esc(s.id)} • ${esc(s.gender)}</div></div>
                            </div>
                          </td>
                          <td>${esc(s.classId)}</td>
                          <td><strong>${esc(r?.scanTime || '-')}</strong></td>
                          <td><span class="badge ${badgeCls}">${esc(r ? r.status + lateTxt : 'Belum')}</span></td>
                          <td class="no-print">
                            <div class="row">
                              ${['Hadir', 'Telat', 'Izin', 'Sakit', 'Alpha']
                                .map((st) => `<button class="btn btn-sm ${r?.status === st ? 'btn-primary' : ''}" data-action="quick-student-att" data-id="${esc(s.id)}" data-status="${st}">${st}</button>`)
                                .join('')}
                            </div>
                          </td>
                        </tr>`;
                    }).join('')
                  : `<tr><td colspan="5" style="text-align:center;color:var(--muted);">Tidak ada data santri sesuai filter.</td></tr>`
              }
            </tbody>
          </table>
        </div>

        <h4 style="margin:6px 0 8px;">Rekapan Absensi & Waktu Scan Santri (Fase ${esc(phase.toUpperCase())})</h4>
        <div class="table-wrap">
          <table>
            <thead><tr><th>Nama Santri</th><th>Kelas</th><th>H</th><th>T</th><th>I/S/A</th><th>Scan Terakhir</th><th>Rata-rata</th><th>Total Telat</th></tr></thead>
            <tbody>
              ${recaps.slice(0, 120).map((rc) => `
                <tr>
                  <td><strong>${esc(rc.student.name)}</strong></td>
                  <td>${esc(rc.student.classId)}</td>
                  <td style="color:var(--success);font-weight:800;">${rc.hadir}</td>
                  <td style="color:var(--warning);font-weight:800;">${rc.telat}</td>
                  <td>${rc.izin}/${rc.sakit}/${rc.alpha}</td>
                  <td>${esc(rc.latestScanTime)}</td>
                  <td>${esc(rc.averageScanTime)}</td>
                  <td>${rc.totalLateMinutes > 0 ? `<span class="badge badge-warning">${rc.totalLateMinutes} mnt</span>` : '0 mnt'}</td>
                </tr>`).join('')}
            </tbody>
          </table>
        </div>
      </div>
    `;
  }

  function renderOfficerAttendance(state) {
    const policy = state.timePolicy;
    const isAdmin = state.session?.role === 'Admin';
    const sessionDate = state.ui.sessionDate || Api.formatDateIso();
    const phase = state.ui.phase || 'utama';
    const officers = state.db.petugasUjianData || [];
    const records = state.db.absensiPetugasData || [];
    const recaps = Api.computeOfficerRecaps(officers, records, policy.officerLateCutoff);

    return `
      <div class="card card-accent">
        <div class="card-header">
          <div>
            <h3 class="card-title">🪪 Absensi QR Petugas Ujian</h3>
            <div class="card-sub">Sheet <strong>Absensi_Petugas</strong> • Batas Telat Petugas: <strong>${esc(policy.officerLateCutoff)}</strong></div>
          </div>
          <div class="row no-print">
            <button class="btn btn-primary" data-action="open-officer-scanner">📷 Scan QR Petugas</button>
            ${isAdmin ? `<button class="btn btn-warning" data-action="open-cutoff-modal">⏱️ Atur Batas Telat</button>` : ''}
            <button class="btn" data-action="copy-wa-officer-recap">📋 Salin WA</button>
            <button class="btn" data-action="print-page">🖨️ PDF</button>
          </div>
        </div>
        <div class="row no-print" style="margin-bottom:12px;">
          <input type="date" class="input" style="max-width:170px;" value="${esc(sessionDate)}" data-change="set-session-date" />
          <select class="input" style="max-width:140px;" data-change="set-phase">
            <option value="pra" ${phase === 'pra' ? 'selected' : ''}>Fase: Pra</option>
            <option value="utama" ${phase === 'utama' ? 'selected' : ''}>Fase: Utama</option>
            <option value="remidi" ${phase === 'remidi' ? 'selected' : ''}>Fase: Remidi</option>
          </select>
        </div>
        <div class="table-wrap" style="margin-bottom:16px;">
          <table>
            <thead><tr><th>Petugas</th><th>Peran / Regu</th><th>H</th><th>T</th><th>B/I/A</th><th>Scan Terakhir</th><th>Rata-rata</th><th>Total Telat</th></tr></thead>
            <tbody>
              ${
                recaps.length
                  ? recaps.map((r) => `
                    <tr>
                      <td><strong>${esc(r.officerName)}</strong></td>
                      <td>${esc(r.dutyRole)} • ${esc(r.classOrRegu)}</td>
                      <td style="color:var(--success);font-weight:800;">${r.hadir}</td>
                      <td style="color:var(--warning);font-weight:800;">${r.telat}</td>
                      <td>${r.badal}/${r.izin}/${r.alpha}</td>
                      <td>${esc(r.latestScanTime)}</td>
                      <td>${esc(r.averageScanTime)}</td>
                      <td>${r.totalLateMinutes > 0 ? `<span class="badge badge-warning">${r.totalLateMinutes} mnt</span>` : '0 mnt'}</td>
                    </tr>`).join('')
                  : `<tr><td colspan="8" style="text-align:center;color:var(--muted);">Belum ada data absensi petugas.</td></tr>`
              }
            </tbody>
          </table>
        </div>
        <h4 style="margin:6px 0 8px;">Riwayat Absensi Petugas Terbaru</h4>
        <div class="table-wrap">
          <table>
            <thead><tr><th>Tanggal</th><th>Nama Petugas</th><th>Status</th><th>Jam Scan & Catatan</th><th>Dicatat Oleh</th></tr></thead>
            <tbody>
              ${
                records.length
                  ? records.slice().sort((a, b) => (b.recordedAt || 0) - (a.recordedAt || 0)).slice(0, 40).map((r) => `
                    <tr>
                      <td>${esc(r.sessionDate)} (${esc(r.dayName)})</td>
                      <td><strong>${esc(r.officerName)}</strong><div style="font-size:11px;color:var(--muted);">${esc(r.dutyRole)} • ${esc(r.classOrRegu)}</div></td>
                      <td><span class="badge ${r.status === 'Hadir' ? 'badge-success' : r.status === 'Telat' ? 'badge-warning' : 'badge-info'}">${esc(r.status)}</span></td>
                      <td>${esc(Api.extractScanTimeFromOfficerRecord(r) || '-')} • ${esc(r.notes || '')}</td>
                      <td>${esc(r.recordedBy || '-')}</td>
                    </tr>`).join('')
                  : `<tr><td colspan="5" style="text-align:center;color:var(--muted);">Belum ada riwayat absensi.</td></tr>`
              }
            </tbody>
          </table>
        </div>
      </div>
    `;
  }

  function renderJadwal(state) {
    const filter = state.ui.jadwalFilter || 'ALL';
    const all = state.db.jadwalUjianData || [];
    const list = filter === 'ALL' ? all : all.filter((j) => String(j.phase).toLowerCase() === filter);
    const canEdit = ['Admin', 'Panitia'].includes(state.session?.role);
    return `
      <div class="card card-accent col" style="gap:10px;">
        <div class="row-between">
          <div><h3 class="card-title">📅 Jadwal Ujian (${list.length})</h3><div class="card-sub">Sinkron dengan sheet Jadwal_Ujian</div></div>
          <div class="row no-print">
            ${canEdit ? `<button class="btn btn-primary" data-action="open-jadwal-modal">+ Tambah Jadwal</button>` : ''}
            <button class="btn" data-action="print-page">🖨️ Cetak</button>
          </div>
        </div>
        <div class="row no-print">
          ${[['ALL', 'Semua'], ['pra', 'Pra'], ['utama', 'Utama'], ['remidi', 'Remidi']]
            .map(([k, lbl]) => `<button class="chip ${filter === k ? 'active' : ''}" data-action="set-jadwal-filter" data-value="${k}">${lbl}</button>`)
            .join('')}
        </div>
        <div class="table-wrap">
          <table>
            <thead><tr><th>Judul & Fase</th><th>Hari / Tanggal</th><th>Waktu</th><th>Tempat & Sasaran</th>${canEdit ? '<th class="no-print">Aksi</th>' : ''}</tr></thead>
            <tbody>
              ${
                list.length
                  ? list.map((j) => `
                    <tr>
                      <td><strong>${esc(j.title)}</strong><div><span class="badge badge-info">${esc(j.phase)}</span> <span class="badge badge-success">${esc(j.examType)}</span></div></td>
                      <td>${esc(j.dayName)}, ${esc(j.dateText)}</td>
                      <td>${esc(j.startTime)} - ${esc(j.endTime)}</td>
                      <td>${esc(j.location)}<div style="font-size:11px;color:var(--muted);">${esc(j.targetGroup)} ${j.notes ? '• ' + esc(j.notes) : ''}</div></td>
                      ${canEdit ? `<td class="no-print"><div class="row"><button class="btn btn-sm" data-action="edit-jadwal" data-id="${esc(j.id)}">Edit</button><button class="btn btn-sm btn-danger" data-action="delete-jadwal" data-id="${esc(j.id)}">Hapus</button></div></td>` : ''}
                    </tr>`).join('')
                  : `<tr><td colspan="5" style="text-align:center;color:var(--muted);">Belum ada jadwal ujian.</td></tr>`
              }
            </tbody>
          </table>
        </div>
      </div>
    `;
  }

  function renderPetugas(state) {
    const roleF = state.ui.petugasRoleFilter || 'ALL';
    const all = state.db.petugasUjianData || [];
    const list = roleF === 'ALL' ? all : all.filter((p) => String(p.dutyRole).toLowerCase() === roleF.toLowerCase());
    const canEdit = ['Admin', 'Panitia'].includes(state.session?.role);
    return `
      <div class="card card-accent col" style="gap:10px;">
        <div class="row-between">
          <div><h3 class="card-title">🧑‍🏫 Daftar Petugas Ujian (${list.length})</h3><div class="card-sub">Kartu QR Petugas kompatibel 100% antara APK & PWA</div></div>
          <div class="row no-print">
            ${canEdit ? `<button class="btn btn-primary" data-action="open-petugas-modal">+ Tambah Petugas</button>` : ''}
            <button class="btn" data-action="open-officer-qr-sheet">🪪 Cetak Kartu QR</button>
          </div>
        </div>
        <div class="row no-print">
          ${['ALL', 'Penyimak', 'Korektor', 'Badal']
            .map((r) => `<button class="chip ${roleF === r ? 'active' : ''}" data-action="set-petugas-role" data-value="${r}">${r === 'ALL' ? 'Semua Peran' : r}</button>`)
            .join('')}
        </div>
        <div class="table-wrap">
          <table>
            <thead><tr><th>Nama Petugas</th><th>Peran & Fase</th><th>Kelas / Regu</th><th>Jadwal & Tempat</th><th class="no-print">Aksi</th></tr></thead>
            <tbody>
              ${
                list.length
                  ? list.map((p) => `
                    <tr>
                      <td><strong>${esc(p.officerName)}</strong><div style="font-size:11px;color:var(--muted);">${esc(p.gender)}${p.replacingOfficer ? ` • Gantikan: ${esc(p.replacingOfficer)}` : ''}</div></td>
                      <td><span class="badge badge-info">${esc(p.dutyRole)}</span> <span class="badge badge-success">${esc(p.phase)}</span></td>
                      <td>${esc(p.classOrRegu || '-')}</td>
                      <td>${esc(p.dayName)} ${esc(p.dateText)} • ${esc(p.timeRange)}<div style="font-size:11px;color:var(--muted);">${esc(p.location)}</div></td>
                      <td class="no-print">
                        <div class="row">
                          <button class="btn btn-sm" data-action="show-officer-qr" data-id="${esc(p.id)}">QR</button>
                          ${canEdit ? `<button class="btn btn-sm" data-action="edit-petugas" data-id="${esc(p.id)}">Edit</button><button class="btn btn-sm btn-danger" data-action="delete-petugas" data-id="${esc(p.id)}">Hapus</button>` : ''}
                        </div>
                      </td>
                    </tr>`).join('')
                  : `<tr><td colspan="5" style="text-align:center;color:var(--muted);">Belum ada petugas terdaftar.</td></tr>`
              }
            </tbody>
          </table>
        </div>
      </div>
    `;
  }

  function renderJuknis(state) {
    const cat = state.ui.juknisCat || 'Semua';
    const all = state.db.juknisData || [];
    const list = cat === 'Semua' ? all : all.filter((d) => String(d.category).toLowerCase() === cat.toLowerCase());
    const canEdit = ['Admin', 'Panitia'].includes(state.session?.role);
    return `
      <div class="card card-accent col" style="gap:10px;">
        <div class="row-between">
          <div><h3 class="card-title">📄 Dokumen Juknis & Teknis PDF (${list.length})</h3><div class="card-sub">Tersimpan di Google Drive folder PUMPAKTAB_Uploads</div></div>
          ${canEdit ? `<button class="btn btn-primary no-print" data-action="open-juknis-modal">+ Upload Juknis PDF</button>` : ''}
        </div>
        <div class="row no-print">
          ${['Semua', 'Juknis Ujian', 'Petunjuk Teknis', 'Tata Tertib', 'Panduan Penilaian']
            .map((c) => `<button class="chip ${cat === c ? 'active' : ''}" data-action="set-juknis-cat" data-value="${esc(c)}">${esc(c)}</button>`)
            .join('')}
        </div>
        <div class="grid-2">
          ${
            list.length
              ? list.map((d) => `
                <div class="stat-tile col">
                  <div class="row-between">
                    <strong>📄 ${esc(d.title)}</strong>
                    <span class="badge badge-info">${esc(d.category)} • ${esc(d.phase)}</span>
                  </div>
                  <div style="font-size:12px;color:var(--muted);">${esc(d.description || d.fileName)}</div>
                  <div class="row-between" style="margin-top:6px;">
                    <span style="font-size:11px;color:var(--muted);">Oleh ${esc(d.uploadedBy || 'Panitia')}</span>
                    <div class="row">
                      ${d.driveUrl ? `<a class="btn btn-sm btn-primary" href="${esc(d.driveUrl)}" target="_blank" rel="noopener noreferrer">Buka / Unduh</a>` : ''}
                      ${canEdit ? `<button class="btn btn-sm btn-danger" data-action="delete-juknis" data-id="${esc(d.id)}">Hapus</button>` : ''}
                    </div>
                  </div>
                </div>`).join('')
              : `<div style="color:var(--muted);font-size:13px;">Belum ada dokumen juknis pada kategori ini.</div>`
          }
        </div>
      </div>
    `;
  }

  function renderBatasan(state) {
    const mode = state.ui.batasanMode || 'muhafadzoh';
    const canManage = ['Admin', 'Panitia'].includes(state.session?.role);
    const muhEntries = Object.keys(state.muhafadzohLimits).sort();
    const tafEntries = Object.keys(state.taftisyCurriculum).sort();

    return `
      <div class="card card-accent col" style="gap:10px;">
        <div>
          <h3 class="card-title">📖 Pengaturan Batasan Ujian</h3>
          <div class="card-sub">Sinkron ke Settings (customMuhafadzohLimits & customTaftisyCurriculum) bersama APK</div>
        </div>
        <div class="row">
          <button class="chip ${mode === 'muhafadzoh' ? 'active' : ''}" style="flex:1;justify-content:center;" data-action="set-batasan-mode" data-value="muhafadzoh">Batasan Muhafadzoh</button>
          <button class="chip ${mode === 'taftisy' ? 'active' : ''}" style="flex:1;justify-content:center;" data-action="set-batasan-mode" data-value="taftisy">Batasan Taftisy</button>
        </div>
        ${
          canManage
            ? `<div class="row no-print">
                <button class="btn btn-primary" style="flex:1.4;" data-action="${mode === 'muhafadzoh' ? 'open-muh-limit-modal' : 'open-taf-limit-modal'}">+ ${mode === 'muhafadzoh' ? 'Tambah Tingkatan' : 'Tambah Angkatan'}</button>
                <button class="btn" style="flex:1;" data-action="${mode === 'muhafadzoh' ? 'reset-muh-limits' : 'reset-taf-limits'}">↺ Reset Default</button>
              </div>`
            : ''
        }
      </div>

      ${
        mode === 'muhafadzoh'
          ? muhEntries
              .map((tingkatan) => {
                const sems = Object.keys(state.muhafadzohLimits[tingkatan] || {}).sort();
                return `
                  <div class="card col" style="gap:8px;">
                    <strong style="color:var(--primary);font-size:15px;">Tingkatan ${esc(tingkatan)}</strong>
                    ${sems
                      .map((sem) => {
                        const lim = state.muhafadzohLimits[tingkatan][sem];
                        const arab = Api.isArabicLimit(lim);
                        return `
                          <div class="stat-tile col" style="gap:4px;">
                            <div class="row-between">
                              <strong>Semester ${esc(sem)} • ${esc(lim.nadhom)}</strong>
                              ${
                                canManage
                                  ? `<div class="row no-print">
                                      <button class="btn btn-sm" data-action="edit-muh-limit" data-tingkatan="${esc(tingkatan)}" data-semester="${esc(sem)}">Ubah</button>
                                      <button class="btn btn-sm btn-danger" data-action="delete-muh-limit" data-tingkatan="${esc(tingkatan)}" data-semester="${esc(sem)}">Hapus</button>
                                    </div>`
                                  : ''
                              }
                            </div>
                            <div class="${arab ? 'rtl-arabic' : ''}" style="font-size:12px;color:var(--muted);">
                              Rodi' (R): <strong>${esc(lim.r)}</strong> &nbsp;|&nbsp; Mutawasit (M): <strong>${esc(lim.m)}</strong> &nbsp;|&nbsp; Jayyid (J): <strong>${esc(lim.j)}</strong>
                            </div>
                          </div>`;
                      })
                      .join('')}
                  </div>`;
              })
              .join('')
          : tafEntries
              .map((angkatan) => {
                const books = state.taftisyCurriculum[angkatan] || [];
                return `
                  <div class="card col" style="gap:8px;">
                    <div class="row-between">
                      <div>
                        <strong style="color:var(--primary);font-size:15px;">Angkatan / Tipe ${esc(angkatan)}</strong>
                        <div style="font-size:11px;color:var(--muted);">${books.length} kitab wajib Taftisy</div>
                      </div>
                      ${
                        canManage
                          ? `<div class="row no-print">
                              <button class="btn btn-sm" data-action="edit-taf-limit" data-angkatan="${esc(angkatan)}">Ubah</button>
                              <button class="btn btn-sm btn-danger" data-action="delete-taf-limit" data-angkatan="${esc(angkatan)}">Hapus</button>
                            </div>`
                          : ''
                      }
                    </div>
                    <div class="row">
                      ${books.map((b) => `<span class="badge badge-info" style="font-size:12px;padding:5px 9px;">${esc(b)}</span>`).join('')}
                    </div>
                  </div>`;
              })
              .join('')
      }
    `;
  }

  // -----------------------------------------------------------------------
  // 2. KEUANGAN PUMPAKTAB (100% PARITY DENGAN KeuanganScreen.kt)
  // -----------------------------------------------------------------------
  function renderFinanceDonut(breakdownList, totalAmt, chartMode) {
    const r = 44;
    const circ = 2 * Math.PI * r;
    const safeTotal = Math.max(1, totalAmt);
    let accPct = 0;
    const segments = breakdownList.map((item, idx) => {
      const ratio = item.amount / safeTotal;
      const len = Math.max(3, ratio * circ - 2.5);
      const offset = -accPct * circ;
      accPct += ratio;
      return `<circle cx="59" cy="59" r="${r}" fill="none" stroke="${Api.CHART_COLORS[idx % Api.CHART_COLORS.length]}" stroke-width="16" stroke-dasharray="${len.toFixed(2)} ${circ.toFixed(2)}" stroke-dashoffset="${offset.toFixed(2)}" />`;
    });

    return `
      <div class="donut-wrap">
        <svg width="118" height="118" viewBox="0 0 118 118" style="transform:rotate(-90deg);">
          <circle cx="59" cy="59" r="${r}" fill="none" stroke="var(--surface-2)" stroke-width="16" />
          ${segments.join('')}
        </svg>
        <div class="donut-center">
          <div style="font-size:11px;color:var(--muted);">${chartMode === 'PENGELUARAN' ? 'Keluar' : 'Masuk'}</div>
          <div style="font-size:13px;font-weight:900;">${breakdownList.length} kat.</div>
        </div>
      </div>
    `;
  }

  function renderKeuangan(state) {
    const all = state.db.keuanganData || [];
    const summary = Api.computeFinanceSummary(all);
    const canManage = ['Admin', 'Panitia'].includes(state.session?.role);

    const q = (state.ui.finSearch || '').toLowerCase();
    const typeF = state.ui.finType || 'SEMUA';
    const statusF = state.ui.finStatus || 'SEMUA';
    const chartMode = state.ui.finChartMode || 'PENGELUARAN';

    const filtered = all.filter((item) => {
      if (typeF !== 'SEMUA' && String(item.type).toUpperCase() !== typeF) return false;
      if (statusF !== 'SEMUA' && String(item.status || 'Lunas').toLowerCase() !== statusF.toLowerCase()) return false;
      if (q && !`${item.title} ${item.category} ${item.personInCharge} ${item.receiptRef} ${item.notes}`.toLowerCase().includes(q)) return false;
      return true;
    });
    state._filteredFinance = { summary, filtered };

    const totalVol = Math.max(1, summary.totalIncome + summary.totalExpense);
    const incomeRatioPct = Math.round((summary.totalIncome * 100) / totalVol);
    const breakdownList = chartMode === 'PENGELUARAN' ? summary.expenseByCategory : summary.incomeByCategory;
    const chartTotal = chartMode === 'PENGELUARAN' ? summary.totalExpense : summary.totalIncome;

    return `
      <!-- Hero Cash Balance Card -->
      <div class="card card-accent col" style="gap:12px;">
        <div class="row-between">
          <div>
            <h3 class="card-title">💰 Keuangan PUMPAKTAB</h3>
            <div class="card-sub">${summary.transactionCount} transaksi tercatat</div>
          </div>
          <span class="badge ${summary.balance >= 0 ? 'badge-success' : 'badge-danger'}" style="padding:5px 10px;">
            ${summary.balance >= 0 ? 'Surplus' : 'Defisit'}
          </span>
        </div>

        <div>
          <div style="font-size:11px;font-weight:800;color:var(--primary);">SALDO KAS BERSIH (LUNAS)</div>
          <div style="font-size:28px;font-weight:900;">${Api.formatRupiah(summary.balance)}</div>
        </div>

        <div class="grid-2">
          <div class="stat-tile" style="border-color:color-mix(in srgb,var(--success) 35%,transparent);">
            <div style="font-size:11px;font-weight:700;color:var(--success);">📈 Pemasukan</div>
            <div style="font-size:17px;font-weight:900;margin-top:3px;">${Api.formatRupiah(summary.totalIncome)}</div>
          </div>
          <div class="stat-tile" style="border-color:color-mix(in srgb,var(--danger) 35%,transparent);">
            <div style="font-size:11px;font-weight:700;color:var(--danger);">📉 Pengeluaran</div>
            <div style="font-size:17px;font-weight:900;margin-top:3px;">${Api.formatRupiah(summary.totalExpense)}</div>
          </div>
        </div>

        <!-- Cashflow ratio bar -->
        <div class="progress-bar" style="height:10px;background:color-mix(in srgb,var(--danger) 55%,transparent);">
          <div class="progress-fill" style="width:${incomeRatioPct}%;background:linear-gradient(90deg,var(--success),var(--primary));"></div>
        </div>

        ${
          summary.pendingIncome > 0 || summary.pendingExpense > 0
            ? `<div class="stat-tile" style="border-color:color-mix(in srgb,var(--warning) 40%,transparent);color:var(--warning);font-size:12px;font-weight:700;">
                ⏳ Tertunda: Masuk ${Api.formatRupiah(summary.pendingIncome)} • Keluar ${Api.formatRupiah(summary.pendingExpense)}
              </div>`
            : ''
        }

        <div class="row no-print">
          ${canManage ? `<button class="btn btn-primary" data-action="open-keuangan-modal">+ Catat Transaksi</button>` : ''}
          <button class="btn" data-action="print-page">📄 Export PDF</button>
          <button class="btn" data-action="copy-wa-finance">📋 Salin WA</button>
        </div>
      </div>

      <!-- Category Breakdown Donut Card -->
      <div class="card col" style="gap:10px;">
        <div class="row-between">
          <h3 class="card-title">Distribusi Kategori</h3>
          <div class="row no-print">
            <button class="chip ${chartMode === 'PENGELUARAN' ? 'active' : ''}" data-action="set-fin-chart" data-value="PENGELUARAN">Keluar</button>
            <button class="chip ${chartMode === 'PEMASUKAN' ? 'active' : ''}" data-action="set-fin-chart" data-value="PEMASUKAN">Masuk</button>
          </div>
        </div>
        ${
          breakdownList.length
            ? `<div class="row-nowrap" style="gap:16px;">
                ${renderFinanceDonut(breakdownList, chartTotal, chartMode)}
                <div class="col" style="flex:1;gap:7px;">
                  ${breakdownList
                    .slice(0, 5)
                    .map((b, idx) => {
                      const c = Api.CHART_COLORS[idx % Api.CHART_COLORS.length];
                      return `
                        <div class="row-between" style="font-size:12px;">
                          <div class="row-nowrap"><span class="swatch-dot" style="width:9px;height:9px;background:${c};"></span><span>${esc(b.category)}</span></div>
                          <strong style="color:${c};">${b.percent}% (${Api.formatRupiah(b.amount)})</strong>
                        </div>`;
                    })
                    .join('')}
                </div>
              </div>`
            : `<div style="font-size:13px;color:var(--muted);">Belum ada transaksi berstatus Lunas untuk kategori ini.</div>`
        }
      </div>

      <!-- Search & Filter Card -->
      <div class="card col no-print" style="gap:8px;">
        <input class="input" placeholder="Cari transaksi, kategori, kwitansi, atau PJ..." value="${esc(state.ui.finSearch || '')}" data-input="fin-search" />
        <div class="row">
          ${['SEMUA', 'PEMASUKAN', 'PENGELUARAN'].map((t) => `<button class="chip ${typeF === t ? 'active' : ''}" data-action="set-fin-type" data-value="${t}">${t}</button>`).join('')}
          ${[['SEMUA', 'Semua Status'], ['Lunas', 'Lunas'], ['Tertunda', 'Tertunda']].map(([st, lbl]) => `<button class="chip ${statusF === st ? 'active' : ''}" data-action="set-fin-status" data-value="${st}">${lbl}</button>`).join('')}
        </div>
      </div>

      <!-- Transaction Cards -->
      <div class="col" style="gap:8px;">
        ${
          filtered.length
            ? filtered.map((tx) => {
                const isInc = String(tx.type).toUpperCase() === 'PEMASUKAN';
                const isPend = String(tx.status).toLowerCase() === 'tertunda';
                return `
                  <div class="card ${isInc ? 'card-success' : 'card-danger'} col" style="gap:6px;padding:13px 14px;">
                    <div class="row-between">
                      <strong style="font-size:14px;">${isInc ? '📈' : '📉'} ${esc(tx.title)}</strong>
                      <strong style="color:${isInc ? 'var(--success)' : 'var(--danger)'};font-size:15px;">${isInc ? '+' : '-'}${Api.formatRupiah(tx.amount)}</strong>
                    </div>
                    <div class="row">
                      <span class="badge badge-info">${esc(tx.category)}</span>
                      <span class="badge ${isPend ? 'badge-warning' : 'badge-success'}">${esc(tx.status || 'Lunas')}</span>
                      <span style="font-size:11px;color:var(--muted);">${esc(tx.dateText || '-')} ${tx.personInCharge ? '• PJ: ' + esc(tx.personInCharge) : ''} ${tx.receiptRef ? '• Ref: ' + esc(tx.receiptRef) : ''}</span>
                    </div>
                    ${tx.notes ? `<div style="font-size:12px;">${esc(tx.notes)}</div>` : ''}
                    ${
                      canManage
                        ? `<div class="row no-print" style="justify-content:flex-end;">
                            <button class="btn btn-sm" data-action="edit-keuangan" data-id="${esc(tx.id)}">Edit</button>
                            <button class="btn btn-sm btn-danger" data-action="delete-keuangan" data-id="${esc(tx.id)}">Hapus</button>
                          </div>`
                        : ''
                    }
                  </div>`;
              }).join('')
            : `<div class="card" style="color:var(--muted);font-size:13px;">Belum ada catatan keuangan yang cocok.</div>`
        }
      </div>
    `;
  }

  // -----------------------------------------------------------------------
  // 3. PERSURATAN (3 SUB-TABS + TTD DIGITAL SAMA DENGAN CorrespondenceScreen.kt)
  // -----------------------------------------------------------------------
  function renderSurat(state) {
    const sub = state.ui.suratSub || 'arsip';
    const letters = state.db.suratData || [];
    const reminders = state.db.pengingatSuratData || [];

    return `
      <div class="card no-print">
        <div class="row">
          <button class="chip ${sub === 'arsip' ? 'active' : ''}" data-action="set-surat-sub" data-value="arsip">🗂️ Arsip & Pengingat (${letters.length})</button>
          <button class="chip ${sub === 'template' ? 'active' : ''}" data-action="set-surat-sub" data-value="template">📑 Template Surat</button>
          <button class="chip ${sub === 'buat' ? 'active' : ''}" data-action="set-surat-sub" data-value="buat">✍️ Buat & TTD Digital</button>
        </div>
      </div>

      ${
        sub === 'arsip'
          ? `<div class="card col">
              <h3 class="card-title">Arsip Surat (${letters.length})</h3>
              ${
                letters.length
                  ? letters.map((s) => `
                    <div class="stat-tile col">
                      <div class="row-between">
                        <div>
                          <strong>${esc(s.title)}</strong>
                          <div style="font-size:11px;color:var(--muted);">${esc(s.letterNumber)} • ${esc(s.category)} • Kepada: ${esc(s.recipients)}</div>
                        </div>
                        <div class="row">
                          <span class="badge ${s.status === 'Selesai' ? 'badge-success' : 'badge-warning'}">${esc(s.status)}</span>
                          <button class="btn btn-sm no-print" data-action="print-surat" data-id="${esc(s.id)}">🖨️ Cetak</button>
                        </div>
                      </div>
                      <div style="font-size:13px;white-space:pre-wrap;line-height:1.45;">${esc(s.bodyContent)}</div>
                    </div>`).join('')
                  : `<div style="color:var(--muted);font-size:13px;">Belum ada arsip surat.</div>`
              }
            </div>
            <div class="card col">
              <h3 class="card-title">Pengingat Konfirmasi Surat (${reminders.filter((r) => !r.acknowledged).length} aktif)</h3>
              <div class="table-wrap">
                <table>
                  <thead><tr><th>Surat</th><th>Penerima</th><th>Status</th><th class="no-print">Aksi</th></tr></thead>
                  <tbody>
                    ${
                      reminders.length
                        ? reminders.map((r) => `
                          <tr>
                            <td><strong>${esc(r.letterTitle)}</strong><div style="font-size:11px;color:var(--muted);">${esc(r.letterNumber)}</div></td>
                            <td>${esc(r.recipientName)} (${esc(r.recipientRoleOrClass || '-')})</td>
                            <td><span class="badge ${r.acknowledged ? 'badge-success' : 'badge-warning'}">${r.acknowledged ? 'Dikonfirmasi' : 'Menunggu'}</span></td>
                            <td class="no-print">
                              ${r.acknowledged ? '<span style="font-size:11px;color:var(--muted);">Selesai</span>' : `<button class="btn btn-sm btn-primary" data-action="ack-reminder" data-id="${esc(r.id)}" data-letter-id="${esc(r.letterId)}">Konfirmasi</button>`}
                            </td>
                          </tr>`).join('')
                        : `<tr><td colspan="4" style="text-align:center;color:var(--muted);">Tidak ada pengingat surat.</td></tr>`
                    }
                  </tbody>
                </table>
              </div>
            </div>`
          : sub === 'template'
          ? `<div class="card col">
              <h3 class="card-title">📑 Template Surat Siap Pakai</h3>
              <div class="grid-2">
                ${[
                  { name: 'Undangan Rapat Panitia', cat: 'Undangan', num: '01/UND/PUMPAKTAB', body: "Assalamu'alaikum Wr. Wb.\n\nMengharap kehadiran Bapak/Ibu/Ustadz pada rapat koordinasi ujian PUMPAKTAB.\nHari/Tgl: ...\nWaktu: ...\nTempat: Kantor Madrasah\n\nWassalamu'alaikum Wr. Wb." },
                  { name: 'Edaran Jadwal Ujian', cat: 'Edaran', num: '02/EDR/PUMPAKTAB', body: "Assalamu'alaikum Wr. Wb.\n\nDengan ini kami sampaikan jadwal pelaksanaan Ujian Muhafadzoh & Taftisy semester ini agar dipersiapkan sebaik-baiknya.\n\nWassalamu'alaikum Wr. Wb." },
                  { name: 'Surat Tugas Penyimak/Korektor', cat: 'Tugas', num: '03/STG/PUMPAKTAB', body: "Assalamu'alaikum Wr. Wb.\n\nMenugaskan kepada Ustadz/Ustadzah untuk menjadi petugas ujian sesuai jadwal dan regu yang telah ditetapkan.\n\nWassalamu'alaikum Wr. Wb." },
                  { name: 'Pemberitahuan Peserta Remidi', cat: 'Pemberitahuan', num: '04/RMD/PUMPAKTAB', body: "Assalamu'alaikum Wr. Wb.\n\nMemberitahukan daftar santri peserta sesi Remidi Muhafadzoh & Taftisy. Mohon bimbingan wali kelas.\n\nWassalamu'alaikum Wr. Wb." },
                ]
                  .map(
                    (tpl, i) => `
                    <div class="stat-tile col">
                      <strong>${esc(tpl.name)}</strong>
                      <div style="font-size:11px;color:var(--muted);">${esc(tpl.cat)} • ${esc(tpl.num)}</div>
                      <div style="font-size:12px;color:var(--muted);white-space:pre-line;max-height:70px;overflow:hidden;">${esc(tpl.body)}</div>
                      <button class="btn btn-sm btn-primary" data-action="use-surat-template" data-index="${i}">Gunakan Template</button>
                    </div>`
                  )
                  .join('')}
              </div>
            </div>`
          : `<div class="card card-accent col">
              <h3 class="card-title">✍️ Buat Surat Resmi & Tanda Tangan Digital</h3>
              <form id="inline-surat-form" class="col" style="gap:10px;">
                <div class="grid-2">
                  <div><label class="label">Nomor Surat</label><input class="input" name="letterNumber" value="${esc(state.ui.suratDraftNum || '01/PUMPAKTAB/' + new Date().getFullYear())}" required /></div>
                  <div><label class="label">Kategori</label><select class="input" name="category"><option ${state.ui.suratDraftCat === 'Undangan' ? 'selected' : ''}>Undangan</option><option ${state.ui.suratDraftCat === 'Edaran' ? 'selected' : ''}>Edaran</option><option ${state.ui.suratDraftCat === 'Tugas' ? 'selected' : ''}>Tugas</option><option ${state.ui.suratDraftCat === 'Pemberitahuan' ? 'selected' : ''}>Pemberitahuan</option></select></div>
                </div>
                <div><label class="label">Perihal / Judul Surat</label><input class="input" name="title" value="${esc(state.ui.suratDraftTitle || '')}" placeholder="Contoh: Undangan Rapat Persiapan Ujian" required /></div>
                <div><label class="label">Penerima (pisahkan dengan koma untuk pengingat otomatis)</label><input class="input" name="recipients" placeholder="Wali Kelas 1A, Ust. Ahmad, Panitia..." required /></div>
                <div><label class="label">Isi Surat</label><textarea class="input" name="bodyContent" rows="5" required>${esc(state.ui.suratDraftBody || '')}</textarea></div>
                <div>
                  <div class="row-between" style="margin-bottom:4px;">
                    <label class="label" style="margin:0;">Tanda Tangan Digital (TTD pada cetakan surat)</label>
                    <button type="button" class="btn btn-sm" id="clear-sig-btn">Hapus TTD</button>
                  </div>
                  <canvas id="surat-sig-canvas" class="sig-canvas" width="520" height="150"></canvas>
                </div>
                <button type="submit" class="btn btn-primary">💾 Simpan Surat, Buat Pengingat & Pratinjau Cetak</button>
              </form>
            </div>`
      }
    `;
  }

  // -----------------------------------------------------------------------
  // 4. BERITA & NOTIFIKASI (2 SUB-TABS SAMA DENGAN FeedAndNotificationsScreen.kt)
  // -----------------------------------------------------------------------
  function renderFeed(state) {
    const sub = state.ui.feedSub || 'feed';
    const posts = state.db.feedData || [];
    const pendingReminders = (state.db.pengingatSuratData || []).filter((r) => !r.acknowledged);
    const me = state.session?.displayName || state.session?.role || 'Pengguna';

    const photoMap = {};
    (state.db.userProfiles || []).forEach((p) => {
      if (p.photoUrl) {
        photoMap[p.displayName] = p.photoUrl;
        photoMap[p.accountKey] = p.photoUrl;
      }
    });

    return `
      <div class="card no-print">
        <div class="row">
          <button class="chip ${sub === 'feed' ? 'active' : ''}" data-action="set-feed-sub" data-value="feed">📢 Feed Berita (${posts.length})</button>
          <button class="chip ${sub === 'notif' ? 'active' : ''}" data-action="set-feed-sub" data-value="notif">🔔 Notifikasi (${pendingReminders.length})</button>
        </div>
      </div>

      ${
        sub === 'notif'
          ? `<div class="card col">
              <div class="row-between">
                <h3 class="card-title">🔔 Pusat Notifikasi & Pengingat</h3>
                <button class="btn btn-sm" data-action="sync-now">🔄 Perbarui</button>
              </div>
              ${
                pendingReminders.length
                  ? pendingReminders.map((r) => `
                    <div class="stat-tile row-between">
                      <div>
                        <strong>✉️ Pengingat Surat: ${esc(r.letterTitle)}</strong>
                        <div style="font-size:12px;color:var(--muted);">Penerima: ${esc(r.recipientName)} • No: ${esc(r.letterNumber)}</div>
                      </div>
                      <button class="btn btn-sm btn-primary" data-action="ack-reminder" data-id="${esc(r.id)}" data-letter-id="${esc(r.letterId)}">Konfirmasi</button>
                    </div>`).join('')
                  : `<div style="color:var(--success);font-size:13px;font-weight:700;">Semua pengingat surat sudah dikonfirmasi!</div>`
              }
            </div>`
          : `<div class="card card-accent no-print">
              <h3 class="card-title" style="margin-bottom:10px;">Buat Pengumuman / Laporan Lapangan</h3>
              <form id="feed-post-form" class="col">
                <textarea class="input" name="text" placeholder="Tulis pengumuman panitia, perkembangan ujian, atau informasi penting..." required></textarea>
                <div class="row-between">
                  <input type="file" name="image" accept="image/*" style="font-size:12px;color:var(--muted);" />
                  <button type="submit" class="btn btn-primary">📢 Kirim Pengumuman</button>
                </div>
              </form>
            </div>
            ${
              posts.length
                ? posts.map((p) => {
                    const likes = Array.isArray(p.likes) ? p.likes : [];
                    const comments = Array.isArray(p.comments) ? p.comments : [];
                    const liked = likes.includes(me);
                    const color = Api.distinctColorForKey(p.authorName || p.authorRole);
                    const photo = photoMap[p.authorName];
                    return `
                      <div class="card col">
                        <div class="row-between">
                          <div class="row">
                            ${photo ? `<img src="${esc(photo)}" alt="${esc(p.authorName)}" class="avatar" />` : `<div class="avatar" style="background:${esc(color)};">${esc(Api.initialsOf(p.authorName))}</div>`}
                            <div><div style="font-weight:800;">${esc(p.authorName)}</div><div style="font-size:11px;color:var(--muted);">${esc(p.authorRole)} • ${esc(p.time)}</div></div>
                          </div>
                          <button class="btn btn-sm no-print" data-action="share-feed-wa" data-id="${esc(p.id)}">📤 Salin WA</button>
                        </div>
                        <div style="font-size:14px;white-space:pre-wrap;line-height:1.5;">${esc(p.text)}</div>
                        ${p.imageUrl ? `<img src="${esc(p.imageUrl)}" alt="Lampiran" style="width:100%;max-height:380px;object-fit:cover;border-radius:12px;border:1px solid var(--border);" loading="lazy" />` : ''}
                        <div class="row" style="padding-top:6px;border-top:1px solid var(--border);">
                          <button class="btn btn-sm ${liked ? 'btn-primary' : ''}" data-action="toggle-like" data-id="${esc(p.id)}">${liked ? '❤️' : '🤍'} ${likes.length} Suka</button>
                          <span style="font-size:12px;color:var(--muted);">💬 ${comments.length} Komentar</span>
                        </div>
                        ${
                          comments.length
                            ? `<div class="col" style="background:var(--surface-2);padding:10px;border-radius:12px;">
                                ${comments.map((c) => `<div style="font-size:12px;"><strong>${esc(c.author || c.user || 'User')}</strong>: ${esc(c.text || '')} <span style="color:var(--muted);font-size:10px;">(${esc(c.time || '')})</span></div>`).join('')}
                              </div>`
                            : ''
                        }
                        <form class="row-nowrap no-print" data-form="add-comment" data-id="${esc(p.id)}">
                          <input class="input" name="comment" placeholder="Tulis komentar..." required />
                          <button type="submit" class="btn btn-sm btn-primary">Kirim</button>
                        </form>
                      </div>`;
                  }).join('')
                : `<div class="card" style="text-align:center;color:var(--muted);">Belum ada pengumuman di Feed.</div>`
            }`
      }
    `;
  }

  // -----------------------------------------------------------------------
  // 5. PENGATURAN LENGKAP (100% PARITY DENGAN SettingsScreen.kt)
  // -----------------------------------------------------------------------
  function renderSettings(state) {
    const isAdmin = state.session?.role === 'Admin';
    const queue = Api.getOfflineQueue();
    const policy = state.timePolicy;
    const visuals = state.visuals || {};
    const activeTheme = Api.THEME_PRESETS.find((t) => t.id === state.themeId) || Api.THEME_PRESETS[0];
    const loadingText = state.db.settings?.loadingText || 'MEMUAT PUMPAKTAB...';
    const menuAccess = state.menuAccess || Api.DEFAULT_MENU_ACCESS;

    const menuLabelMap = {
      dash: 'Dashboard', nilai: 'Penilaian', data: 'Data', agenda: 'Agenda & Juknis',
      keuangan: 'Keuangan', surat: 'Surat', feed: 'Berita', set: 'Pengaturan',
    };

    const visualRow = (kind, title, sub, currentSrc) => `
      <div class="stat-tile row-between">
        <div class="row" style="flex:1;min-width:0;">
          ${currentSrc ? `<img src="${esc(currentSrc)}" alt="${esc(title)}" style="width:46px;height:46px;border-radius:12px;object-fit:cover;border:1px solid var(--border);" />` : `<div style="width:46px;height:46px;border-radius:12px;background:var(--bg);display:flex;align-items:center;justify-content:center;border:1px solid var(--border);">🖼️</div>`}
          <div style="min-width:0;">
            <strong style="font-size:13px;">${esc(title)}</strong>
            <div style="font-size:11px;color:var(--muted);">${esc(sub)}</div>
          </div>
        </div>
        <div class="row">
          ${currentSrc ? `<button class="btn btn-sm btn-danger" data-action="reset-visual" data-kind="${kind}">Reset</button>` : ''}
          <label class="btn btn-sm btn-primary" style="cursor:pointer;">
            Ubah
            <input type="file" accept="image/*" style="display:none;" data-visual-upload="${kind}" />
          </label>
        </div>
      </div>
    `;

    return `
      <!-- 1. Kustomisasi Logo, Profil & Background -->
      <div class="card card-gold col" style="gap:10px;">
        <div>
          <h3 class="card-title">🖼️ Kustomisasi Logo, Profil & Background</h3>
          <div class="card-sub">Ubah logo menu, kop kertas ujian PDF, nama & foto profil, serta gambar latar</div>
        </div>
        ${visualRow('appLogo', 'Logo Aplikasi', 'Logo header, menu & halaman login', visuals.appLogo || '')}
        ${visualRow('blangkoLogo', 'Logo Blangko / Kertas Ujian', 'Logo kop Blangko F4, Kartu & Surat PDF', visuals.blangkoLogo || '')}

        <div class="stat-tile col" style="gap:8px;">
          <strong style="font-size:13px;">Nama Profil User (${esc(state.session.role)})</strong>
          <form id="profile-name-form" class="row-nowrap">
            <input class="input" name="displayName" value="${esc(state.session.displayName)}" minlength="2" required />
            <button type="submit" class="btn btn-primary">Simpan</button>
          </form>
        </div>

        ${visualRow('profilePhoto', 'Foto Profil User', `Avatar profil aktif (${state.session.displayName}) — sinkron Drive`, state.session.photoUrl || visuals.profilePhoto || '')}
        ${visualRow('appBackground', 'Background Aplikasi', 'Gambar latar belakang seluruh layar', visuals.appBackground || '')}
      </div>

      <!-- 2. Multi-Theme Personalization (9 Presets: 5 Dark + 4 Light) -->
      <div class="card card-accent col" style="gap:10px;">
        <div>
          <h3 class="card-title">🎨 Tema Antarmuka (Gelap & Terang)</h3>
          <div class="card-sub">Tema aktif: <strong>${esc(activeTheme.title)}</strong></div>
        </div>
        <div style="font-size:12px;font-weight:800;color:var(--primary);">Mode Gelap</div>
        <div class="row">
          ${Api.THEME_PRESETS.filter((t) => t.isDark)
            .map(
              (t) => `<button class="swatch-chip" data-action="set-theme-preset" data-value="${t.id}" style="background:${t.bg};color:#fff;border:${t.id === state.themeId ? `2.5px solid ${t.primary}` : '1px solid rgba(255,255,255,0.22)'};">
                <span class="swatch-dot" style="background:${t.primary};"></span>${esc(t.title)}
              </button>`
            )
            .join('')}
        </div>
        <div style="font-size:12px;font-weight:800;color:var(--primary);margin-top:4px;">Mode Terang</div>
        <div class="row">
          ${Api.THEME_PRESETS.filter((t) => !t.isDark)
            .map(
              (t) => `<button class="swatch-chip" data-action="set-theme-preset" data-value="${t.id}" style="background:${t.bg};color:#0f172a;border:${t.id === state.themeId ? `2.5px solid ${t.primary}` : '1px solid rgba(15,23,42,0.18)'};">
                <span class="swatch-dot" style="background:${t.primary};"></span>${esc(t.title)}
              </button>`
            )
            .join('')}
        </div>
      </div>

      <!-- 3. Database Google Sheet & Offline Sync -->
      <div class="card col" style="gap:10px;">
        <h3 class="card-title">☁️ Database Google Sheet & Offline Sync</h3>
        <div style="font-size:12px;color:var(--primary);font-weight:700;">Sheet ID: ${esc(Api.PUMPAKTAB_SHEET_ID)}</div>
        <div style="font-size:13px;">Status Jaringan: <strong>${navigator.onLine ? 'Online (Sinkronisasi Otomatis Aktif)' : 'Offline (Antrean Lokal Aktif)'}</strong></div>
        <div style="font-size:12px;color:var(--muted);">Sinkronisasi Terakhir: ${esc(state.lastSyncText)} • Antrean Offline: <strong>${queue.length} aksi</strong></div>
        <form id="api-url-form" class="col" style="gap:8px;">
          <label class="label">URL Web App Google Apps Script (/exec)</label>
          <input class="input" name="apiUrl" value="${esc(Api.getApiUrl())}" required />
          <div class="row">
            <button type="submit" class="btn btn-primary">Simpan URL & Sinkronkan</button>
            <button type="button" class="btn" data-action="sync-now">🔄 Sinkronkan Sekarang</button>
            <button type="button" class="btn" data-action="flush-queue">☁️ Kirim Antrean (${queue.length})</button>
          </div>
        </form>
      </div>

      <!-- 3b. Autentikasi Biometrik (Sidik Jari / Face ID / Windows Hello) -->
      ${(() => {
        const bio = Api.getBiometricState();
        const isMine = bio && bio.accountKey === state.session?.accountKey;
        return `
        <div class="card card-accent col" style="gap:10px;">
          <div>
            <h3 class="card-title">🔐 Autentikasi Biometrik (Sidik Jari / Face ID)</h3>
            <div class="card-sub">Masuk cepat tanpa mengetik kata sandi menggunakan sensor biometrik perangkat (WebAuthn)</div>
          </div>
          <div style="font-size:13px;">
            Status Perangkat: <strong>${state.biometricSupported ? 'Didukung (Sensor Biometrik Tersedia)' : 'Tidak tersedia / butuh HTTPS'}</strong>
          </div>
          ${
            bio
              ? `<div style="font-size:12px;color:var(--success);font-weight:700;">Aktif untuk akun: ${esc(bio.displayName)} (${esc(bio.role)})</div>`
              : `<div style="font-size:12px;color:var(--muted);">Belum diaktifkan di perangkat ini.</div>`
          }
          <div class="row">
            ${
              state.biometricSupported
                ? `<button type="button" class="btn btn-primary" data-action="enable-biometric">${isMine ? '🔄 Daftarkan Ulang Biometrik' : '🔐 Aktifkan Login Biometrik'}</button>`
                : ''
            }
            ${
              bio
                ? `<button type="button" class="btn btn-danger" data-action="disable-biometric">Nonaktifkan Biometrik</button>`
                : ''
            }
          </div>
        </div>`;
      })()}

      <!-- 4. Teks Loading Overlay -->
      <div class="card col" style="gap:8px;">
        <h3 class="card-title">⏳ Teks Loading Overlay</h3>
        <form id="loading-text-form" class="row-nowrap">
          <input class="input" name="loadingText" value="${esc(loadingText)}" required />
          <button type="submit" class="btn btn-primary">Simpan</button>
        </form>
      </div>

      ${
        isAdmin
          ? `<!-- 5. Batas Waktu Telat Absensi QR -->
             <div class="card card-warning col" style="gap:10px;">
               <div>
                 <h3 class="card-title">⏱️ Batas Waktu Telat Absensi QR (Khusus Admin)</h3>
                 <div class="card-sub">Sinkron ke Settings sehingga berlaku di APK & PWA</div>
               </div>
               <form id="cutoff-settings-form" class="grid-3">
                 <div><label class="label">Batas Telat Santri (HH:mm)</label><input type="time" class="input" name="studentLateCutoff" value="${esc(policy.studentLateCutoff)}" required /></div>
                 <div><label class="label">Batas Telat Petugas (HH:mm)</label><input type="time" class="input" name="officerLateCutoff" value="${esc(policy.officerLateCutoff)}" required /></div>
                 <div style="display:flex;align-items:flex-end;"><button type="submit" class="btn btn-primary" style="width:100%;">💾 Simpan Batas Telat</button></div>
               </form>
             </div>

             <!-- 6. Kelola Akses Menu (Role) -->
             <div class="card col" style="gap:10px;">
               <div>
                 <h3 class="card-title">🛡️ Kelola Akses Menu (Role)</h3>
                 <div class="card-sub">Ketuk chip untuk mengaktifkan/menonaktifkan menu per role (sinkron ke Sheets)</div>
               </div>
               ${Api.ROLES.map((r) => {
                 const activeMenus = menuAccess[r] || [];
                 return `
                   <div class="col" style="gap:5px;padding:6px 0;border-bottom:1px solid var(--border);">
                     <strong style="font-size:13px;color:var(--primary);">${esc(r)}</strong>
                     <div class="row">
                       ${Api.MENU_IDS.map((m) => `<button class="chip ${activeMenus.includes(m) ? 'active' : ''}" data-action="toggle-menu-access" data-role="${esc(r)}" data-menu="${m}">${esc(menuLabelMap[m] || m)}</button>`).join('')}
                     </div>
                   </div>`;
               }).join('')}
             </div>

             <!-- 7. Reset Password Role -->
             <div class="card card-danger col" style="gap:10px;">
               <h3 class="card-title" style="color:var(--danger);">🔑 Reset Password Role</h3>
               <form id="reset-pwd-form" class="grid-3">
                 <div>
                   <label class="label">Pilih Role Target</label>
                   <select class="input" name="targetRole">${Api.ROLES.map((r) => `<option value="${esc(r)}">${esc(r)}</option>`).join('')}</select>
                 </div>
                 <div>
                   <label class="label">Password Baru</label>
                   <input class="input" name="newPassword" placeholder="Masukkan password baru..." required />
                 </div>
                 <div style="display:flex;align-items:flex-end;">
                   <button type="submit" class="btn btn-danger" style="width:100%;">Perbarui Password Role</button>
                 </div>
               </form>
             </div>`
          : ''
      }

      <!-- 8. Instalasi PWA & Akun -->
      <div class="card col" style="gap:10px;">
        <h3 class="card-title">📲 Aplikasi PWA & Sesi Akun</h3>
        <div class="row">
          ${state.installPromptEvent ? `<button class="btn btn-primary" data-action="install-pwa">📲 Install PUMPAKTAB ke Layar Utama</button>` : `<span class="badge badge-info">Gunakan menu browser → Tambah ke Layar Utama untuk install</span>`}
          <button class="btn btn-danger" data-action="logout">🚪 Keluar Akun</button>
        </div>
      </div>
    `;
  }

  return {
    renderAgenda,
    renderKeuangan,
    renderSurat,
    renderFeed,
    renderSettings,
  };
})();
