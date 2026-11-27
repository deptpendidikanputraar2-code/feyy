// =========================================================================
// PUMPAKTAB PWA - FULL ANALYTICS, KURIKULUM, TEMA, API & FEEDBACK ENGINE
// 100% sinkron dengan struktur Google Sheets + Apps Script & fitur APK.
// =========================================================================

const PUMPAKTAB_SHEET_ID = '1ZljusFEDbm76hAPVwp0j-_ZVLsgPudaw-3KpMz59ywY';
const PUMPAKTAB_DEFAULT_API_URL =
  'https://script.google.com/macros/s/AKfycbxIByfpG1u_uLa5ZmLmaJJpQtV7DtF2ynNFljL7F65YOHwLiEX_v2vP-Ek8jzd9sto4SQ/exec';

const STORAGE_KEYS = {
  API_URL: 'pumpaktab_pwa_api_url',
  DB_CACHE: 'pumpaktab_pwa_db_cache_v1',
  SESSION: 'pumpaktab_pwa_session_v1',
  QUEUE: 'pumpaktab_pwa_offline_queue_v1',
  THEME: 'pumpaktab_pwa_theme_preset_v2',
  VISUAL: 'pumpaktab_pwa_visual_assets_v1',
  READ_NOTIFS: 'pumpaktab_pwa_read_notifs_v1',
};

const ROLES = ['Admin', 'Penyimak', 'Korektor', 'Panitia', 'Wali Kelas'];
const MENU_IDS = ['dash', 'nilai', 'data', 'agenda', 'keuangan', 'surat', 'feed', 'set'];

const DEFAULT_MENU_ACCESS = {
  Admin: ['dash', 'nilai', 'data', 'agenda', 'keuangan', 'surat', 'feed', 'set'],
  Panitia: ['dash', 'nilai', 'data', 'agenda', 'keuangan', 'surat', 'feed', 'set'],
  Penyimak: ['dash', 'nilai', 'data', 'agenda', 'feed'],
  Korektor: ['dash', 'nilai', 'data', 'agenda', 'feed'],
  'Wali Kelas': ['dash', 'data', 'agenda', 'surat', 'feed'],
};

const THEME_PRESETS = [
  { id: 'midnight_neon', title: 'Midnight Neon', isDark: true, primary: '#38BDF8', bg: '#090F1E' },
  { id: 'madinah_emerald_dark', title: 'Madinah Emerald', isDark: true, primary: '#10B981', bg: '#061612' },
  { id: 'obsidian_gold', title: 'Obsidian Royal Gold', isDark: true, primary: '#F59E0B', bg: '#111115' },
  { id: 'crimson_velvet', title: 'Velvet Plum', isDark: true, primary: '#C084FC', bg: '#140D1F' },
  { id: 'liquid_glass', title: 'Liquid Glass', isDark: true, primary: '#38E8FF', bg: '#061523' },
  { id: 'aurora_sky_light', title: 'Aurora Sky', isDark: false, primary: '#0284C7', bg: '#F3F8FF' },
  { id: 'ivory_sage_light', title: 'Ivory Madinah', isDark: false, primary: '#0B6E4F', bg: '#F6FAF7' },
  { id: 'warm_parchment_light', title: 'Parchment Kitab', isDark: false, primary: '#B45309', bg: '#FDF8EE' },
  { id: 'lavender_mist_light', title: 'Lavender Mist', isDark: false, primary: '#7C3AED', bg: '#F8F5FF' },
];

const EXAM_KINDS = [
  { key: 'pra_muhafadzoh', label: 'Pra Muhafadzoh', phase: 'pra', isMuhafadzoh: true, isRemidi: false },
  { key: 'pra_taftisy', label: 'Pra Taftisy', phase: 'pra', isMuhafadzoh: false, isRemidi: false },
  { key: 'utama_muhafadzoh', label: 'Muhafadzoh Utama', phase: 'utama', isMuhafadzoh: true, isRemidi: false },
  { key: 'utama_taftisy', label: 'Taftisy Utama', phase: 'utama', isMuhafadzoh: false, isRemidi: false },
  { key: 'remidi_muhafadzoh', label: 'Remidi Muhafadzoh', phase: 'remidi', isMuhafadzoh: true, isRemidi: true },
  { key: 'remidi_taftisy', label: 'Remidi Taftisy', phase: 'remidi', isMuhafadzoh: false, isRemidi: true },
];

const REMIDI_FILTERS = [
  { key: 'selected', label: 'Semua Santri' },
  { key: 'remidi_only', label: 'Peserta Remidi' },
  { key: 'combined', label: 'Utama + Remidi' },
];

const INCOME_CATEGORIES = ['Pendaftaran Ujian', 'Kas Madrasah', 'Infaq / Donasi', 'Bantuan Yayasan', 'Lainnya'];
const EXPENSE_CATEGORIES = ['Konsumsi Panitia', 'Bisyaroh Penguji', 'Percetakan & ATK', 'Perlengkapan Ujian', 'Operasional', 'Lainnya'];
const CHART_COLORS = ['#38BDF8', '#10B981', '#F59E0B', '#C084FC', '#FB7185', '#2DD4BF'];

const CURRICULUM = {
  '1': ['Safinatun Najah', "Aqidatul 'Awam", 'Hidayatus Sibyan', 'Jurumiyah Jawa', 'Pegon'],
  '2': ['Tanwirul Hija', 'Fathul Mubin Juz 1', 'Taisirul Kholaq', 'Tuhfatus Tsaniyah', 'Tasrif Istilahi'],
  '3': ['Sullamut Taufiq', 'Khoridatul Bahiyyah', 'At-Tahliyah', 'Tuhfatus Tsaniyah', 'Tasrif Lughowi'],
  '4I': ['Fathul Qorib', 'Pegon/Sanusiyyah', "Ta'limul Muta'allim", 'Matan Jurumiyah', 'Tasrif Istilahi'],
  '4N': ['Fathul Qorib', "Nurul 'Uyun/Sanusiyyah", "Ta'limul Muta'allim", 'Taqrirat Jurumiyah', 'Qowaid Shorfiyah Juz 1'],
  '5I': ['Fathul Qorib', 'Kifayatul Awam', "Al-I'lal", 'Fushul Al Fikriyah', 'Tasrif Lughowi'],
  '5N': ['Fathul Qorib', 'Kifayatul Awam', "Al-I'lal", 'Fushul Al Fikriyah', 'Qowaid Shorfiyah Juz 2'],
  '6': ['Fathul Qorib', "Al-Arba'in An-Nawawi", "Nashoihul 'Ibad", "Taqrirat Al-'Imriti", 'Ibanah wal Ifadhoh'],
};

