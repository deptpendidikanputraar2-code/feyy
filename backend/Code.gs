// =========================================================================
// PUMPAKTAB APP - BACKEND GOOGLE APPS SCRIPT (FULL SYNC EDITION)
// Mendukung: Santri, Users & Registrasi, Profil (Nama & Foto Drive),
// Penilaian Muhafadzoh & Taftisy (Pra, Utama, Remidi), Settings,
// Feed (+ Upload Foto Google Drive, Like, Komentar), dan Surat & Pengingat.
// =========================================================================

function setupDatabase() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();

  if (!ss.getSheetByName('Santri')) {
    var s = ss.insertSheet('Santri');
    s.appendRow(['ID', 'Nama', 'Gender', 'Kelas', 'Tipe']);
    s.getRange(2, 1, 3, 5).setValues([
      ['1', 'AHMAD', 'Putra', '1A', '1'],
      ['2', 'BUDI', 'Putra', '1A', '1'],
      ['3', 'SITI', 'Putri', '1A', '1']
    ]);
  }
  if (!ss.getSheetByName('Users')) {
    var u = ss.insertSheet('Users');
    u.appendRow(['Role', 'Password']);
    u.getRange(2, 1, 5, 2).setValues([
      ['Admin', '123'],
      ['Penyimak', '123'],
      ['Korektor', '123'],
      ['Panitia', '123'],
      ['Wali Kelas', '123']
    ]);
  }
  if (!ss.getSheetByName('Profiles')) {
    ss.insertSheet('Profiles').appendRow(['AccountKey', 'DisplayName', 'Role', 'PhotoUrl', 'UpdatedAt']);
  }
  if (!ss.getSheetByName('Nilai_Muhafadzoh')) {
    ss.insertSheet('Nilai_Muhafadzoh').appendRow(['ID_Santri', 'Nama_Santri', 'Kelas', 'Fase', 'Score', 'Bayan']);
  }
  if (!ss.getSheetByName('Nilai_Taftisy')) {
    ss.insertSheet('Nilai_Taftisy').appendRow(['ID_Santri', 'Nama_Santri', 'Kelas', 'Fase', 'Pelajaran', 'Status']);
  }
  if (!ss.getSheetByName('Settings')) {
    ss.insertSheet('Settings').appendRow(['Key', 'Value']);
  }
  if (!ss.getSheetByName('Feed')) {
    ss.insertSheet('Feed').appendRow(['ID', 'AuthorName', 'AuthorRole', 'Time', 'Text', 'ImageURL', 'LikesJSON', 'CommentsJSON']);
  }
  if (!ss.getSheetByName('Surat')) {
    ss.insertSheet('Surat').appendRow([
      'ID', 'NomorSurat', 'Judul', 'Kategori', 'Arah', 'Pengirim',
      'Penerima', 'IsiSurat', 'Status', 'TenggatMillis', 'IntervalJam', 'CreatedAt'
    ]);
  }
  if (!ss.getSheetByName('Pengingat_Surat')) {
    ss.insertSheet('Pengingat_Surat').appendRow([
      'ID', 'LetterID', 'NomorSurat', 'JudulSurat', 'NamaPenerima', 'RoleAtauKelas',
      'Kontak', 'Dikonfirmasi', 'WaktuKonfirmasi', 'PengingatBerikutnya', 'JumlahPengingat', 'TenggatMillis'
    ]);
  }
  if (!ss.getSheetByName('Jadwal_Ujian')) {
    ss.insertSheet('Jadwal_Ujian').appendRow([
      'ID', 'Fase', 'JenisUjian', 'Judul', 'Hari', 'Tanggal',
      'JamMulai', 'JamSelesai', 'Tempat', 'Sasaran', 'Catatan', 'UpdatedAt'
    ]);
  }
  if (!ss.getSheetByName('Petugas_Ujian')) {
    ss.insertSheet('Petugas_Ujian').appendRow([
      'ID', 'NamaPetugas', 'PeranTugas', 'Fase', 'JenisUjian', 'KelasAtauRegu',
      'Gender', 'Hari', 'Tanggal', 'JamTugas', 'Tempat', 'Menggantikan', 'Catatan', 'UpdatedAt'
    ]);
  }
  if (!ss.getSheetByName('Absensi_Petugas')) {
    ss.insertSheet('Absensi_Petugas').appendRow([
      'ID', 'AssignmentID', 'NamaPetugas', 'PeranTugas', 'Fase', 'KelasAtauRegu',
      'TanggalSesi', 'Hari', 'JamTugas', 'Status', 'NamaBadal', 'Catatan', 'DicatatOleh', 'RecordedAt'
    ]);
  }
  if (!ss.getSheetByName('Juknis_Dokumen')) {
    ss.insertSheet('Juknis_Dokumen').appendRow([
      'ID', 'Judul', 'Kategori', 'Fase', 'Deskripsi', 'NamaFile',
      'UkuranByte', 'JumlahHalaman', 'DriveURL', 'DiunggahOleh', 'UploadedAt'
    ]);
  }
  if (!ss.getSheetByName('Keuangan')) {
    ss.insertSheet('Keuangan').appendRow([
      'ID', 'Judul', 'Jenis', 'Kategori', 'Nominal', 'Tanggal',
      'PenanggungJawab', 'Catatan', 'Status', 'NoBukti', 'DicatatOleh', 'UpdatedAt'
    ]);
  }
}

