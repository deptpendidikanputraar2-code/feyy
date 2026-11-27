// =========================================================================
// PUMPAKTAB PWA - CORE VIEWS (DASHBOARD, PENILAIAN, DATA PEROLEHAN SANTRI)
// 100% sesuai fitur DashboardScreen.kt, PenilaianScreen.kt, DataSantriScreen.kt
// =========================================================================

window.PumpaktabCoreViews = (function () {
  const Api = window.PumpaktabApi;
  const { esc } = Api;

  function renderSvgDonut(rate) {
    const r = 46;
    const c = 2 * Math.PI * r;
    const pct = Math.max(0, Math.min(100, Number(rate || 0)));
    const dashOffset = c - (pct / 100) * c;
    return `
      <div class="donut-wrap">
        <svg width="118" height="118" viewBox="0 0 118 118" style="transform:rotate(-90deg);">
          <circle cx="59" cy="59" r="${r}" fill="none" stroke="var(--surface-2)" stroke-width="12" />
          <circle cx="59" cy="59" r="${r}" fill="none" stroke="var(--primary)" stroke-width="12"
            stroke-linecap="round" stroke-dasharray="${c.toFixed(2)}" stroke-dashoffset="${dashOffset.toFixed(2)}" />
        </svg>
        <div class="donut-center">
          <div style="font-size:24px;font-weight:900;">${pct}%</div>
          <div style="font-size:11px;font-weight:700;color:var(--primary);">Sukses</div>
        </div>
      </div>
    `;
  }

  function renderBreakdownBar(label, count, pct, colorVar) {
    return `
      <div class="col" style="gap:3px;">
        <div class="row-between" style="font-size:12px;font-weight:700;">
          <span style="color:${colorVar};">${esc(label)} (${count})</span>
          <span style="color:var(--muted);">${pct}%</span>
        </div>
        <div class="progress-bar">
          <div class="progress-fill" style="width:${Math.max(0, Math.min(100, pct))}%;background:${colorVar};"></div>
        </div>
      </div>
    `;
  }

  // -----------------------------------------------------------------------
  // 1. DASHBOARD ANALITIK PERFORMA (100% PARITY DENGAN DashboardScreen.kt)
  // -----------------------------------------------------------------------
  function renderDashboard(state) {
    const students = state.db.students || [];
    const examKindKey = state.ui.dashExam || 'utama_muhafadzoh';
    const remidiFilter = state.ui.dashRemidiFilter || 'selected';
    const gender = state.ui.dashGender || 'Semua (Pa/Pi)';
    const semester = state.ui.dashSemester || '1';
    const genderStudents = students.filter((s) =>
      gender === 'Putra' ? String(s.gender).toLowerCase() === 'putra'
      : gender === 'Putri' ? String(s.gender).toLowerCase() === 'putri'
      : true
    );
    const availableClasses = ['Semua Kelas', ...[...new Set(genderStudents.map((s) => s.classId).filter(Boolean))].sort()];
    const selectedClass = availableClasses.includes(state.ui.dashClass) ? state.ui.dashClass : 'Semua Kelas';

    const analytics = Api.computeDashboardAnalytics(
      students,
      state.db.examData,
      examKindKey,
      gender,
      selectedClass,
      remidiFilter,
      state.taftisyCurriculum
    );
    state._lastAnalytics = analytics;
    const isMuh = analytics.examKind.isMuhafadzoh;
    const rem = analytics.remidiEvaluation;

    return `
      <!-- 1. Filter & Success Rate Ring -->
      <div class="card card-accent col" style="gap:12px;">
        <div class="row-between">
          <div>
            <h3 class="card-title">📊 Dasbor Analitik Performa</h3>
            <div class="card-sub">${analytics.totalStudents} Santri • Semester ${esc(semester)} • ${esc(analytics.examKind.label)}</div>
          </div>
          <div class="row no-print">
            <button class="btn btn-sm" data-action="open-achievement-qr" title="Scan QR Deteksi Perolehan Santri">📷 QR Santri</button>
            <button class="btn btn-sm btn-primary" data-action="go-tab" data-value="agenda">📷 Scan Absen</button>
            <button class="btn btn-sm" data-action="print-page">🖨️ Cetak</button>
          </div>
        </div>

        <div class="h-scroll no-print">
          ${Api.EXAM_KINDS.map(
            (k) => `<button class="chip ${examKindKey === k.key ? 'active' : ''}" data-action="set-dash-exam" data-value="${k.key}">${esc(k.label)}</button>`
          ).join('')}
        </div>

        <div class="no-print col" style="gap:6px;">
          <div style="font-size:11px;font-weight:800;color:var(--primary);">Filter Sesi & Remidi</div>
          <div class="row">
            ${Api.REMIDI_FILTERS.map(
              (rf) => `<button class="chip ${remidiFilter === rf.key ? 'active' : ''}" style="flex:1;justify-content:center;" data-action="set-dash-remidi" data-value="${rf.key}">${esc(rf.label)}</button>`
            ).join('')}
          </div>
        </div>

        <div class="row no-print">
          ${['Semua (Pa/Pi)', 'Putra', 'Putri']
            .map(
              (g) => `<button class="chip ${gender === g ? 'active' : ''}" style="flex:1;justify-content:center;" data-action="set-dash-gender" data-value="${esc(g)}">${g.startsWith('Semua') ? 'Pa/Pi' : g}</button>`
            )
            .join('')}
          <button class="chip active" data-action="toggle-dash-semester">Smt ${esc(semester)}</button>
          <select class="input" style="max-width:200px;" data-change="set-dash-class">
            ${availableClasses.map((c) => `<option value="${esc(c)}" ${selectedClass === c ? 'selected' : ''}>${esc(c)}</option>`).join('')}
          </select>
        </div>

        <div class="row-nowrap" style="gap:18px;margin-top:6px;">
          ${renderSvgDonut(analytics.successRate)}
          <div class="col" style="flex:1;gap:8px;">
            ${
              isMuh
                ? renderBreakdownBar('Jayyid (J)', analytics.jayyid, analytics.pct(analytics.jayyid), 'var(--success)') +
                  renderBreakdownBar('Mutawasit (M)', analytics.mutawasit, analytics.pct(analytics.mutawasit), 'var(--primary)') +
                  renderBreakdownBar("Rodi' (R)", analytics.rodi, analytics.pct(analytics.rodi), 'var(--secondary)') +
                  renderBreakdownBar('Ghoib (G)', analytics.ghoib, analytics.pct(analytics.ghoib), 'var(--danger)')
                : renderBreakdownBar('Tam', analytics.tam, analytics.pct(analytics.tam), 'var(--success)') +
                  renderBreakdownBar('Naqish', analytics.naqish, analytics.pct(analytics.naqish), 'var(--warning)') +
                  renderBreakdownBar('Ghoib', analytics.ghoib, analytics.pct(analytics.ghoib), 'var(--danger)')
            }
          </div>
        </div>
      </div>

      <!-- 1b. Evaluasi Utama & Remidi -->
      ${
        analytics.examKind.phase !== 'pra'
          ? `<div class="card card-warning col" style="gap:10px;">
              <div class="row-between">
                <div>
                  <h3 class="card-title">Evaluasi ${isMuh ? 'Muhafadzoh Utama' : 'Taftisy Utama'} & Remidi</h3>
                  <div class="card-sub">Filter: ${esc(Api.REMIDI_FILTERS.find((x) => x.key === remidiFilter)?.label || '')} • Peserta remidi: santri Rodi' (R), Naqish & Ghoib</div>
                </div>
                <span class="badge badge-success" style="font-size:12px;padding:6px 10px;">Akhir ${rem.finalSuccessRate}%</span>
              </div>
              <div class="grid-4">
                <div class="stat-tile" style="text-align:center;border-color:color-mix(in srgb,var(--primary) 40%,transparent);">
                  <div class="stat-value" style="color:var(--primary);">${rem.passedUtamaCount}</div>
                  <div class="stat-label" style="color:var(--primary);">Tuntas Utama</div>
                </div>
                <div class="stat-tile" style="text-align:center;border-color:color-mix(in srgb,var(--warning) 40%,transparent);">
                  <div class="stat-value" style="color:var(--warning);">${rem.needRemidiCount}</div>
                  <div class="stat-label" style="color:var(--warning);">Peserta Remidi</div>
                </div>
                <div class="stat-tile" style="text-align:center;border-color:color-mix(in srgb,var(--success) 40%,transparent);">
                  <div class="stat-value" style="color:var(--success);">${rem.passedViaRemidiCount}</div>
                  <div class="stat-label" style="color:var(--success);">Lulus Remidi</div>
                </div>
                <div class="stat-tile" style="text-align:center;border-color:color-mix(in srgb,var(--danger) 40%,transparent);">
                  <div class="stat-value" style="color:var(--danger);">${rem.stillFailingAfterRemidiCount}</div>
                  <div class="stat-label" style="color:var(--danger);">Belum Tuntas</div>
                </div>
              </div>
            </div>`
          : ''
      }

      <!-- 2. Rekapan Perolehan Detail Per Kelas -->
      <div class="col" style="gap:8px;">
        <div style="font-weight:800;font-size:15px;">Rekapan Perolehan Detail Per Kelas</div>
        ${
          analytics.classRecaps.length
            ? `<div class="h-scroll">
                ${analytics.classRecaps
                  .map(
                    (rc) => `
                    <div class="recap-card">
                      <div class="row-between">
                        <strong style="font-size:15px;">🏫 ${esc(rc.classId)}</strong>
                        <span class="badge badge-info">${rc.successRate}%</span>
                      </div>
                      <div style="font-size:11px;color:var(--muted);">${esc(rc.angkatan)} • ${rc.totalStudents} Santri (${esc(rc.genderLabel)})</div>
                      <div class="row-nowrap" style="gap:5px;">
                        ${
                          isMuh
                            ? `<div class="mini-stat-box" style="background:color-mix(in srgb,var(--success) 15%,transparent);color:var(--success);"><div class="v">${rc.jayyid}</div><div class="l">J</div></div>
                               <div class="mini-stat-box" style="background:color-mix(in srgb,var(--primary) 15%,transparent);color:var(--primary);"><div class="v">${rc.mutawasit}</div><div class="l">M</div></div>
                               <div class="mini-stat-box" style="background:color-mix(in srgb,var(--secondary) 15%,transparent);color:var(--secondary);"><div class="v">${rc.rodi}</div><div class="l">R</div></div>
                               <div class="mini-stat-box" style="background:color-mix(in srgb,var(--danger) 15%,transparent);color:var(--danger);"><div class="v">${rc.ghoib}</div><div class="l">G</div></div>`
                            : `<div class="mini-stat-box" style="background:color-mix(in srgb,var(--success) 15%,transparent);color:var(--success);"><div class="v">${rc.tam}</div><div class="l">Tam</div></div>
                               <div class="mini-stat-box" style="background:color-mix(in srgb,var(--warning) 15%,transparent);color:var(--warning);"><div class="v">${rc.naqish}</div><div class="l">Naq</div></div>
                               <div class="mini-stat-box" style="background:color-mix(in srgb,var(--danger) 15%,transparent);color:var(--danger);"><div class="v">${rc.ghoib}</div><div class="l">Ghb</div></div>`
                        }
                      </div>
                      <div style="font-size:11px;font-weight:700;color:var(--primary);">Rata-rata: ${rc.avgPoints.toFixed(2)} pt (${rc.totalPoints} total)</div>
                    </div>`
                  )
                  .join('')}
              </div>`
            : `<div class="card" style="color:var(--muted);font-size:13px;">Belum ada data kelas pada filter ${esc(gender)} (${esc(selectedClass)}).</div>`
        }
      </div>

      <!-- 3. Peringkat Terbaik & Terburuk -->
      <div class="card card-gold col" style="gap:12px;">
        <div>
          <h3 class="card-title">🏆 Peringkat Terbaik & Terburuk</h3>
          <div class="card-sub">Filter: ${esc(gender)} • ${esc(analytics.examKind.label)}</div>
        </div>

        <div class="col" style="gap:6px;">
          <div style="font-size:12px;font-weight:800;color:var(--primary);">Seluruh Kelas (${esc(gender)})</div>
          <div class="grid-2">
            <div class="rank-tile rank-tile-best">
              <div style="font-size:11px;font-weight:800;color:var(--success);">📈 Kelas Terbaik</div>
              <div style="font-size:16px;font-weight:900;">${analytics.overallBestClass ? `${esc(analytics.overallBestClass.classId)} (${esc(analytics.overallBestClass.bestGenderLabel)})` : '-'}</div>
              <div style="font-size:11px;color:var(--muted);">${analytics.overallBestClass ? `${analytics.overallBestClass.successRate}% • ${analytics.overallBestClass.avgPoints.toFixed(2)}pt` : '-'}</div>
            </div>
            <div class="rank-tile rank-tile-worst">
              <div style="font-size:11px;font-weight:800;color:var(--danger);">📉 Kelas Terburuk</div>
              <div style="font-size:16px;font-weight:900;">${analytics.overallWorstClass ? `${esc(analytics.overallWorstClass.classId)} (${esc(analytics.overallWorstClass.worstGenderLabel)})` : '-'}</div>
              <div style="font-size:11px;color:var(--muted);">${analytics.overallWorstClass ? `${analytics.overallWorstClass.successRate}% • ${analytics.overallWorstClass.avgPoints.toFixed(2)}pt` : '-'}</div>
            </div>
          </div>
        </div>

        <div class="col" style="gap:6px;">
          <div style="font-size:12px;font-weight:800;color:var(--primary);">Seluruh Angkatan (${esc(gender)})</div>
          <div class="grid-2">
            <div class="rank-tile rank-tile-best">
              <div style="font-size:11px;font-weight:800;color:var(--success);">📈 Angkatan Terbaik</div>
              <div style="font-size:16px;font-weight:900;">${analytics.overallBestAngkatan ? `${esc(analytics.overallBestAngkatan.angkatan)} (${esc(analytics.overallBestAngkatan.bestGenderLabel)})` : '-'}</div>
              <div style="font-size:11px;color:var(--muted);">${analytics.overallBestAngkatan ? `${analytics.overallBestAngkatan.successRate}% • ${analytics.overallBestAngkatan.avgPoints.toFixed(2)}pt` : '-'}</div>
            </div>
            <div class="rank-tile rank-tile-worst">
              <div style="font-size:11px;font-weight:800;color:var(--danger);">📉 Angkatan Terburuk</div>
              <div style="font-size:16px;font-weight:900;">${analytics.overallWorstAngkatan ? `${esc(analytics.overallWorstAngkatan.angkatan)} (${esc(analytics.overallWorstAngkatan.worstGenderLabel)})` : '-'}</div>
              <div style="font-size:11px;color:var(--muted);">${analytics.overallWorstAngkatan ? `${analytics.overallWorstAngkatan.successRate}% • ${analytics.overallWorstAngkatan.avgPoints.toFixed(2)}pt` : '-'}</div>
            </div>
          </div>
        </div>

        ${
          analytics.angkatanRankings.length
            ? `<div class="col" style="gap:6px;">
                <div style="font-size:12px;font-weight:800;color:var(--primary);">Terbaik & Terburuk Setiap Angkatan (${esc(gender)})</div>
                ${analytics.angkatanRankings
                  .map(
                    (g) => `
                    <div class="stat-tile col" style="gap:4px;">
                      <div class="row-between">
                        <strong>${esc(g.angkatan)}${g.genderLabel === 'Putra' || g.genderLabel === 'Putri' ? ` (${esc(g.genderLabel)})` : ''}</strong>
                        <span style="font-size:11px;font-weight:800;color:var(--primary);">Sukses ${g.successRate}% (${g.avgPoints.toFixed(2)}pt)</span>
                      </div>
                      <div class="grid-2" style="font-size:12px;font-weight:700;">
                        <div style="color:var(--success);">${g.bestClass ? `Terbaik: ${esc(g.bestClass.classId)} (${esc(g.bestClass.bestGenderLabel)}) • ${g.bestClass.successRate}%` : 'Terbaik: -'}</div>
                        <div style="color:var(--danger);">${g.worstClass ? `Terburuk: ${esc(g.worstClass.classId)} (${esc(g.worstClass.worstGenderLabel)}) • ${g.worstClass.successRate}%` : 'Terburuk: -'}</div>
                      </div>
                    </div>`
                  )
                  .join('')}
              </div>`
            : ''
        }
      </div>

      <!-- 4. Radar Santri Bermasalah -->
      <div class="card card-danger col" style="gap:10px;">
        <div class="row-between" style="cursor:pointer;" data-action="toggle-dash-radar">
          <div>
            <h3 class="card-title" style="color:var(--danger);">⚠️ Radar Santri Bermasalah</h3>
            <div class="card-sub">${analytics.problematic.length} santri Rodi' / Naqish / Ghoib</div>
          </div>
          <span class="btn btn-sm">${state.ui.dashRadarOpen ? '▲ Tutup' : '▼ Buka Radar'}</span>
        </div>

        ${
          state.ui.dashRadarOpen
            ? `<div class="col" style="gap:8px;padding-top:6px;">
                ${
                  analytics.problematic.length
                    ? analytics.problematic
                        .slice(0, 40)
                        .map(
                          (p) => `
                          <div class="stat-tile row-between" style="padding:9px 12px;">
                            <div>
                              <div style="font-weight:800;font-size:13px;">${esc(p.student.name)}</div>
                              <div style="font-size:11px;color:var(--muted);">Kelas ${esc(p.student.classId)} • ${esc(p.student.gender)}</div>
                            </div>
                            <span class="badge badge-danger">${esc(p.status)}</span>
                          </div>`
                        )
                        .join('') +
                      `<button class="btn btn-danger no-print" data-action="copy-radar-wa">📋 Salin Laporan ke WhatsApp</button>`
                    : `<div style="color:var(--success);font-weight:700;font-size:13px;">Semua santri pada filter ini tuntas tanpa kendala!</div>`
                }
              </div>`
            : ''
        }
      </div>
    `;
  }

  // -----------------------------------------------------------------------
  // 2. PENILAIAN UJIAN (100% PARITY DENGAN PenilaianScreen.kt)
  // -----------------------------------------------------------------------
  function computePenilaianScope(state) {
    const examKind = Api.EXAM_KINDS.find((k) => k.key === (state.ui.nilaiExam || 'utama_muhafadzoh')) || Api.EXAM_KINDS[2];
    const gender = state.ui.nilaiGender || 'Putra';
    const semester = state.ui.nilaiSemester || '1';
    const onlyNeedRemidi = state.ui.nilaiOnlyRemidi !== false;
    const useReguFilter = examKind.key === 'utama_muhafadzoh';
    const isRemidi = examKind.isRemidi;
    const isTaftisy = !examKind.isMuhafadzoh;
    const phase = examKind.phase;

    const genderStudents = (state.db.students || []).filter((s) => String(s.gender).toLowerCase() === gender.toLowerCase());
    const remidiScope = isRemidi && onlyNeedRemidi
      ? genderStudents.filter((stu) => Api.needsUtamaRemidi(stu, !isTaftisy, state.db.examData, state.taftisyCurriculum))
      : genderStudents;

    const availableClasses = ['Semua Kelas', ...[...new Set(remidiScope.map((s) => s.classId).filter(Boolean))].sort()];
    const studentLimit = gender === 'Putra' ? 12 : 15;
    const totalRegu = Math.max(1, Math.ceil(genderStudents.length / studentLimit));
    const availableRegus = Array.from({ length: totalRegu }, (_, i) => `Regu ${i + 1}`);

    const selectedRegu = availableRegus.includes(state.ui.nilaiRegu) ? state.ui.nilaiRegu : 'Regu 1';
    const selectedClass = availableClasses.includes(state.ui.nilaiClass) ? state.ui.nilaiClass : 'Semua Kelas';

    let displayStudents = [];
    if (useReguFilter) {
      const idx = Math.max(0, (parseInt(selectedRegu.replace('Regu ', ''), 10) || 1) - 1);
      const start = idx * studentLimit;
      displayStudents = genderStudents.slice(start, start + studentLimit);
    } else if (isRemidi) {
      displayStudents = selectedClass === 'Semua Kelas' ? remidiScope : remidiScope.filter((s) => s.classId === selectedClass);
    } else {
      displayStudents = selectedClass === 'Semua Kelas' ? genderStudents : genderStudents.filter((s) => s.classId === selectedClass);
    }

    return {
      examKind, gender, semester, onlyNeedRemidi, useReguFilter, isRemidi, isTaftisy, phase,
      genderStudents, remidiScope, availableClasses, availableRegus, studentLimit, selectedRegu, selectedClass, displayStudents,
    };
  }

  function renderPenilaian(state) {
    const scope = computePenilaianScope(state);
    state._penilaianScope = scope;
    const { examKind, gender, semester, onlyNeedRemidi, useReguFilter, isRemidi, isTaftisy, phase, remidiScope, availableClasses, availableRegus, studentLimit, selectedRegu, selectedClass, displayStudents } = scope;

    const examPhaseData = state.db.examData?.[phase] || { scores: {}, checks: {} };
    const uniqueTypes = [...new Set(displayStudents.map((s) => Api.getStudentTypeKey(s, state.taftisyCurriculum)))];
    const sampleType = displayStudents[0] ? Api.getStudentTypeKey(displayStudents[0], state.taftisyCurriculum) : null;
    const sampleLimit = sampleType ? state.muhafadzohLimits[sampleType]?.[semester] : null;
    const canEditLimits = ['Admin', 'Panitia'].includes(state.session?.role);

    return `
      <div class="card card-accent col" style="gap:10px;">
        <h3 class="card-title">✍️ Penilaian Ujian</h3>
        <div class="h-scroll">
          ${Api.EXAM_KINDS.map(
            (k) => `<button class="chip ${examKind.key === k.key ? 'active' : ''}" data-action="set-nilai-exam" data-value="${k.key}">${esc(k.label)}</button>`
          ).join('')}
        </div>

        <div class="row">
          ${['Putra', 'Putri']
            .map((g) => `<button class="chip ${gender === g ? 'active' : ''}" style="flex:1;justify-content:center;" data-action="set-nilai-gender" data-value="${g}">${g}</button>`)
            .join('')}
          <button class="chip active" data-action="toggle-nilai-semester">Semester ${esc(semester)}</button>
        </div>

        ${
          isRemidi
            ? `<div class="row">
                <button class="chip ${onlyNeedRemidi ? 'active' : ''}" style="flex:1;justify-content:center;" data-action="set-nilai-remidi-only" data-value="true">Peserta Remidi (${remidiScope.length})</button>
                <button class="chip ${!onlyNeedRemidi ? 'active' : ''}" style="flex:1;justify-content:center;" data-action="set-nilai-remidi-only" data-value="false">Semua Santri</button>
              </div>`
            : ''
        }

        <div>
          <label class="label">${useReguFilter ? `Pilih Regu (${studentLimit} santri/regu)` : 'Filter Kelas'}</label>
          <select class="input" data-change="${useReguFilter ? 'set-nilai-regu' : 'set-nilai-class'}">
            ${(useReguFilter ? availableRegus : availableClasses)
              .map((opt) => `<option value="${esc(opt)}" ${(useReguFilter ? selectedRegu : selectedClass) === opt ? 'selected' : ''}>${esc(opt)}</option>`)
              .join('')}
          </select>
        </div>
      </div>

      <!-- Batas Hafalan / Kurikulum Card -->
      ${
        displayStudents.length
          ? `<div class="card col" style="gap:8px;">
              <div class="row-between">
                <strong style="font-size:14px;">📖 ${isTaftisy ? `Kurikulum Kitab (${esc(uniqueTypes.join(', '))})` : `Batas Hafalan • ${esc(sampleLimit?.nadhom || 'Campuran')}`}</strong>
                ${canEditLimits ? `<button class="btn btn-sm" data-action="go-batasan">Ubah</button>` : ''}
              </div>
              ${
                isTaftisy
                  ? uniqueTypes
                      .map((t) => `<div style="font-size:12px;color:var(--muted);"><strong>Tipe ${esc(t)}:</strong> ${esc((state.taftisyCurriculum[t] || []).join(', '))}</div>`)
                      .join('')
                  : sampleLimit
                  ? `<div class="grid-3">
                      <div class="stat-tile" style="text-align:center;border-color:color-mix(in srgb,var(--secondary) 40%,transparent);">
                        <div style="font-size:11px;font-weight:700;color:var(--secondary);">Rodi' (R)</div>
                        <div class="${Api.isArabicLimit(sampleLimit) ? 'rtl-arabic' : ''}" style="font-weight:800;margin-top:2px;">${esc(sampleLimit.r)}</div>
                      </div>
                      <div class="stat-tile" style="text-align:center;border-color:color-mix(in srgb,var(--primary) 40%,transparent);">
                        <div style="font-size:11px;font-weight:700;color:var(--primary);">Mutawasit (M)</div>
                        <div class="${Api.isArabicLimit(sampleLimit) ? 'rtl-arabic' : ''}" style="font-weight:800;margin-top:2px;">${esc(sampleLimit.m)}</div>
                      </div>
                      <div class="stat-tile" style="text-align:center;border-color:color-mix(in srgb,var(--success) 40%,transparent);">
                        <div style="font-size:11px;font-weight:700;color:var(--success);">Jayyid (J)</div>
                        <div class="${Api.isArabicLimit(sampleLimit) ? 'rtl-arabic' : ''}" style="font-weight:800;margin-top:2px;">${esc(sampleLimit.j)}</div>
                      </div>
                    </div>`
                  : ''
              }
            </div>`
          : ''
      }

      <!-- Action Bar -->
      <div class="row no-print">
        <button class="btn btn-primary" style="flex:1.4;" data-action="save-nilai-bulk" ${!displayStudents.length ? 'disabled' : ''}>💾 Simpan Nilai (${displayStudents.length})</button>
        <button class="btn" style="flex:1;" data-action="export-blangko-pdf" ${!displayStudents.length ? 'disabled' : ''}>📄 Blangko PDF</button>
      </div>

      <!-- Student Cards (Tap untuk buka popup cepat seperti APK) -->
      <div class="col" style="gap:8px;">
        ${
          displayStudents.length
            ? displayStudents
                .map((student, idx) => {
                  const typeKey = Api.getStudentTypeKey(student, state.taftisyCurriculum);
                  const curr = state.taftisyCurriculum[typeKey] || [];
                  const stuScore = examPhaseData.scores?.[student.id] || { score: '', bayan: '' };
                  const stuChecks = examPhaseData.checks?.[student.id] || {};
                  const checkedCount = curr.filter((k) => stuChecks[k] === true).length;

                  let utamaSummary = '';
                  if (isRemidi) {
                    if (isTaftisy) {
                      const uC = state.db.examData?.utama?.checks?.[student.id] || {};
                      const uCnt = curr.filter((k) => uC[k] === true).length;
                      utamaSummary = !Object.keys(uC).length ? 'Utama: Ghoib' : uCnt === curr.length ? 'Utama: Tam' : `Utama: Naqish (${uCnt}/${curr.length})`;
                    } else {
                      const uSc = state.db.examData?.utama?.scores?.[student.id];
                      utamaSummary = `Utama: ${uSc?.score || '-'} (${uSc?.bayan || 'G'})`;
                    }
                  }

                  let rightHtml = '';
                  if (isTaftisy) {
                    const pred = !Object.keys(stuChecks).length ? 'Belum' : curr.length && checkedCount === curr.length ? 'Tam' : `Naqish (${checkedCount}/${curr.length})`;
                    const bCls = pred === 'Tam' ? 'badge-success' : pred.startsWith('Naqish') ? 'badge-warning' : 'badge-info';
                    rightHtml = `<span class="badge ${bCls}" style="font-size:12px;padding:6px 10px;">${esc(pred)}</span>`;
                  } else {
                    const b = String(stuScore.bayan || '').toUpperCase();
                    const bCls = b === 'J' ? 'badge-success' : b === 'M' ? 'badge-info' : b === 'R' ? 'badge-secondary' : b === 'G' ? 'badge-danger' : 'badge-info';
                    rightHtml = `
                      <div class="row-nowrap">
                        ${stuScore.score ? `<strong style="font-size:15px;">${esc(stuScore.score)}</strong>` : ''}
                        <span class="badge ${bCls}" style="font-size:12px;padding:6px 10px;">${esc(b || 'Isi Nilai')}</span>
                      </div>`;
                  }

                  return `
                    <div class="student-click-card row-between" data-action="open-grade-popup" data-index="${idx}">
                      <div>
                        <div style="font-weight:800;font-size:14px;">${idx + 1}. ${esc(student.name)}</div>
                        <div style="font-size:11px;color:var(--muted);">Kelas ${esc(student.classId)} • Tipe ${esc(typeKey)}</div>
                        ${utamaSummary ? `<div style="font-size:11px;color:var(--warning);font-weight:700;">${esc(utamaSummary)} → Sesi Remidi</div>` : ''}
                      </div>
                      ${rightHtml}
                    </div>`;
                })
                .join('')
            : `<div class="card" style="color:var(--muted);font-size:13px;">${isRemidi && onlyNeedRemidi ? "Tidak ada peserta remidi pada filter ini. Peserta remidi adalah santri berpredikat Rodi' (R), Naqish, atau Ghoib pada ujian Utama." : 'Belum ada daftar santri untuk kategori ini.'}</div>`
        }
      </div>
    `;
  }

  // -----------------------------------------------------------------------
  // 3. DATA PEROLEHAN SANTRI (100% PARITY DENGAN DataSantriScreen.kt)
  // -----------------------------------------------------------------------
  function computeDataSantriDisplay(state) {
    const phase = state.ui.dataPhase || 'utama';
    const gender = state.ui.dataGender || 'Semua (Pa/Pi)';
    const q = (state.ui.dataSearch || '').toLowerCase();
    const students = state.db.students || [];

    const genderFiltered = students.filter((s) =>
      gender === 'Putra' ? String(s.gender).toLowerCase() === 'putra'
      : gender === 'Putri' ? String(s.gender).toLowerCase() === 'putri'
      : true
    );
    const availableClasses = ['Semua Kelas', ...[...new Set(genderFiltered.map((s) => s.classId).filter(Boolean))].sort()];
    const selectedClass = availableClasses.includes(state.ui.dataClass) ? state.ui.dataClass : 'Semua Kelas';

    const list = genderFiltered
      .filter((s) => {
        if (selectedClass !== 'Semua Kelas' && s.classId !== selectedClass) return false;
        if (q && !`${s.id} ${s.name} ${s.classId}`.toLowerCase().includes(q)) return false;
        return true;
      })
      .map((s) => {
        const exam = state.db.examData;
        let sc = null;
        if (phase === 'gabungan') {
          const u = exam?.utama?.scores?.[s.id];
          const r = exam?.remidi?.scores?.[s.id];
          if (Api.isMuhafadzohPassed(u?.bayan)) sc = u;
          else if (Api.isMuhafadzohRemidiParticipant(u?.bayan) && r && (r.bayan || r.score)) sc = r;
          else sc = u;
        } else {
          sc = exam?.[phase]?.scores?.[s.id];
        }
        const bayanRaw = String(sc?.bayan || '').toUpperCase();
        const bayan = bayanRaw === 'G' ? 'Ghoib' : bayanRaw || '-';
        const hafalan = bayanRaw === 'G' ? '-' : sc?.score || '-';

        const curr = state.taftisyCurriculum[Api.getStudentTypeKey(s, state.taftisyCurriculum)] || [];
        let checks = {};
        if (phase === 'gabungan') {
          const uC = exam?.utama?.checks?.[s.id] || {};
          const rC = exam?.remidi?.checks?.[s.id] || {};
          if (Api.isTaftisyPassed(s, uC, state.taftisyCurriculum)) checks = uC;
          else if (Api.isTaftisyRemidiParticipant(s, uC, state.taftisyCurriculum) && Object.keys(rC).length) {
            checks = { ...uC };
            Object.keys(rC).forEach((k) => { if (rC[k]) checks[k] = true; });
          } else checks = uC;
        } else {
          checks = exam?.[phase]?.checks?.[s.id] || {};
        }

        const missingList = curr.filter((k) => checks[k] !== true);
        const predikat = !Object.keys(checks).length ? '-' : curr.length && !missingList.length ? 'Tam' : 'Naqish';
        return { student: s, hafalan, bayan, predikat, missing: predikat === 'Naqish' ? missingList.join(', ') : '-' };
      });

    return { phase, gender, selectedClass, availableClasses, list };
  }

  function renderDataSantri(state) {
    const dataScope = computeDataSantriDisplay(state);
    state._dataSantriScope = dataScope;
    const { phase, gender, selectedClass, availableClasses, list } = dataScope;

    return `
      <div class="card card-accent col" style="gap:10px;">
        <div class="row-between">
          <div>
            <h3 class="card-title">🎓 Data Perolehan Santri</h3>
            <div class="card-sub">${list.length} santri ditampilkan • Fase ${esc(phase === 'gabungan' ? 'AKHIR (UTAMA+REMIDI)' : phase.toUpperCase())}</div>
          </div>
          <button class="btn btn-primary no-print" data-action="open-achievement-qr">📷 Scan QR</button>
        </div>

        <input class="input no-print" placeholder="Cari nama santri atau kelas..." value="${esc(state.ui.dataSearch || '')}" data-input="data-search" />

        <div class="row no-print">
          ${[
            ['pra', 'Pra'],
            ['utama', 'Utama'],
            ['remidi', 'Remidi'],
            ['gabungan', 'Akhir'],
          ]
            .map(([k, lbl]) => `<button class="chip ${phase === k ? 'active' : ''}" style="flex:1;justify-content:center;" data-action="set-data-phase" data-value="${k}">${lbl}</button>`)
            .join('')}
        </div>

        <div class="row no-print">
          ${['Semua (Pa/Pi)', 'Putra', 'Putri']
            .map((g) => `<button class="chip ${gender === g ? 'active' : ''}" style="flex:1;justify-content:center;" data-action="set-data-gender" data-value="${esc(g)}">${g.startsWith('Semua') ? 'Pa/Pi' : g}</button>`)
            .join('')}
          <select class="input" style="max-width:200px;" data-change="set-data-class">
            ${availableClasses.map((c) => `<option value="${esc(c)}" ${selectedClass === c ? 'selected' : ''}>${esc(c)}</option>`).join('')}
          </select>
        </div>

        <div class="row no-print">
          <button class="btn btn-success" style="flex:1;" data-action="copy-data-wa" ${!list.length ? 'disabled' : ''}>📋 Salin WA</button>
          <button class="btn" style="flex:1;" data-action="export-data-pdf" ${!list.length ? 'disabled' : ''}>📄 Data PDF</button>
          <button class="btn btn-primary" style="flex:1;" data-action="open-student-qr-sheet" ${!list.length ? 'disabled' : ''}>🪪 Kartu</button>
        </div>
      </div>

      <div class="col" style="gap:8px;">
        ${
          list.length
            ? list
                .slice(0, 200)
                .map((row) => {
                  const tafColor = row.predikat === 'Tam' ? 'var(--success)' : row.predikat === 'Naqish' ? 'var(--warning)' : 'var(--muted)';
                  return `
                    <div class="student-click-card col" style="gap:6px;" data-action="open-student-achievement" data-id="${esc(row.student.id)}">
                      <div class="row-between">
                        <div>
                          <strong style="font-size:14px;">${esc(row.student.name)}</strong>
                          <div style="font-size:11px;color:var(--muted);">Kelas ${esc(row.student.classId)} • ${esc(row.student.gender)} • ID ${esc(row.student.id)}</div>
                        </div>
                        <div class="row-nowrap">
                          <span class="badge badge-info">Muh: ${esc(row.hafalan)} (${esc(row.bayan)})</span>
                          <button class="btn btn-sm no-print" data-action="show-student-qr" data-id="${esc(row.student.id)}" title="Kartu QR Santri">🪪</button>
                        </div>
                      </div>
                      <div class="row-between" style="font-size:12px;">
                        <strong style="color:${tafColor};">Taftisy: ${esc(row.predikat)}</strong>
                        ${row.predikat === 'Naqish' ? `<span style="color:var(--danger);font-size:11px;">Kurang: ${esc(row.missing)}</span>` : '<span style="color:var(--muted);font-size:11px;">Ketuk untuk detail Pra & Utama →</span>'}
                      </div>
                    </div>`;
                })
                .join('')
            : `<div class="card" style="color:var(--muted);font-size:13px;">Tidak ada data santri yang cocok dengan filter.</div>`
        }
      </div>
    `;
  }

  return {
    renderDashboard,
    renderPenilaian,
    renderDataSantri,
    computePenilaianScope,
    computeDataSantriDisplay,
  };
})();