const MEMORIZATION_LIMITS = {
  '1': {
    '1': { nadhom: 'JURUMIYYAH JAWA', r: '1-76', m: '77-86', j: '87-100' },
    '2': { nadhom: 'JURUMIYYAH JAWA', r: '87-146', m: '147-165', j: '166-171' },
  },
  '2': {
    '1': { nadhom: 'TASRIF ISTILAHI', r: 'أبرأ - تواعد', m: 'ناساً - أجار', j: 'فعل - ليعض' },
    '2': { nadhom: 'TASRIF ISTILAHI', r: 'افعل - اطمأن', m: 'تفعل - احرنجم', j: 'تفعل - تكلّم' },
  },
  '3': {
    '1': { nadhom: 'TASRIF LUGHOWI', r: 'ليقعن - ليصونن', m: 'ليعد - ليولد', j: 'فعل - يرضى' },
    '2': { nadhom: 'TASRIF LUGHOWI', r: 'وقور - مجنون', m: 'فاء - خان', j: 'يفعل - مرمى' },
  },
  '4I': {
    '1': { nadhom: 'TASRIF ISTILAHI', r: 'أبرأ - تواعد', m: 'ناساً - أجار', j: 'فعل - ليعض' },
    '2': { nadhom: 'TASRIF ISTILAHI', r: 'افعل - اطمأن', m: 'تفعل - احرنجم', j: 'تفعل - تكلّم' },
  },
  '4N': {
    '1': { nadhom: 'QOIDAH SHORFIYYAH JUZ 1', r: '1-35', m: '36-43', j: '44-51' },
    '2': { nadhom: 'QOIDAH SHORFIYYAH JUZ 1', r: '45-61', m: '62-69', j: '70-80' },
  },
  '5I': {
    '1': { nadhom: 'TASRIF LUGHOWI', r: 'ليقعن - ليصونن', m: 'ليعد - ليولد', j: 'فعل - يرضى' },
    '2': { nadhom: 'TASRIF LUGHOWI', r: 'وقور - مجنون', m: 'فاء - خان', j: 'يفعل - مرمى' },
  },
  '5N': {
    '1': { nadhom: 'QOIDAH SHORFIYYAH JUZ 2', r: '1-42', m: '43-55', j: '56-62' },
    '2': { nadhom: 'QOIDAH SHORFIYYAH JUZ 2', r: '57-90', m: '91-100', j: '101-107' },
  },
  '6': {
    '1': { nadhom: 'AL-IMRITHY', r: '1-104', m: '105-119', j: '120-132' },
    '2': { nadhom: 'AL-IMRITHY', r: '121-232', m: '234-247', j: '248-254' },
  },
};

function mergeMuhafadzohLimits(customJson) {
  const merged = JSON.parse(JSON.stringify(MEMORIZATION_LIMITS));
  if (!customJson || customJson === '{}') return merged;
  try {
    const root = JSON.parse(customJson);
    if (Array.isArray(root.__removed)) {
      root.__removed.forEach((token) => {
        const parts = String(token).split('::');
        if (parts.length === 2 && merged[parts[0]]) {
          delete merged[parts[0]][parts[1]];
          if (!Object.keys(merged[parts[0]]).length) delete merged[parts[0]];
        } else if (parts.length === 1) {
          delete merged[parts[0]];
        }
      });
    }
    Object.keys(root).forEach((tingkatan) => {
      if (tingkatan === '__removed') return;
      const semObj = root[tingkatan];
      if (!semObj || typeof semObj !== 'object') return;
      if (!merged[tingkatan]) merged[tingkatan] = {};
      Object.keys(semObj).forEach((sem) => {
        const lim = semObj[sem];
        if (lim && typeof lim === 'object') {
          merged[tingkatan][sem] = {
            nadhom: String(lim.nadhom || ''),
            r: String(lim.r || ''),
            m: String(lim.m || ''),
            j: String(lim.j || ''),
          };
        }
      });
    });
  } catch (_) {}
  return merged;
}

function encodeMuhafadzohLimits(currentMap) {
  const root = {};
  const removed = [];
  Object.keys(MEMORIZATION_LIMITS).forEach((t) => {
    Object.keys(MEMORIZATION_LIMITS[t]).forEach((s) => {
      if (!currentMap[t] || !currentMap[t][s]) removed.push(`${t}::${s}`);
    });
  });
  if (removed.length) root.__removed = removed;
  Object.keys(currentMap).forEach((t) => {
    const semObj = {};
    Object.keys(currentMap[t]).forEach((s) => {
      const lim = currentMap[t][s];
      const def = MEMORIZATION_LIMITS[t]?.[s];
      if (!def || def.nadhom !== lim.nadhom || def.r !== lim.r || def.m !== lim.m || def.j !== lim.j) {
        semObj[s] = lim;
      }
    });
    if (Object.keys(semObj).length) root[t] = semObj;
  });
  return JSON.stringify(root);
}

function mergeTaftisyCurriculum(customJson) {
  const merged = JSON.parse(JSON.stringify(CURRICULUM));
  if (!customJson || customJson === '{}') return merged;
  try {
    const root = JSON.parse(customJson);
    if (Array.isArray(root.__removed)) {
      root.__removed.forEach((a) => delete merged[a]);
    }
    Object.keys(root).forEach((angkatan) => {
      if (angkatan === '__removed') return;
      if (Array.isArray(root[angkatan])) {
        merged[angkatan] = root[angkatan].map((b) => String(b).trim()).filter(Boolean);
      }
    });
  } catch (_) {}
  return merged;
}

function encodeTaftisyCurriculum(currentMap) {
  const root = {};
  const removed = [];
  Object.keys(CURRICULUM).forEach((a) => {
    if (!currentMap[a]) removed.push(a);
  });
  if (removed.length) root.__removed = removed;
  Object.keys(currentMap).forEach((a) => {
    if (JSON.stringify(CURRICULUM[a]) !== JSON.stringify(currentMap[a])) {
      root[a] = currentMap[a];
    }
  });
  return JSON.stringify(root);
}

function parseMenuAccess(settings) {
  const merged = JSON.parse(JSON.stringify(DEFAULT_MENU_ACCESS));
  try {
    const raw = settings?.menuAccess;
    if (!raw) return merged;
    const obj = JSON.parse(raw);
    ROLES.forEach((r) => {
      if (Array.isArray(obj[r])) merged[r] = obj[r];
    });
  } catch (_) {}
  return merged;
}

function isArabicLimit(lim) {
  if (!lim) return false;
  return /tasrif/i.test(lim.nadhom || '') || /[\u0600-\u06FF]/.test(lim.r || '');
}

function parseRange(str) {
  const parts = String(str || '').split('-');
  if (parts.length !== 2) return null;
  const min = parseInt(parts[0].trim(), 10);
  const max = parseInt(parts[1].trim(), 10);
  if (Number.isNaN(min) || Number.isNaN(max)) return null;
  return { min, max };
}