function doGet(e) {
  try {
    setupDatabase();
    var action = (e && e.parameter && e.parameter.action) ? e.parameter.action : 'getData';

    if (action === 'getData') {
      var data = getDatabaseJSON();
      return ContentService.createTextOutput(data).setMimeType(ContentService.MimeType.JSON);
    }

    return ContentService.createTextOutput("API Database PUMPAKTAB Aktif & Berjalan.").setMimeType(ContentService.MimeType.TEXT);
  } catch (error) {
    var fallbackData = {
      students: [],
      users: {},
      userProfiles: [],
      examData: {
        pra: { scores: {}, checks: {} },
        utama: { scores: {}, checks: {} },
        remidi: { scores: {}, checks: {} }
      },
      settings: {},
      feedData: [],
      suratData: [],
      pengingatSuratData: [],
      jadwalUjianData: [],
      petugasUjianData: [],
      absensiPetugasData: [],
      juknisData: [],
      keuanganData: []
    };
    return ContentService.createTextOutput(JSON.stringify(fallbackData)).setMimeType(ContentService.MimeType.JSON);
  }
}

function doPost(e) {
  try {
    setupDatabase();
    var req = JSON.parse(e.postData.contents);
    var action = req.action;
    var payload = req.payload;
    var result;

    if (action === 'saveBulkMuhafadzoh') result = saveBulkMuhafadzoh(payload);
    else if (action === 'saveBulkTaftisy') result = saveBulkTaftisy(payload);
    else if (action === 'uploadImageToDrive') result = uploadImageToDrive(payload.base64, payload.filename);
    else if (action === 'uploadFileToDrive') result = uploadFileToDrive(payload.base64, payload.filename);
    else if (action === 'saveFeedPost') result = saveFeedPost(payload);
    else if (action === 'toggleLikePost') result = toggleLikePost(payload.postId, payload.userName);
    else if (action === 'addCommentPost') result = addCommentPost(payload.postId, payload.commentObj);
    else if (action === 'updatePassword') result = updatePassword(payload.role, payload.newPassword);
    else if (action === 'saveSetting') result = saveSetting(payload.key, payload.value);
    else if (action === 'registerUser') result = registerUser(payload);
    else if (action === 'updateProfile') result = updateProfile(payload);
    else if (action === 'saveSurat') result = saveSurat(payload);
    else if (action === 'acknowledgeSuratReminder') result = acknowledgeSuratReminder(payload);
    else if (action === 'updateSuratReminderCount') result = updateSuratReminderCount(payload);
    else if (action === 'saveJadwalUjian') result = saveJadwalUjian(payload);
    else if (action === 'deleteJadwalUjian') result = deleteRowById('Jadwal_Ujian', payload.id);
    else if (action === 'savePetugasUjian') result = savePetugasUjian(payload);
    else if (action === 'deletePetugasUjian') result = deleteRowById('Petugas_Ujian', payload.id);
    else if (action === 'saveAbsensiPetugas') result = saveAbsensiPetugas(payload);
    else if (action === 'saveJuknisDokumen') result = saveJuknisDokumen(payload);
    else if (action === 'deleteJuknisDokumen') result = deleteRowById('Juknis_Dokumen', payload.id);
    else if (action === 'saveKeuangan') result = saveKeuangan(payload);
    else if (action === 'deleteKeuangan') result = deleteRowById('Keuangan', payload.id);
    else throw new Error("Aksi '" + action + "' tidak ditemukan!");

    return ContentService.createTextOutput(JSON.stringify({ success: true, data: result })).setMimeType(ContentService.MimeType.JSON);
  } catch (error) {
    return ContentService.createTextOutput(JSON.stringify({ success: false, error: error.message })).setMimeType(ContentService.MimeType.JSON);
  }
}

