/**
 * Script Google Apps Script à coller dans :
 * Google Sheet « Petit Matin — Retours » → Extensions → Apps Script
 *
 * Puis : Déployer → Nouveau déploiement → Type : Application Web
 * - Exécuter en tant que : Moi
 * - Qui a accès : Tout le monde
 * Copie ensuite l'URL obtenue (https://script.google.com/macros/s/.../exec).
 */
function doPost(e) {
  try {
    var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName('Retours')
      || SpreadsheetApp.getActiveSpreadsheet().getActiveSheet();

    var data = JSON.parse(e.postData.contents || '{}');
    var now = Utilities.formatDate(new Date(), 'Europe/Paris', 'dd/MM/yyyy HH:mm');
    var category = data.category || '💬 Retour';
    var message = (data.message || '').toString().trim();
    var version = data.version || '';
    var device = data.device || '';

    if (!message) {
      return ContentService
        .createTextOutput(JSON.stringify({ ok: false, error: 'empty_message' }))
        .setMimeType(ContentService.MimeType.JSON);
    }

    sheet.appendRow([now, category, message, version, device, 'Nouveau']);

    // Notification email optionnelle à chaque nouveau retour
    var ownerEmail = Session.getActiveUser().getEmail();
    if (ownerEmail) {
      MailApp.sendEmail({
        to: ownerEmail,
        subject: '[Petit Matin] ' + category + ' (' + version + ')',
        body: 'Nouveau retour reçu dans Petit Matin :\n\n'
          + 'Catégorie : ' + category + '\n'
          + 'Message :\n' + message + '\n\n'
          + 'Version : ' + version + '\n'
          + 'Appareil : ' + device + '\n'
          + 'Date : ' + now + '\n\n'
          + 'Google Sheet : ' + SpreadsheetApp.getActiveSpreadsheet().getUrl()
      });
    }

    return ContentService
      .createTextOutput(JSON.stringify({ ok: true }))
      .setMimeType(ContentService.MimeType.JSON);
  } catch (err) {
    return ContentService
      .createTextOutput(JSON.stringify({ ok: false, error: err.toString() }))
      .setMimeType(ContentService.MimeType.JSON);
  }
}