function getStudentTypeKey(student, curriculum = CURRICULUM) {
  const raw = String(student?.type || '').trim();
  if (raw && curriculum[raw]) return raw;
  const cls = String(student?.classId || '').trim().toUpperCase();
  if (cls.startsWith('4I')) return '4I';
  if (cls.startsWith('4N')) return '4N';
  if (cls.startsWith('5I')) return '5I';
  if (cls.startsWith('5N')) return '5N';
  const m = cls.match(/^(\d+)/);
  if (m && curriculum[m[1]]) return m[1];
  return raw || '1';
}

function extractAngkatan(classId, type = '') {
  const m1 = String(classId || '').trim().match(/^(\d+)/);
  if (m1) return `Angkatan ${m1[1]}`;
  const m2 = String(type || '').trim().match(/^(\d+)/);
  if (m2) return `Angkatan ${m2[1]}`;
  return 'Angkatan Lainnya';
}

function calculateAlBayan(scoreInput, lim) {
  if (!lim || isArabicLimit(lim)) return null;
  const n = parseInt(String(scoreInput || '').trim(), 10);
  if (Number.isNaN(n)) return null;
  const rR = parseRange(lim.r);
  const mR = parseRange(lim.m);
  const jR = parseRange(lim.j);
  if (jR && n >= jR.min) return 'J';
  if (mR && n >= mR.min && n <= mR.max) return 'M';
  if (rR && n >= rR.min && n <= rR.max) return 'R';
  return n > 0 ? 'R' : null;
}

// =========================================================================
// DASHBOARD ANALYTICS ENGINE (100% PORT DARI DashboardAnalytics.kt APK)
// =========================================================================
function isMuhafadzohPassed(bayan) {
  const b = String(bayan || '').trim().toUpperCase();
  return b === 'J' || b === 'M';
}

function isMuhafadzohRemidiParticipant(bayan) {
  return String(bayan || '').trim().toUpperCase() === 'R';
}

function isTaftisyPassed(student, checks, curriculum = CURRICULUM) {
  const curr = curriculum[getStudentTypeKey(student, curriculum)] || [];
  if (!curr.length || !checks || !Object.keys(checks).length) return false;
  return curr.every((subj) => checks[subj] === true);
}

function isTaftisyRemidiParticipant(student, checks, curriculum = CURRICULUM) {
  const curr = curriculum[getStudentTypeKey(student, curriculum)] || [];
  if (!curr.length || !checks || !Object.keys(checks).length) return false;
  return curr.filter((subj) => checks[subj] === true).length < curr.length;
}

function needsUtamaRemidi(student, isMuh, examData, curriculum = CURRICULUM) {
  if (isMuh) {
    return isMuhafadzohRemidiParticipant(examData?.utama?.scores?.[student.id]?.bayan);
  }
  return isTaftisyRemidiParticipant(student, examData?.utama?.checks?.[student.id] || {}, curriculum);
}

function resolveEffectiveScores(examData, examKind, remidiFilter) {
  if (remidiFilter === 'selected') return examData?.[examKind.phase]?.scores || {};
  if (remidiFilter === 'remidi_only') return examData?.remidi?.scores || {};
  if (examKind.phase === 'pra') return examData?.pra?.scores || {};
  const utama = examData?.utama?.scores || {};
  const remidi = examData?.remidi?.scores || {};
  const merged = {};
  const keys = new Set([...Object.keys(utama), ...Object.keys(remidi)]);
  keys.forEach((sid) => {
    const u = utama[sid];
    const r = remidi[sid];
    if (isMuhafadzohPassed(u?.bayan)) merged[sid] = u;
    else if (isMuhafadzohRemidiParticipant(u?.bayan) && r && (r.bayan || r.score)) merged[sid] = r;
    else if (u) merged[sid] = u;
    else merged[sid] = { score: '', bayan: '' };
  });
  return merged;
}

function resolveEffectiveChecks(students, examData, examKind, remidiFilter, curriculum = CURRICULUM) {
  if (remidiFilter === 'selected') return examData?.[examKind.phase]?.checks || {};
  if (remidiFilter === 'remidi_only') return examData?.remidi?.checks || {};
  if (examKind.phase === 'pra') return examData?.pra?.checks || {};
  const utama = examData?.utama?.checks || {};
  const remidi = examData?.remidi?.checks || {};
  const merged = {};
  students.forEach((s) => {
    const uC = utama[s.id] || {};
    const rC = remidi[s.id] || {};
    if (isTaftisyPassed(s, uC, curriculum)) merged[s.id] = uC;
    else if (isTaftisyRemidiParticipant(s, uC, curriculum) && Object.keys(rC).length) {
      const comb = { ...uC };
      Object.keys(rC).forEach((k) => { if (rC[k]) comb[k] = true; });
      merged[s.id] = comb;
    } else merged[s.id] = uC;
  });
  return merged;
}

function computeCohortSuccessRate(students, scores, checks, isMuh, curriculum) {
  if (!students.length) return 0;
  let passed = 0;
  students.forEach((s) => {
    if (isMuh) {
      if (isMuhafadzohPassed(scores[s.id]?.bayan)) passed++;
    } else if (isTaftisyPassed(s, checks[s.id] || {}, curriculum)) {
      passed++;
    }
  });
  return Math.floor((passed * 100) / students.length);
}

function resolveBestWorstGenderLabels(students, scores, checks, isMuh, curriculum) {
  const putra = students.filter((s) => String(s.gender).toLowerCase() === 'putra');
  const putri = students.filter((s) => String(s.gender).toLowerCase() === 'putri');
  if (putra.length && !putri.length) return ['Putra', 'Putra'];
  if (putri.length && !putra.length) return ['Putri', 'Putri'];
  if (!putra.length && !putri.length) return ['-', '-'];
  const paRate = computeCohortSuccessRate(putra, scores, checks, isMuh, curriculum);
  const piRate = computeCohortSuccessRate(putri, scores, checks, isMuh, curriculum);
  const best = paRate > piRate ? 'Putra' : piRate > paRate ? 'Putri' : 'Putra/Putri';
  const worst = paRate < piRate ? 'Putra' : piRate < paRate ? 'Putri' : 'Putra/Putri';
  return [best, worst];
}