function getDatabaseJSON() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var data = {
    students: [],
    users: {},
    userProfiles: [],
    examData: {
      pra: { scores: {}, checks: {} },
      utama: { scores: {}, checks: {} },
      remidi: { scores: {}, checks: {} }
    },
    settings: {},
    feedData: [],
    suratData: [],
    pengingatSuratData: [],
    jadwalUjianData: [],
    petugasUjianData: [],
    absensiPetugasData: [],
    juknisData: [],
    keuanganData: []
  };

  var sheetSantri = ss.getSheetByName('Santri');
  if (sheetSantri) {
    var santriValues = sheetSantri.getDataRange().getValues();
    for (var i = 1; i < santriValues.length; i++) {
      if (santriValues[i][0]) {
        data.students.push({
          id: String(santriValues[i][0] || ""),
          name: String(santriValues[i][1] || ""),
          gender: String(santriValues[i][2] || "Putra"),
          classId: String(santriValues[i][3] || ""),
          type: String(santriValues[i][4] || "1")
        });
      }
    }
  }

  var sheetUsers = ss.getSheetByName('Users');
  if (sheetUsers) {
    var userValues = sheetUsers.getDataRange().getValues();
    for (var i = 1; i < userValues.length; i++) {
      if (userValues[i][0]) {
        data.users[String(userValues[i][0] || "")] = String(userValues[i][1] || "");
      }
    }
  }

  var sheetProfiles = ss.getSheetByName('Profiles');
  if (sheetProfiles) {
    var profValues = sheetProfiles.getDataRange().getValues();
    for (var i = 1; i < profValues.length; i++) {
      if (!profValues[i][0]) continue;
      data.userProfiles.push({
        accountKey: String(profValues[i][0] || ""),
        displayName: String(profValues[i][1] || ""),
        role: String(profValues[i][2] || ""),
        photoUrl: String(profValues[i][3] || ""),
        updatedAt: Number(profValues[i][4] || 0)
      });
    }
  }

  var sheetMuh = ss.getSheetByName('Nilai_Muhafadzoh');
  if (sheetMuh) {
    var muhValues = sheetMuh.getDataRange().getValues();
    for (var i = 1; i < muhValues.length; i++) {
      var id = String(muhValues[i][0] || "");
      var fase = String(muhValues[i][3] || "");
      var score = muhValues[i][4];
      var bayan = muhValues[i][5];
      if (fase && id) {
        if (!data.examData[fase]) data.examData[fase] = { scores: {}, checks: {} };
        if (!data.examData[fase].scores) data.examData[fase].scores = {};
        data.examData[fase].scores[id] = { score: String(score || ""), bayan: String(bayan || "") };
      }
    }
  }

  var sheetTaf = ss.getSheetByName('Nilai_Taftisy');
  if (sheetTaf) {
    var tafValues = sheetTaf.getDataRange().getValues();
    for (var i = 1; i < tafValues.length; i++) {
      var id = String(tafValues[i][0] || "");
      var fase = String(tafValues[i][3] || "");
      var subject = String(tafValues[i][4] || "");
      var status = tafValues[i][5];
      if (fase && id) {
        if (!data.examData[fase]) data.examData[fase] = { scores: {}, checks: {} };
        if (!data.examData[fase].checks) data.examData[fase].checks = {};
        if (!data.examData[fase].checks[id]) data.examData[fase].checks[id] = {};
        data.examData[fase].checks[id][subject] = status === true || String(status) === "true";
      }
    }
  }

  var sheetSet = ss.getSheetByName('Settings');
  if (sheetSet) {
    var setValues = sheetSet.getDataRange().getValues();
    for (var i = 1; i < setValues.length; i++) {
      if (setValues[i][0]) {
        data.settings[String(setValues[i][0] || "")] = String(setValues[i][1] || "");
      }
    }
  }

  var sheetFeed = ss.getSheetByName('Feed');
  if (sheetFeed) {
    var feedValues = sheetFeed.getDataRange().getValues();
    for (var i = feedValues.length - 1; i > 0; i--) {
      if (!feedValues[i][0]) continue;
      var likes = [], comments = [];
      try { if (feedValues[i][6]) likes = JSON.parse(String(feedValues[i][6])); } catch (e) {}
      try { if (feedValues[i][7]) comments = JSON.parse(String(feedValues[i][7])); } catch (e) {}
      data.feedData.push({
        id: String(feedValues[i][0] || ""),
        authorName: String(feedValues[i][1] || ""),
        authorRole: String(feedValues[i][2] || ""),
        time: String(feedValues[i][3] || ""),
        text: String(feedValues[i][4] || ""),
        imageUrl: String(feedValues[i][5] || ""),
        likes: likes,
        comments: comments
      });
    }
  }

  var sheetSurat = ss.getSheetByName('Surat');
  if (sheetSurat) {
    var suratValues = sheetSurat.getDataRange().getValues();
    for (var i = suratValues.length - 1; i > 0; i--) {
      if (!suratValues[i][0]) continue;
      data.suratData.push({
        id: String(suratValues[i][0] || ""),
        letterNumber: String(suratValues[i][1] || ""),
        title: String(suratValues[i][2] || ""),
        category: String(suratValues[i][3] || ""),
        direction: String(suratValues[i][4] || "KELUAR"),
        sender: String(suratValues[i][5] || ""),
        recipients: String(suratValues[i][6] || ""),
        bodyContent: String(suratValues[i][7] || ""),
        status: String(suratValues[i][8] || "Arsip"),
        dueDateMillis: Number(suratValues[i][9] || 0),
        reminderIntervalHours: Number(suratValues[i][10] || 24),
        createdAt: Number(suratValues[i][11] || 0)
      });
    }
  }

  var sheetRem = ss.getSheetByName('Pengingat_Surat');
  if (sheetRem) {
    var remValues = sheetRem.getDataRange().getValues();
    for (var i = 1; i < remValues.length; i++) {
      if (!remValues[i][0]) continue;
      data.pengingatSuratData.push({
        id: String(remValues[i][0] || ""),
        letterId: String(remValues[i][1] || ""),
        letterNumber: String(remValues[i][2] || ""),
        letterTitle: String(remValues[i][3] || ""),
        recipientName: String(remValues[i][4] || ""),
        recipientRoleOrClass: String(remValues[i][5] || ""),
        recipientContact: String(remValues[i][6] || ""),
        acknowledged: remValues[i][7] === true || String(remValues[i][7]) === "true",
        acknowledgedAt: Number(remValues[i][8] || 0),
        nextReminderAt: Number(remValues[i][9] || 0),
        reminderCount: Number(remValues[i][10] || 0),
        dueDateMillis: Number(remValues[i][11] || 0)
      });
    }
  }

  var sheetJadwal = ss.getSheetByName('Jadwal_Ujian');
  if (sheetJadwal) {
    var jValues = sheetJadwal.getDataRange().getValues();
    for (var i = 1; i < jValues.length; i++) {
      if (!jValues[i][0]) continue;
      data.jadwalUjianData.push({
        id: String(jValues[i][0] || ""),
        phase: String(jValues[i][1] || "utama"),
        examType: String(jValues[i][2] || "Muhafadzoh"),
        title: String(jValues[i][3] || ""),
        dayName: String(jValues[i][4] || ""),
        dateText: String(jValues[i][5] || ""),
        startTime: String(jValues[i][6] || ""),
        endTime: String(jValues[i][7] || ""),
        location: String(jValues[i][8] || ""),
        targetGroup: String(jValues[i][9] || ""),
        notes: String(jValues[i][10] || ""),
        updatedAt: Number(jValues[i][11] || 0)
      });
    }
  }

  var sheetPetugas = ss.getSheetByName('Petugas_Ujian');
  if (sheetPetugas) {
    var pValues = sheetPetugas.getDataRange().getValues();
    for (var i = 1; i < pValues.length; i++) {
      if (!pValues[i][0]) continue;
      data.petugasUjianData.push({
        id: String(pValues[i][0] || ""),
        officerName: String(pValues[i][1] || ""),
        dutyRole: String(pValues[i][2] || "Penyimak"),
        phase: String(pValues[i][3] || "utama"),
        examType: String(pValues[i][4] || "Muhafadzoh"),
        classOrRegu: String(pValues[i][5] || ""),
        gender: String(pValues[i][6] || "Putra"),
        dayName: String(pValues[i][7] || ""),
        dateText: String(pValues[i][8] || ""),
        timeRange: String(pValues[i][9] || ""),
        location: String(pValues[i][10] || ""),
        replacingOfficer: String(pValues[i][11] || ""),
        notes: String(pValues[i][12] || ""),
        updatedAt: Number(pValues[i][13] || 0)
      });
    }
  }

  var sheetAbsensi = ss.getSheetByName('Absensi_Petugas');
  if (sheetAbsensi) {
    var aValues = sheetAbsensi.getDataRange().getValues();
    for (var i = 1; i < aValues.length; i++) {
      if (!aValues[i][0]) continue;
      data.absensiPetugasData.push({
        id: String(aValues[i][0] || ""),
        assignmentId: String(aValues[i][1] || ""),
        officerName: String(aValues[i][2] || ""),
        dutyRole: String(aValues[i][3] || "Penyimak"),
        phase: String(aValues[i][4] || "utama"),
        classOrRegu: String(aValues[i][5] || ""),
        sessionDate: String(aValues[i][6] || ""),
        dayName: String(aValues[i][7] || ""),
        timeRange: String(aValues[i][8] || ""),
        status: String(aValues[i][9] || "Hadir"),
        substituteName: String(aValues[i][10] || ""),
        notes: String(aValues[i][11] || ""),
        recordedBy: String(aValues[i][12] || ""),
        recordedAt: Number(aValues[i][13] || 0)
      });
    }
  }

  var sheetJuknis = ss.getSheetByName('Juknis_Dokumen');
  if (sheetJuknis) {
    var jkValues = sheetJuknis.getDataRange().getValues();
    for (var i = jkValues.length - 1; i > 0; i--) {
      if (!jkValues[i][0]) continue;
      data.juknisData.push({
        id: String(jkValues[i][0] || ""),
        title: String(jkValues[i][1] || ""),
        category: String(jkValues[i][2] || "Juknis Ujian"),
        phase: String(jkValues[i][3] || "Semua"),
        description: String(jkValues[i][4] || ""),
        fileName: String(jkValues[i][5] || "juknis.pdf"),
        fileSizeBytes: Number(jkValues[i][6] || 0),
        pageCount: Number(jkValues[i][7] || 1),
        driveUrl: String(jkValues[i][8] || ""),
        uploadedBy: String(jkValues[i][9] || ""),
        uploadedAt: Number(jkValues[i][10] || 0)
      });
    }
  }

  var sheetKeuangan = ss.getSheetByName('Keuangan');
  if (sheetKeuangan) {
    var kValues = sheetKeuangan.getDataRange().getValues();
    for (var i = kValues.length - 1; i > 0; i--) {
      if (!kValues[i][0]) continue;
      data.keuanganData.push({
        id: String(kValues[i][0] || ""),
        title: String(kValues[i][1] || ""),
        type: String(kValues[i][2] || "PENGELUARAN"),
        category: String(kValues[i][3] || "Operasional"),
        amount: Number(kValues[i][4] || 0),
        dateText: String(kValues[i][5] || ""),
        personInCharge: String(kValues[i][6] || ""),
        notes: String(kValues[i][7] || ""),
        status: String(kValues[i][8] || "Lunas"),
        receiptRef: String(kValues[i][9] || ""),
        recordedBy: String(kValues[i][10] || ""),
        updatedAt: Number(kValues[i][11] || 0)
      });
    }
  }

  return JSON.stringify(data);
}

// LOGIKA PENYIMPANAN
function saveBulkMuhafadzoh(dataList) {
  var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName('Nilai_Muhafadzoh');
  var data = sheet.getDataRange().getValues();
  var rowMap = {};
  for (var i = 1; i < data.length; i++) {
    rowMap[String(data[i][0] || "") + "_" + String(data[i][3] || "")] = i + 1;
  }
  for (var j = 0; j < dataList.length; j++) {
    var item = dataList[j];
    var key = String(item.id || "") + "_" + String(item.phase || "");
    if (rowMap[key]) {
      sheet.getRange(rowMap[key], 2).setValue(String(item.name || ""));
      sheet.getRange(rowMap[key], 3).setValue(String(item.classId || ""));
      sheet.getRange(rowMap[key], 5).setValue(String(item.score || ""));
      sheet.getRange(rowMap[key], 6).setValue(String(item.bayan || ""));
    } else {
      sheet.appendRow([item.id, item.name, item.classId, item.phase, item.score, item.bayan]);
      rowMap[key] = sheet.getLastRow();
    }
  }
  return true;
}

function saveBulkTaftisy(dataList) {
  var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName('Nilai_Taftisy');
  var data = sheet.getDataRange().getValues();
  var rowMap = {};
  for (var i = 1; i < data.length; i++) {
    rowMap[String(data[i][0] || "") + "_" + String(data[i][3] || "") + "_" + String(data[i][4] || "")] = i + 1;
  }
  for (var j = 0; j < dataList.length; j++) {
    var item = dataList[j];
    var subjects = Object.keys(item.checks || {});
    for (var k = 0; k < subjects.length; k++) {
      var subject = subjects[k];
      var key = String(item.id || "") + "_" + String(item.phase || "") + "_" + subject;
      if (rowMap[key]) {
        sheet.getRange(rowMap[key], 2).setValue(String(item.name || ""));
        sheet.getRange(rowMap[key], 3).setValue(String(item.classId || ""));
        sheet.getRange(rowMap[key], 6).setValue(item.checks[subject] ? true : false);
      } else {
        sheet.appendRow([item.id, item.name, item.classId, item.phase, subject, item.checks[subject] ? true : false]);
        rowMap[key] = sheet.getLastRow();
      }
    }
  }
  return true;
}