function buildClassRecap(classId, students, scores, checks, isMuh, curriculum) {
  let j = 0, m = 0, r = 0, tam = 0, naqish = 0, ghoib = 0, points = 0;
  students.forEach((s) => {
    if (isMuh) {
      const b = String(scores[s.id]?.bayan || '').toUpperCase();
      if (b === 'J') { j++; points += 3; }
      else if (b === 'M') { m++; points += 2; }
      else if (b === 'R') { r++; points += 1; }
      else ghoib++;
    } else {
      const curr = curriculum[getStudentTypeKey(s, curriculum)] || [];
      const ch = checks[s.id] || {};
      if (!Object.keys(ch).length) ghoib++;
      else {
        const cnt = curr.filter((k) => ch[k] === true).length;
        if (curr.length && cnt === curr.length) { tam++; points += 3; }
        else { naqish++; points += 1; }
      }
    }
  });
  const total = students.length;
  const passed = isMuh ? j + m : tam;
  const avgPoints = total ? points / total : 0;
  const successRate = total ? Math.floor((passed * 100) / total) : 0;
  const angkatan = extractAngkatan(classId, students[0]?.type || '');
  const genders = [...new Set(students.map((s) => s.gender).filter(Boolean))];
  const genderLabel = genders.length === 1 ? genders[0] : genders.length === 0 ? '-' : 'Putra/Putri';
  const [bestGenderLabel, worstGenderLabel] = resolveBestWorstGenderLabels(students, scores, checks, isMuh, curriculum);
  return {
    classId, angkatan, genderLabel, totalStudents: total, avgPoints, totalPoints: points,
    successRate, jayyid: j, mutawasit: m, rodi: r, tam, naqish, ghoib, bestGenderLabel, worstGenderLabel,
  };
}

function computeDashboardAnalytics(students, examData, examKindKey, genderFilter, classFilter, remidiFilter = 'selected', curriculum = CURRICULUM) {
  const examKind = EXAM_KINDS.find((k) => k.key === examKindKey) || EXAM_KINDS[2];
  const isMuh = examKind.isMuhafadzoh;

  const genderFiltered = students.filter((s) => {
    if (genderFilter === 'Putra') return String(s.gender).toLowerCase() === 'putra';
    if (genderFilter === 'Putri') return String(s.gender).toLowerCase() === 'putri';
    return true;
  });

  const baseForScope = remidiFilter === 'remidi_only'
    ? genderFiltered.filter((s) => needsUtamaRemidi(s, isMuh, examData, curriculum))
    : genderFiltered;

  const effectiveScores = resolveEffectiveScores(examData, examKind, remidiFilter);
  const effectiveChecks = resolveEffectiveChecks(baseForScope, examData, examKind, remidiFilter, curriculum);

  const byClass = {};
  baseForScope.forEach((s) => {
    if (!byClass[s.classId]) byClass[s.classId] = [];
    byClass[s.classId].push(s);
  });

  const allClassRecaps = Object.keys(byClass)
    .sort()
    .map((cls) => buildClassRecap(cls, byClass[cls], effectiveScores, effectiveChecks, isMuh, curriculum));

  const rankedClasses = allClassRecaps.slice().sort((a, b) =>
    b.avgPoints - a.avgPoints || b.successRate - a.successRate || b.totalPoints - a.totalPoints
  );
  const overallBestClass = rankedClasses[0] || null;
  const overallWorstClass = rankedClasses[rankedClasses.length - 1] || null;

  const studentsByAngkatan = {};
  baseForScope.forEach((s) => {
    const a = extractAngkatan(s.classId, s.type);
    if (!studentsByAngkatan[a]) studentsByAngkatan[a] = [];
    studentsByAngkatan[a].push(s);
  });

  const recapsByAngkatan = {};
  allClassRecaps.forEach((rc) => {
    if (!recapsByAngkatan[rc.angkatan]) recapsByAngkatan[rc.angkatan] = [];
    recapsByAngkatan[rc.angkatan].push(rc);
  });

  const angkatanRankings = Object.keys(recapsByAngkatan).sort().map((angkatan) => {
    const clsList = recapsByAngkatan[angkatan];
    const sorted = clsList.slice().sort((a, b) => b.avgPoints - a.avgPoints || b.successRate - a.successRate);
    const totalStudents = clsList.reduce((a, c) => a + c.totalStudents, 0);
    const totalPoints = clsList.reduce((a, c) => a + c.totalPoints, 0);
    const passed = isMuh ? clsList.reduce((a, c) => a + c.jayyid + c.mutawasit, 0) : clsList.reduce((a, c) => a + c.tam, 0);
    const avgPoints = totalStudents ? totalPoints / totalStudents : 0;
    const successRate = totalStudents ? Math.floor((passed * 100) / totalStudents) : 0;
    const distinctG = [...new Set(clsList.map((c) => c.genderLabel))];
    const genderLabel = genderFilter === 'Putra' || genderFilter === 'Putri' ? genderFilter : distinctG.length === 1 ? distinctG[0] : 'Putra/Putri';
    const [bestGenderLabel, worstGenderLabel] =
      genderFilter === 'Putra' || genderFilter === 'Putri'
        ? [genderFilter, genderFilter]
        : resolveBestWorstGenderLabels(studentsByAngkatan[angkatan] || [], effectiveScores, effectiveChecks, isMuh, curriculum);

    return {
      angkatan, totalStudents, avgPoints, totalPoints, successRate,
      bestClass: sorted[0] || null, worstClass: sorted[sorted.length - 1] || null,
      genderLabel, bestGenderLabel, worstGenderLabel,
    };
  });

  const sortedAngkatan = angkatanRankings.slice().sort((a, b) => b.avgPoints - a.avgPoints || b.successRate - a.successRate);
  const overallBestAngkatan = sortedAngkatan[0] || null;
  const overallWorstAngkatan = sortedAngkatan[sortedAngkatan.length - 1] || null;

  const targetStudents = classFilter === 'Semua Kelas' ? baseForScope : baseForScope.filter((s) => s.classId === classFilter);
  const classRecaps = classFilter === 'Semua Kelas' ? allClassRecaps : allClassRecaps.filter((c) => c.classId === classFilter);

  let jayyid = 0, mutawasit = 0, rodi = 0, tam = 0, naqish = 0, ghoib = 0;
  const problematic = [];

  targetStudents.forEach((s) => {
    if (isMuh) {
      const b = String(effectiveScores[s.id]?.bayan || '').toUpperCase();
      if (b === 'J') jayyid++;
      else if (b === 'M') mutawasit++;
      else if (b === 'R') { rodi++; problematic.push({ student: s, status: "Rodi'" }); }
      else { ghoib++; problematic.push({ student: s, status: 'Ghoib' }); }
    } else {
      const curr = curriculum[getStudentTypeKey(s, curriculum)] || [];
      const ch = effectiveChecks[s.id] || {};
      if (!Object.keys(ch).length) { ghoib++; problematic.push({ student: s, status: 'Ghoib' }); }
      else {
        const cnt = curr.filter((k) => ch[k] === true).length;
        if (curr.length && cnt === curr.length) tam++;
        else { naqish++; problematic.push({ student: s, status: 'Naqish' }); }
      }
    }
  });

  const totalStudents = targetStudents.length;
  const passed = isMuh ? jayyid + mutawasit : tam;
  const successRate = totalStudents ? Math.floor((passed * 100) / totalStudents) : 0;

  // Remidi evaluation summary
  const evalCohort = classFilter === 'Semua Kelas' ? genderFiltered : genderFiltered.filter((s) => s.classId === classFilter);
  let passedUtamaCount = 0, needRemidiCount = 0, passedViaRemidiCount = 0;
  evalCohort.forEach((s) => {
    const passedUtama = isMuh
      ? isMuhafadzohPassed(examData?.utama?.scores?.[s.id]?.bayan)
      : isTaftisyPassed(s, examData?.utama?.checks?.[s.id] || {}, curriculum);
    if (passedUtama) {
      passedUtamaCount++;
    } else if (needsUtamaRemidi(s, isMuh, examData, curriculum)) {
      needRemidiCount++;
      let passedRemidi = false;
      if (isMuh) {
        passedRemidi = isMuhafadzohPassed(examData?.remidi?.scores?.[s.id]?.bayan);
      } else {
        const merged = { ...(examData?.utama?.checks?.[s.id] || {}) };
        const rC = examData?.remidi?.checks?.[s.id] || {};
        Object.keys(rC).forEach((k) => { if (rC[k]) merged[k] = true; });
        passedRemidi = isTaftisyPassed(s, merged, curriculum);
      }
      if (passedRemidi) passedViaRemidiCount++;
    }
  });
  const stillFailingAfterRemidiCount = Math.max(0, needRemidiCount - passedViaRemidiCount);
  const finalSuccessRate = evalCohort.length ? Math.floor(((passedUtamaCount + passedViaRemidiCount) * 100) / evalCohort.length) : 0;

  return {
    examKind, remidiFilter, totalStudents, successRate,
    jayyid, mutawasit, rodi, tam, naqish, ghoib,
    pct: (v) => (totalStudents ? Math.floor((v * 100) / totalStudents) : 0),
    problematic, classRecaps, overallBestClass, overallWorstClass,
    angkatanRankings, overallBestAngkatan, overallWorstAngkatan,
    remidiEvaluation: {
      totalStudents: evalCohort.length,
      passedUtamaCount, needRemidiCount, passedViaRemidiCount, stillFailingAfterRemidiCount, finalSuccessRate,
    },
  };
}