function uploadImageToDrive(base64Data, filename) {
  var splitBase = String(base64Data || "").split(',');
  if (splitBase.length < 2) throw new Error("Format gambar base64 tidak valid");
  var type = splitBase[0].split(';')[0].replace('data:', '');
  var blob = Utilities.newBlob(Utilities.base64Decode(splitBase[1]), type, filename || ("img_" + Date.now() + ".jpg"));
  var folders = DriveApp.getFoldersByName("PUMPAKTAB_Uploads");
  var file = (folders.hasNext() ? folders.next() : DriveApp.createFolder("PUMPAKTAB_Uploads")).createFile(blob);
  file.setSharing(DriveApp.Access.ANYONE_WITH_LINK, DriveApp.Permission.VIEW);
  return "https://drive.google.com/thumbnail?id=" + file.getId() + "&sz=w1000";
}

function uploadFileToDrive(base64Data, filename) {
  var splitBase = String(base64Data || "").split(',');
  if (splitBase.length < 2) throw new Error("Format file base64 tidak valid");
  var type = splitBase[0].split(';')[0].replace('data:', '') || "application/pdf";
  var blob = Utilities.newBlob(Utilities.base64Decode(splitBase[1]), type, filename || ("juknis_" + Date.now() + ".pdf"));
  var folders = DriveApp.getFoldersByName("PUMPAKTAB_Uploads");
  var file = (folders.hasNext() ? folders.next() : DriveApp.createFolder("PUMPAKTAB_Uploads")).createFile(blob);
  file.setSharing(DriveApp.Access.ANYONE_WITH_LINK, DriveApp.Permission.VIEW);
  return "https://drive.google.com/uc?export=download&id=" + file.getId();
}

function saveFeedPost(p) {
  var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName('Feed');
  var data = sheet.getDataRange().getValues();
  for (var i = 1; i < data.length; i++) {
    if (String(data[i][0] || "") === String(p.id || "")) {
      sheet.getRange(i + 1, 2).setValue(p.authorName || "");
      sheet.getRange(i + 1, 3).setValue(p.authorRole || "");
      sheet.getRange(i + 1, 4).setValue(p.time || "");
      sheet.getRange(i + 1, 5).setValue(p.text || "");
      if (p.imageUrl) sheet.getRange(i + 1, 6).setValue(p.imageUrl);
      return true;
    }
  }
  sheet.appendRow([
    p.id,
    p.authorName,
    p.authorRole,
    p.time,
    p.text,
    p.imageUrl || "",
    JSON.stringify(p.likes || []),
    JSON.stringify(p.comments || [])
  ]);
  return true;
}

function toggleLikePost(postId, userName) {
  var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName('Feed');
  var data = sheet.getDataRange().getValues();
  for (var i = 1; i < data.length; i++) {
    if (String(data[i][0] || "") === String(postId)) {
      var likes = data[i][6] ? JSON.parse(String(data[i][6])) : [];
      var idx = likes.indexOf(userName);
      if (idx > -1) likes.splice(idx, 1); else likes.push(userName);
      sheet.getRange(i + 1, 7).setValue(JSON.stringify(likes));
      return true;
    }
  }
  return false;
}

function addCommentPost(postId, commentObj) {
  var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName('Feed');
  var data = sheet.getDataRange().getValues();
  for (var i = 1; i < data.length; i++) {
    if (String(data[i][0] || "") === String(postId)) {
      var comments = data[i][7] ? JSON.parse(String(data[i][7])) : [];
      comments.push(commentObj);
      sheet.getRange(i + 1, 8).setValue(JSON.stringify(comments));
      return true;
    }
  }
  return false;
}

function updatePassword(role, pwd) {
  var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName('Users');
  var data = sheet.getDataRange().getValues();
  for (var i = 1; i < data.length; i++) {
    if (String(data[i][0] || "") === String(role)) {
      sheet.getRange(i + 1, 2).setValue(String(pwd || ""));
      return true;
    }
  }
  sheet.appendRow([String(role || ""), String(pwd || "")]);
  return true;
}

function saveSetting(key, val) {
  var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName('Settings');
  var data = sheet.getDataRange().getValues();
  for (var i = 1; i < data.length; i++) {
    if (String(data[i][0] || "") === String(key)) {
      sheet.getRange(i + 1, 2).setValue(String(val || ""));
      return true;
    }
  }
  sheet.appendRow([key, val]);
  return true;
}

function registerUser(p) {
  var accountKey = String(p.accountKey || "");
  var displayName = String(p.displayName || accountKey);
  var role = String(p.role || "Panitia");
  var passwordHash = String(p.passwordHash || "");
  if (!accountKey) throw new Error("accountKey wajib diisi");

  // Simpan hash password di Users agar tidak menyimpan password polos user baru
  var uSheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName('Users');
  var uData = uSheet.getDataRange().getValues();
  var uRow = -1;
  for (var i = 1; i < uData.length; i++) {
    if (String(uData[i][0] || "") === accountKey) { uRow = i + 1; break; }
  }
  if (uRow > 0) uSheet.getRange(uRow, 2).setValue(passwordHash);
  else uSheet.appendRow([accountKey, passwordHash]);

  // Simpan profil user di sheet Profiles
  return updateProfile({
    accountKey: accountKey,
    displayName: displayName,
    role: role,
    photoUrl: p.photoUrl || ""
  });
}