// =========================================================================
// FINANCE ANALYTICS (100% PORT DARI FinanceModels.kt APK)
// =========================================================================
function computeFinanceSummary(transactions) {
  const list = transactions || [];
  const settled = list.filter((t) => String(t.status || 'Lunas').toLowerCase() !== 'tertunda');
  const pending = list.filter((t) => String(t.status || '').toLowerCase() === 'tertunda');

  const totalIncome = settled.filter((t) => String(t.type).toUpperCase() === 'PEMASUKAN').reduce((a, t) => a + Number(t.amount || 0), 0);
  const totalExpense = settled.filter((t) => String(t.type).toUpperCase() === 'PENGELUARAN').reduce((a, t) => a + Number(t.amount || 0), 0);
  const pendingIncome = pending.filter((t) => String(t.type).toUpperCase() === 'PEMASUKAN').reduce((a, t) => a + Number(t.amount || 0), 0);
  const pendingExpense = pending.filter((t) => String(t.type).toUpperCase() === 'PENGELUARAN').reduce((a, t) => a + Number(t.amount || 0), 0);

  const buildBreakdown = (type, totalAmt) => {
    const safeTotal = Math.max(1, totalAmt);
    const map = {};
    settled.filter((t) => String(t.type).toUpperCase() === type).forEach((t) => {
      const cat = String(t.category || 'Lainnya').trim() || 'Lainnya';
      map[cat] = (map[cat] || 0) + Number(t.amount || 0);
    });
    return Object.keys(map)
      .map((category) => ({
        category,
        amount: map[category],
        percent: Math.min(100, Math.max(0, Math.floor((map[category] * 100) / safeTotal))),
      }))
      .sort((a, b) => b.amount - a.amount);
  };

  return {
    totalIncome,
    totalExpense,
    balance: totalIncome - totalExpense,
    pendingIncome,
    pendingExpense,
    transactionCount: list.length,
    expenseByCategory: buildBreakdown('PENGELUARAN', totalExpense),
    incomeByCategory: buildBreakdown('PEMASUKAN', totalIncome),
  };
}