function updateProfile(p) {
  var accountKey = String(p.accountKey || "");
  if (!accountKey) throw new Error("accountKey wajib diisi");

  var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName('Profiles');
  var data = sheet.getDataRange().getValues();
  var now = Date.now();
  for (var i = 1; i < data.length; i++) {
    if (String(data[i][0] || "") === accountKey) {
      if (p.displayName !== undefined && p.displayName !== null) {
        sheet.getRange(i + 1, 2).setValue(String(p.displayName));
      }
      if (p.role) {
        sheet.getRange(i + 1, 3).setValue(String(p.role));
      }
      if (p.photoUrl !== undefined && p.photoUrl !== null) {
        sheet.getRange(i + 1, 4).setValue(String(p.photoUrl));
      }
      sheet.getRange(i + 1, 5).setValue(now);
      return true;
    }
  }
  sheet.appendRow([
    accountKey,
    String(p.displayName || accountKey),
    String(p.role || ""),
    String(p.photoUrl || ""),
    now
  ]);
  return true;
}

function saveSurat(p) {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var sheet = ss.getSheetByName('Surat');
  var data = sheet.getDataRange().getValues();
  var foundRow = -1;
  for (var i = 1; i < data.length; i++) {
    if (String(data[i][0] || "") === String(p.id || "")) { foundRow = i + 1; break; }
  }
  var rowValues = [
    String(p.id || ""),
    String(p.letterNumber || ""),
    String(p.title || ""),
    String(p.category || ""),
    String(p.direction || "KELUAR"),
    String(p.sender || ""),
    String(p.recipients || ""),
    String(p.bodyContent || ""),
    String(p.status || "Arsip"),
    Number(p.dueDateMillis || 0),
    Number(p.reminderIntervalHours || 24),
    Number(p.createdAt || Date.now())
  ];
  if (foundRow > 0) {
    sheet.getRange(foundRow, 1, 1, rowValues.length).setValues([rowValues]);
  } else {
    sheet.appendRow(rowValues);
  }

  var reminders = p.reminders || [];
  if (reminders.length > 0) {
    var remSheet = ss.getSheetByName('Pengingat_Surat');
    var remData = remSheet.getDataRange().getValues();
    var remMap = {};
    for (var j = 1; j < remData.length; j++) {
      remMap[String(remData[j][0] || "")] = j + 1;
    }
    for (var k = 0; k < reminders.length; k++) {
      var r = reminders[k];
      var rRow = [
        String(r.id || ""),
        String(p.id || ""),
        String(p.letterNumber || ""),
        String(p.title || ""),
        String(r.recipientName || ""),
        String(r.recipientRoleOrClass || ""),
        String(r.recipientContact || ""),
        r.acknowledged ? true : false,
        Number(r.acknowledgedAt || 0),
        Number(r.nextReminderAt || 0),
        Number(r.reminderCount || 0),
        Number(r.dueDateMillis || 0)
      ];
      if (remMap[r.id]) {
        remSheet.getRange(remMap[r.id], 1, 1, rRow.length).setValues([rRow]);
      } else {
        remSheet.appendRow(rRow);
      }
    }
  }
  return true;
}

function acknowledgeSuratReminder(p) {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var remSheet = ss.getSheetByName('Pengingat_Surat');
  var remData = remSheet.getDataRange().getValues();
  var letterId = String(p.letterId || "");
  for (var i = 1; i < remData.length; i++) {
    if (String(remData[i][0] || "") === String(p.reminderId || "")) {
      remSheet.getRange(i + 1, 8).setValue(true);
      remSheet.getRange(i + 1, 9).setValue(Number(p.acknowledgedAt || Date.now()));
      if (!letterId) letterId = String(remData[i][1] || "");
      break;
    }
  }

  if (letterId) {
    var updatedData = remSheet.getDataRange().getValues();
    var unacked = 0;
    for (var j = 1; j < updatedData.length; j++) {
      if (String(updatedData[j][1] || "") === letterId && !(updatedData[j][7] === true || String(updatedData[j][7]) === "true")) {
        unacked++;
      }
    }
    if (unacked === 0) {
      var sSheet = ss.getSheetByName('Surat');
      var sData = sSheet.getDataRange().getValues();
      for (var k = 1; k < sData.length; k++) {
        if (String(sData[k][0] || "") === letterId) {
          sSheet.getRange(k + 1, 9).setValue("Selesai");
          break;
        }
      }
    }
  }
  return true;
}

function updateSuratReminderCount(p) {
  var remSheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName('Pengingat_Surat');
  var remData = remSheet.getDataRange().getValues();
  for (var i = 1; i < remData.length; i++) {
    if (String(remData[i][0] || "") === String(p.reminderId || "")) {
      remSheet.getRange(i + 1, 10).setValue(Number(p.nextReminderAt || Date.now()));
      remSheet.getRange(i + 1, 11).setValue(Number(p.reminderCount || 1));
      return true;
    }
  }
  return false;
}

function upsertSheetRowById(sheetName, idValue, rowValues) {
  var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName(sheetName);
  var data = sheet.getDataRange().getValues();
  for (var i = 1; i < data.length; i++) {
    if (String(data[i][0] || "") === String(idValue || "")) {
      sheet.getRange(i + 1, 1, 1, rowValues.length).setValues([rowValues]);
      return true;
    }
  }
  sheet.appendRow(rowValues);
  return true;
}

function deleteRowById(sheetName, idValue) {
  var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName(sheetName);
  if (!sheet) return false;
  var data = sheet.getDataRange().getValues();
  for (var i = data.length - 1; i >= 1; i--) {
    if (String(data[i][0] || "") === String(idValue || "")) {
      sheet.deleteRow(i + 1);
      return true;
    }
  }
  return false;
}

function saveJadwalUjian(p) {
  var rowValues = [
    String(p.id || ""),
    String(p.phase || "utama"),
    String(p.examType || "Muhafadzoh"),
    String(p.title || ""),
    String(p.dayName || ""),
    String(p.dateText || ""),
    String(p.startTime || ""),
    String(p.endTime || ""),
    String(p.location || ""),
    String(p.targetGroup || ""),
    String(p.notes || ""),
    Number(p.updatedAt || Date.now())
  ];
  return upsertSheetRowById('Jadwal_Ujian', p.id, rowValues);
}

function savePetugasUjian(p) {
  var rowValues = [
    String(p.id || ""),
    String(p.officerName || ""),
    String(p.dutyRole || "Penyimak"),
    String(p.phase || "utama"),
    String(p.examType || "Muhafadzoh"),
    String(p.classOrRegu || ""),
    String(p.gender || "Putra"),
    String(p.dayName || ""),
    String(p.dateText || ""),
    String(p.timeRange || ""),
    String(p.location || ""),
    String(p.replacingOfficer || ""),
    String(p.notes || ""),
    Number(p.updatedAt || Date.now())
  ];
  return upsertSheetRowById('Petugas_Ujian', p.id, rowValues);
}

function saveAbsensiPetugas(payload) {
  var list = Array.isArray(payload) ? payload : [payload];
  for (var i = 0; i < list.length; i++) {
    var p = list[i];
    if (!p || !p.id) continue;
    var rowValues = [
      String(p.id || ""),
      String(p.assignmentId || ""),
      String(p.officerName || ""),
      String(p.dutyRole || "Penyimak"),
      String(p.phase || "utama"),
      String(p.classOrRegu || ""),
      String(p.sessionDate || ""),
      String(p.dayName || ""),
      String(p.timeRange || ""),
      String(p.status || "Hadir"),
      String(p.substituteName || ""),
      String(p.notes || ""),
      String(p.recordedBy || ""),
      Number(p.recordedAt || Date.now())
    ];
    upsertSheetRowById('Absensi_Petugas', p.id, rowValues);
  }
  return true;
}

function saveJuknisDokumen(p) {
  var rowValues = [
    String(p.id || ""),
    String(p.title || ""),
    String(p.category || "Juknis Ujian"),
    String(p.phase || "Semua"),
    String(p.description || ""),
    String(p.fileName || "juknis.pdf"),
    Number(p.fileSizeBytes || 0),
    Number(p.pageCount || 1),
    String(p.driveUrl || ""),
    String(p.uploadedBy || ""),
    Number(p.uploadedAt || Date.now())
  ];
  return upsertSheetRowById('Juknis_Dokumen', p.id, rowValues);
}

function saveKeuangan(p) {
  var rowValues = [
    String(p.id || ""),
    String(p.title || ""),
    String(p.type || "PENGELUARAN"),
    String(p.category || "Operasional"),
    Number(p.amount || 0),
    String(p.dateText || ""),
    String(p.personInCharge || ""),
    String(p.notes || ""),
    String(p.status || "Lunas"),
    String(p.receiptRef || ""),
    String(p.recordedBy || ""),
    Number(p.updatedAt || Date.now())
  ];
  return upsertSheetRowById('Keuangan', p.id, rowValues);
}