// =========================================================================
// ESCAPE HTML & FORMATTING
// =========================================================================
function esc(value) {
  return String(value ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function formatRupiah(amount) {
  const num = Number(amount || 0);
  const prefix = num < 0 ? '-Rp ' : 'Rp ';
  return prefix + Math.abs(num).toLocaleString('id-ID');
}

function formatDateIso(date = new Date()) {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

function formatTimeHms(date = new Date()) {
  const hh = String(date.getHours()).padStart(2, '0');
  const mm = String(date.getMinutes()).padStart(2, '0');
  const ss = String(date.getSeconds()).padStart(2, '0');
  return `${hh}:${mm}:${ss}`;
}

function formatDayIndo(date = new Date()) {
  const days = ['Ahad', 'Senin', 'Selasa', 'Rabu', 'Kamis', "Jum'at", 'Sabtu'];
  return days[date.getDay()] || 'Senin';
}

function genId(prefix = 'ID') {
  return `${prefix}_${Date.now()}_${Math.random().toString(36).slice(2, 7).toUpperCase()}`;
}

// =========================================================================
// SHA-256 (Kompatibel dengan registrasi APK Android)
// =========================================================================
async function sha256Hex(text) {
  const msg = new TextEncoder().encode(String(text || ''));
  if (window.crypto && window.crypto.subtle) {
    const hashBuffer = await window.crypto.subtle.digest('SHA-256', msg);
    return Array.from(new Uint8Array(hashBuffer)).map((b) => b.toString(16).padStart(2, '0')).join('');
  }
  return String(text || '');
}

async function verifyPassword(inputPassword, storedPassword) {
  const raw = String(inputPassword || '');
  const stored = String(storedPassword || '');
  if (!stored) return false;
  if (raw === stored) return true;
  const hashed = await sha256Hex(raw);
  return hashed.toLowerCase() === stored.toLowerCase();
}

// =========================================================================
// TIME POLICY & AUTOMATIC LATENESS ENGINE
// =========================================================================
function normalizeCutoffTime(raw, fallback = '07:30') {
  const clean = String(raw || '').trim().replace('.', ':');
  const m = clean.match(/^(\d{1,2}):(\d{1,2})(?::\d{1,2})?$/);
  if (!m) return fallback;
  const hh = Math.max(0, Math.min(23, parseInt(m[1], 10)));
  const mm = Math.max(0, Math.min(59, parseInt(m[2], 10)));
  return `${String(hh).padStart(2, '0')}:${String(mm).padStart(2, '0')}`;
}

function parseTimeToMinutes(raw) {
  const clean = String(raw || '').trim().replace('.', ':');
  const m = clean.match(/^(\d{1,2}):(\d{1,2})(?::(\d{1,2}))?$/);
  if (!m) return null;
  const hh = parseInt(m[1], 10);
  const mm = parseInt(m[2], 10);
  if (hh < 0 || hh > 23 || mm < 0 || mm > 59) return null;
  return hh * 60 + mm;
}

function computeLateMinutes(scanTimeText, cutoffTime) {
  const scanMin = parseTimeToMinutes(scanTimeText);
  const cutMin = parseTimeToMinutes(cutoffTime);
  if (scanMin === null || cutMin === null) return 0;
  return Math.max(0, scanMin - cutMin);
}

function evaluateScanAttendance(scanTimeText, cutoffTime, autoDetect = true) {
  const normCutoff = normalizeCutoffTime(cutoffTime, '07:30');
  const lateMinutes = computeLateMinutes(scanTimeText, normCutoff);
  const status = autoDetect && lateMinutes > 0 ? 'Telat' : 'Hadir';
  return { status, lateMinutes, cutoffTime: normCutoff };
}

function parseTimePolicy(settings) {
  const fallback = {
    studentLateCutoff: '07:30',
    officerLateCutoff: '07:15',
    autoDetectLateOnScan: true,
    updatedBy: 'Admin',
    updatedAt: 0,
  };
  try {
    const raw = settings?.attendance_time_policy_json;
    if (!raw) return fallback;
    const obj = JSON.parse(raw);
    return {
      studentLateCutoff: normalizeCutoffTime(obj.studentLateCutoff, '07:30'),
      officerLateCutoff: normalizeCutoffTime(obj.officerLateCutoff, '07:15'),
      autoDetectLateOnScan: obj.autoDetectLateOnScan !== false,
      updatedBy: String(obj.updatedBy || 'Admin'),
      updatedAt: Number(obj.updatedAt || 0),
    };
  } catch (_) {
    return fallback;
  }
}

function parseStudentAttendance(settings) {
  try {
    const raw = settings?.student_attendance_json;
    if (!raw) return [];
    const arr = JSON.parse(raw);
    return Array.isArray(arr) ? arr : [];
  } catch (_) {
    return [];
  }
}

function extractScanTimeFromOfficerRecord(rec) {
  if (rec.scanTime) return rec.scanTime;
  const note = String(rec.notes || '');
  const m = note.match(/(?:Scan|Pukul)\s+(\d{2}:\d{2}(?::\d{2})?)/i);
  if (m) return m[1].length === 5 ? `${m[1]}:00` : m[1];
  if (rec.recordedAt && Number(rec.recordedAt) > 0) return formatTimeHms(new Date(Number(rec.recordedAt)));
  return '';
}

function formatAverageMinutes(minutesList) {
  if (!minutesList.length) return '-';
  const avg = Math.round(minutesList.reduce((a, b) => a + b, 0) / minutesList.length);
  return `${String(Math.floor(avg / 60) % 24).padStart(2, '0')}:${String(avg % 60).padStart(2, '0')}`;
}

function computeStudentRecaps(students, attendanceList, cutoffTime = '07:30') {
  const byStudent = {};
  for (const r of attendanceList) {
    if (!byStudent[r.studentId]) byStudent[r.studentId] = [];
    byStudent[r.studentId].push(r);
  }
  return students.map((s) => {
    const recs = (byStudent[s.id] || []).slice().sort((a, b) => (b.recordedAt || 0) - (a.recordedAt || 0));
    let hadir = 0, telat = 0, izin = 0, sakit = 0, alpha = 0, totalLateMinutes = 0;
    const scanMins = [];
    for (const r of recs) {
      if (r.status === 'Hadir') hadir++;
      else if (r.status === 'Telat') telat++;
      else if (r.status === 'Izin') izin++;
      else if (r.status === 'Sakit') sakit++;
      else if (r.status === 'Alpha') alpha++;
      const lm = Number(r.lateMinutes || 0) || (r.status === 'Telat' && r.scanTime ? computeLateMinutes(r.scanTime, r.cutoffTime || cutoffTime) : 0);
      totalLateMinutes += lm;
      const m = parseTimeToMinutes(r.scanTime);
      if (m !== null) scanMins.push(m);
    }
    const total = recs.length;
    const latest = recs[0] || null;
    return {
      student: s, total, hadir, telat, izin, sakit, alpha, totalLateMinutes,
      latestScanTime: latest?.scanTime || '-', latestStatus: latest?.status || '-',
      averageScanTime: formatAverageMinutes(scanMins),
      ratePercent: total > 0 ? Math.round(((hadir + telat) * 100) / total) : 0,
    };
  });
}

function computeOfficerRecaps(officers, attendanceList, cutoffTime = '07:15') {
  const map = {};
  for (const o of officers) {
    const key = (o.officerName || '').trim().toLowerCase();
    if (!key) continue;
    if (!map[key]) map[key] = { officerName: o.officerName, dutyRole: o.dutyRole || 'Penyimak', classOrRegu: o.classOrRegu || '-', recs: [] };
  }
  for (const r of attendanceList) {
    const key = (r.officerName || '').trim().toLowerCase();
    if (!key) continue;
    if (!map[key]) map[key] = { officerName: r.officerName, dutyRole: r.dutyRole || 'Penyimak', classOrRegu: r.classOrRegu || '-', recs: [] };
    map[key].recs.push(r);
  }
  return Object.values(map).map((item) => {
    const recs = item.recs.slice().sort((a, b) => (b.recordedAt || 0) - (a.recordedAt || 0));
    let hadir = 0, telat = 0, badal = 0, izin = 0, alpha = 0, totalLateMinutes = 0;
    const scanMins = [];
    for (const r of recs) {
      if (r.status === 'Hadir') hadir++;
      else if (r.status === 'Telat') telat++;
      else if (r.status === 'Badal') badal++;
      else if (r.status === 'Izin') izin++;
      else if (r.status === 'Alpha') alpha++;
      const t = extractScanTimeFromOfficerRecord(r);
      const m = parseTimeToMinutes(t);
      if (m !== null) scanMins.push(m);
      if (r.status === 'Telat' && t) totalLateMinutes += computeLateMinutes(t, cutoffTime);
    }
    const latest = recs[0] || null;
    return {
      ...item, total: recs.length, hadir, telat, badal, izin, alpha, totalLateMinutes,
      latestScanTime: latest ? extractScanTimeFromOfficerRecord(latest) || '-' : '-',
      latestStatus: latest?.status || '-', averageScanTime: formatAverageMinutes(scanMins),
    };
  });
}

// =========================================================================
// QR / BARCODE PAYLOAD PARSER & GENERATOR
// =========================================================================
function buildStudentQrPayload(student) {
  return `PUMPAKTAB|SANTRI|${student.id}|${student.name}|${student.classId}|${student.gender}`;
}

function buildOfficerQrPayload(officer) {
  return `PUMPAKTAB|ABSENSI|${officer.id}|${officer.officerName}|${officer.dutyRole}|${officer.phase}|${officer.classOrRegu}`;
}

function resolveStudentBarcode(rawCode, students) {
  const trimmed = String(rawCode || '').trim();
  if (!trimmed) return null;
  const list = students || [];
  if (/^PUMPAKTAB\|SANTRI\|/i.test(trimmed)) {
    const parts = trimmed.split('|');
    const id = (parts[2] || '').trim();
    const name = (parts[3] || '').trim();
    return (
      list.find((s) => String(s.id).trim().toLowerCase() === id.toLowerCase()) ||
      list.find((s) => String(s.name).trim().toLowerCase() === name.toLowerCase()) ||
      null
    );
  }
  let candidateId = trimmed;
  if (/^SNT[-:]/i.test(trimmed)) candidateId = trimmed.replace(/^SNT[-:]/i, '').trim();
  else if (/^PUMPAKTAB:SANTRI:/i.test(trimmed)) candidateId = trimmed.replace(/^PUMPAKTAB:SANTRI:/i, '').trim();
  else if (trimmed.startsWith('{')) {
    try { const obj = JSON.parse(trimmed); candidateId = String(obj.studentId || obj.id || '').trim(); } catch (_) {}
  }
  return (
    list.find((s) => String(s.id).trim().toLowerCase() === candidateId.toLowerCase()) ||
    list.find((s) => String(s.name).trim().toLowerCase() === trimmed.toLowerCase()) ||
    null
  );
}

function resolveOfficerQr(rawCode, officers) {
  const trimmed = String(rawCode || '').trim();
  if (!trimmed) return null;
  const list = officers || [];
  if (/^PUMPAKTAB\|ABSENSI\|/i.test(trimmed)) {
    const parts = trimmed.split('|');
    const id = (parts[2] || '').trim();
    const name = (parts[3] || '').trim();
    return (
      list.find((o) => String(o.id).trim().toLowerCase() === id.toLowerCase()) ||
      list.find((o) => String(o.officerName).trim().toLowerCase() === name.toLowerCase()) ||
      null
    );
  }
  let candidateId = trimmed;
  if (/^PUMPAKTAB:ABSENSI:/i.test(trimmed)) candidateId = trimmed.replace(/^PUMPAKTAB:ABSENSI:/i, '').trim();
  else if (trimmed.startsWith('{')) {
    try { const obj = JSON.parse(trimmed); candidateId = String(obj.assignmentId || obj.id || '').trim(); } catch (_) {}
  }
  return (
    list.find((o) => String(o.id).trim().toLowerCase() === candidateId.toLowerCase()) ||
    list.find((o) => String(o.officerName).trim().toLowerCase() === trimmed.toLowerCase()) ||
    null
  );
}

function renderQrSvg(payload, size = 140) {
  if (typeof window.qrcode === 'function') {
    try {
      const qr = window.qrcode(0, 'M');
      qr.addData(String(payload || 'PUMPAKTAB'));
      qr.make();
      const svgTag = qr.createSvgTag({ scalable: true, margin: 2 });
      return `<div style="width:${size}px;height:${size}px;margin:0 auto;background:#fff;padding:4px;border-radius:8px;">${svgTag}</div>`;
    } catch (_) {}
  }
  const encoded = encodeURIComponent(String(payload || 'PUMPAKTAB'));
  return `<img src="https://api.qrserver.com/v1/create-qr-code/?size=${size}x${size}&data=${encoded}" alt="QR Code" width="${size}" height="${size}" style="background:#fff;padding:4px;border-radius:8px;" />`;
}

// =========================================================================
// PER-SANTRI DISTINCT COLOR & AUDIO/VOICE FEEDBACK
// =========================================================================
const DISTINCT_PALETTE = [
  '#10b981', '#38bdf8', '#f59e0b', '#ec4899', '#8b5cf6',
  '#14b8a6', '#f97316', '#6366f1', '#84cc16', '#06b6d4', '#e11d48', '#22c55e',
];

function hashString(str) {
  let h = 2166136261;
  const s = String(str || '');
  for (let i = 0; i < s.length; i++) {
    h ^= s.charCodeAt(i);
    h = Math.imul(h, 16777619);
  }
  return Math.abs(h);
}

function distinctColorForKey(key) {
  return DISTINCT_PALETTE[hashString(key) % DISTINCT_PALETTE.length];
}

function initialsOf(name) {
  const parts = String(name || 'S').trim().split(/\s+/).filter(Boolean);
  if (parts.length >= 2) return (parts[0][0] + parts[1][0]).toUpperCase();
  return String(name || 'S').trim().slice(0, 2).toUpperCase();
}

let sharedAudioCtx = null;
function playDistinctFeedback({ kind = 'hadir', key = '', name = '', statusText = '', soundEnabled = true, voiceEnabled = true }) {
  try {
    if (navigator.vibrate) {
      if (kind === 'telat') navigator.vibrate([70, 50, 70]);
      else if (kind === 'duplicate') navigator.vibrate([30, 40, 30]);
      else if (kind === 'unknown') navigator.vibrate([120, 60, 120]);
      else navigator.vibrate(45);
    }
  } catch (_) {}
  if (soundEnabled) {
    try {
      const AudioContextClass = window.AudioContext || window.webkitAudioContext;
      if (AudioContextClass) {
        if (!sharedAudioCtx) sharedAudioCtx = new AudioContextClass();
        if (sharedAudioCtx.state === 'suspended') sharedAudioCtx.resume();
        const now = sharedAudioCtx.currentTime;
        const osc = sharedAudioCtx.createOscillator();
        const gain = sharedAudioCtx.createGain();
        osc.connect(gain);
        gain.connect(sharedAudioCtx.destination);
        const h = hashString(key || name);
        if (kind === 'hadir') {
          const baseFreq = 520 + (h % 8) * 55;
          osc.type = 'sine';
          osc.frequency.setValueAtTime(baseFreq, now);
          osc.frequency.exponentialRampToValueAtTime(baseFreq * 1.35, now + 0.14);
          gain.gain.setValueAtTime(0.18, now);
          gain.gain.exponentialRampToValueAtTime(0.001, now + 0.22);
          osc.start(now); osc.stop(now + 0.23);
        } else if (kind === 'telat') {
          osc.type = 'triangle';
          osc.frequency.setValueAtTime(640, now);
          osc.frequency.setValueAtTime(480, now + 0.12);
          gain.gain.setValueAtTime(0.22, now);
          gain.gain.exponentialRampToValueAtTime(0.001, now + 0.28);
          osc.start(now); osc.stop(now + 0.3);
        } else if (kind === 'duplicate') {
          osc.type = 'sine';
          osc.frequency.setValueAtTime(340, now);
          gain.gain.setValueAtTime(0.12, now);
          gain.gain.exponentialRampToValueAtTime(0.001, now + 0.12);
          osc.start(now); osc.stop(now + 0.14);
        } else {
          osc.type = 'sawtooth';
          osc.frequency.setValueAtTime(220, now);
          gain.gain.setValueAtTime(0.16, now);
          gain.gain.exponentialRampToValueAtTime(0.001, now + 0.25);
          osc.start(now); osc.stop(now + 0.26);
        }
      }
    } catch (_) {}
  }
  if (voiceEnabled && name && 'speechSynthesis' in window) {
    try {
      window.speechSynthesis.cancel();
      const shortName = String(name).split(/\s+/).slice(0, 2).join(' ');
      const utt = new SpeechSynthesisUtterance(statusText ? `${shortName}, ${statusText}` : shortName);
      utt.lang = 'id-ID';
      utt.rate = 1.15;
      window.speechSynthesis.speak(utt);
    } catch (_) {}
  }
}

// =========================================================================
// API CLIENT + LOCAL VISUAL ASSETS + OFFLINE SYNC QUEUE
// =========================================================================
function getApiUrl() {
  const saved = localStorage.getItem(STORAGE_KEYS.API_URL);
  return saved && saved.startsWith('http') ? saved : PUMPAKTAB_DEFAULT_API_URL;
}

function setApiUrl(url) {
  const trimmed = String(url || '').trim();
  if (trimmed) localStorage.setItem(STORAGE_KEYS.API_URL, trimmed);
}

function loadVisualAssets() {
  try {
    return JSON.parse(localStorage.getItem(STORAGE_KEYS.VISUAL) || '{}') || {};
  } catch (_) {
    return {};
  }
}

function saveVisualAssets(assets) {
  try {
    localStorage.setItem(STORAGE_KEYS.VISUAL, JSON.stringify(assets || {}));
  } catch (_) {}
}

function loadCachedDatabase() {
  try {
    const raw = localStorage.getItem(STORAGE_KEYS.DB_CACHE);
    if (raw) return JSON.parse(raw);
  } catch (_) {}
  return {
    students: [],
    users: { Admin: '123', Panitia: '123', Penyimak: '123', Korektor: '123', 'Wali Kelas': '123' },
    userProfiles: [],
    examData: { pra: { scores: {}, checks: {} }, utama: { scores: {}, checks: {} }, remidi: { scores: {}, checks: {} } },
    settings: {},
    feedData: [], suratData: [], pengingatSuratData: [],
    jadwalUjianData: [], petugasUjianData: [], absensiPetugasData: [],
    juknisData: [], keuanganData: [],
  };
}

function saveCachedDatabase(db) {
  try { localStorage.setItem(STORAGE_KEYS.DB_CACHE, JSON.stringify(db)); } catch (_) {}
}

function getOfflineQueue() {
  try {
    const arr = JSON.parse(localStorage.getItem(STORAGE_KEYS.QUEUE) || '[]');
    return Array.isArray(arr) ? arr : [];
  } catch (_) { return []; }
}

function saveOfflineQueue(queue) {
  try { localStorage.setItem(STORAGE_KEYS.QUEUE, JSON.stringify(queue)); } catch (_) {}
}

async function fetchDatabase() {
  const url = `${getApiUrl()}?action=getData&t=${Date.now()}`;
  const res = await fetch(url, { method: 'GET', redirect: 'follow' });
  if (!res.ok) throw new Error(`HTTP ${res.status}`);
  const data = await res.json();
  if (!data || typeof data !== 'object') throw new Error('Respon server tidak valid');
  saveCachedDatabase(data);
  return data;
}

async function postAction(action, payload, { queueOnFailure = true } = {}) {
  const url = getApiUrl();
  try {
    const res = await fetch(url, {
      method: 'POST',
      redirect: 'follow',
      headers: { 'Content-Type': 'text/plain;charset=utf-8' },
      body: JSON.stringify({ action, payload }),
    });
    const text = await res.text();
    let json = null;
    try { json = JSON.parse(text); } catch (_) { throw new Error('Server tidak mengembalikan JSON valid'); }
    if (!json.success) throw new Error(json.error || `Gagal menjalankan aksi ${action}`);
    return { queued: false, data: json.data };
  } catch (err) {
    if (queueOnFailure) {
      const queue = getOfflineQueue();
      queue.push({ id: genId('Q'), action, payload, createdAt: Date.now() });
      saveOfflineQueue(queue);
      return { queued: true, error: err.message };
    }
    throw err;
  }
}

async function flushOfflineQueue() {
  const queue = getOfflineQueue();
  if (!queue.length) return { sent: 0, remaining: 0 };
  const remaining = [];
  let sent = 0;
  for (const item of queue) {
    try {
      await postAction(item.action, item.payload, { queueOnFailure: false });
      sent++;
    } catch (_) { remaining.push(item); }
  }
  saveOfflineQueue(remaining);
  return { sent, remaining: remaining.length };
}

function fileToBase64DataUrl(file) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result || ''));
    reader.onerror = () => reject(new Error('Gagal membaca file'));
    reader.readAsDataURL(file);
  });
}

window.PumpaktabApi = {
  PUMPAKTAB_SHEET_ID,
  PUMPAKTAB_DEFAULT_API_URL,
  STORAGE_KEYS,
  ROLES,
  MENU_IDS,
  DEFAULT_MENU_ACCESS,
  THEME_PRESETS,
  EXAM_KINDS,
  REMIDI_FILTERS,
  INCOME_CATEGORIES,
  EXPENSE_CATEGORIES,
  CHART_COLORS,
  CURRICULUM,
  MEMORIZATION_LIMITS,
  mergeMuhafadzohLimits,
  encodeMuhafadzohLimits,
  mergeTaftisyCurriculum,
  encodeTaftisyCurriculum,
  parseMenuAccess,
  isArabicLimit,
  getStudentTypeKey,
  extractAngkatan,
  calculateAlBayan,
  isMuhafadzohPassed,
  isMuhafadzohRemidiParticipant,
  isTaftisyPassed,
  isTaftisyRemidiParticipant,
  needsUtamaRemidi,
  computeDashboardAnalytics,
  computeFinanceSummary,
  esc,
  formatRupiah,
  formatDateIso,
  formatTimeHms,
  formatDayIndo,
  genId,
  sha256Hex,
  verifyPassword,
  normalizeCutoffTime,
  parseTimeToMinutes,
  computeLateMinutes,
  evaluateScanAttendance,
  parseTimePolicy,
  parseStudentAttendance,
  extractScanTimeFromOfficerRecord,
  computeStudentRecaps,
  computeOfficerRecaps,
  buildStudentQrPayload,
  buildOfficerQrPayload,
  resolveStudentBarcode,
  resolveOfficerQr,
  renderQrSvg,
  distinctColorForKey,
  initialsOf,
  playDistinctFeedback,
  getApiUrl,
  setApiUrl,
  loadVisualAssets,
  saveVisualAssets,
  loadCachedDatabase,
  saveCachedDatabase,
  getOfflineQueue,
  fetchDatabase,
  postAction,
  flushOfflineQueue,
  fileToBase64DataUrl,
};
