import SwiftUI
import OSLog
import UIKit
import UniformTypeIdentifiers
import VisionKit

struct Scanner: UIViewControllerRepresentable {
  let found: (String) -> Void
  class Coordinator: NSObject, DataScannerViewControllerDelegate {
    let found: (String) -> Void
    init(_ found: @escaping (String) -> Void) { self.found = found }
    private var handled = false
    func dataScanner(
      _ scanner: DataScannerViewController, didAdd addedItems: [RecognizedItem],
      allItems: [RecognizedItem]
    ) {
      guard !handled else { return }
      for item in addedItems {
        if case .barcode(let code) = item, let text = code.payloadStringValue {
          handled = true
          scanner.stopScanning()
          found(text)
          return
        }
      }
    }
  }
  func makeCoordinator() -> Coordinator { Coordinator(found) }
  func makeUIViewController(context: Context) -> DataScannerViewController {
    let scanner = DataScannerViewController(
      recognizedDataTypes: [.barcode(symbologies: [.qr])], recognizesMultipleItems: false)
    scanner.delegate = context.coordinator
    do { try scanner.startScanning() } catch { DispatchQueue.main.async { found("") } }
    return scanner
  }
  func updateUIViewController(_ uiViewController: DataScannerViewController, context: Context) {}
}

struct ExportFile: FileDocument {
  static var readableContentTypes: [UTType] { [.json, .pdf] }
  var data: Data
  init(data: Data) { self.data = data }
  init(configuration: ReadConfiguration) throws {
    data = configuration.file.regularFileContents ?? Data()
  }
  func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
    FileWrapper(regularFileWithContents: data)
  }
}

func report(_ book: Book) -> Data {
  let year = book.current
  let parts = ["H1", "H2", "Ende"]
  let renderer = UIGraphicsPDFRenderer(bounds: CGRect(x: 0, y: 0, width: 595, height: 842))
  return renderer.pdfData { context in
    func draw(_ string: String, _ x: Int, _ y: Int, _ width: Int, _ size: CGFloat = 12) {
      let style = NSMutableParagraphStyle()
      style.lineBreakMode = .byTruncatingTail
      (string as NSString).draw(
        in: CGRect(x: x, y: y, width: width, height: 32),
        withAttributes: [
          .font: UIFont.systemFont(ofSize: size, weight: size > 12 ? .bold : .regular),
          .foregroundColor: UIColor.black, .paragraphStyle: style,
        ])
    }
    func heading() {
      context.beginPage()
      draw("EinsKomma   /   Jahrgang \(book.activeYear)", 32, 36, 530, 23)
      draw("Fach und Lehrkraft", 32, 96, 260, 14)
      for i in parts.indices { draw(parts[i], 310 + i * 86, 96, 80, 14) }
    }
    heading()
    var y = 134
    for subject in year.subjects {
      if y > 740 {
        heading()
        y = 134
      }
      draw(subject.name, 32, y, 266, 14)
      draw(subject.teacherName ?? "", 32, y + 18, 266, 11)
      for i in parts.indices {
        draw(number(subject.result(year.entries, parts[i])), 310 + i * 86, y, 80)
      }
      y += 41
    }
    if y > 760 {
      heading()
      y = 134
    }
    draw("Schnitt in Punkten", 32, y, 250, 14)
    draw("Note", 32, y + 22, 250)
    for i in parts.indices {
      let score = year.score(parts[i])
      draw(number(score), 310 + i * 86, y, 80, 14)
      draw(number(score.map { (17 - $0) / 3 }, 2), 310 + i * 86, y + 22, 80)
    }
  }
}

struct Settings: View {
  @Binding var book: Book
  @Environment(\.dismiss) var dismiss
  @State private var importing = false
  @State private var pending: Book?
  @State private var export: ExportFile?
  @State private var format = UTType.json
  @State private var message: String?
  @State private var account = Account.load()
  @State private var school = ""
  @State private var user = ""
  @State private var password = ""
  @State private var token = ""
  @State private var key: String?
  @State private var scanning = false
  @State private var scanResult: String?
  private static let log = Logger(subsystem: "de.einskomma.grades", category: "Import")
  @State private var busy = false

  var body: some View {
    NavigationStack {
      Form {
        Section {
          if let account {
            Text(account.school).bold()
            Text(account.user).foregroundStyle(.secondary)
            Button("Fächer aktualisieren") { sync() }
            Button("Abmelden", role: .destructive) {
              do {
                try Account.logout()
                self.account = nil
              } catch { message = error.localizedDescription }
            }
          } else {
            TextField("Schule", text: $school).textInputAutocapitalization(.never)
            TextField("Benutzername", text: $user).textInputAutocapitalization(.never)
              .autocorrectionDisabled()
            if key == nil {
              SecureField("Passwort", text: $password)
              SecureField("Zweiter Faktor (optional)", text: $token).keyboardType(.numberPad)
              Button("QR-Code scannen", systemImage: "qrcode.viewfinder") {
                if DataScannerViewController.isSupported && DataScannerViewController.isAvailable {
                  scanning = true
                } else {
                  message = "Kamera nicht verfügbar. Verwende die manuelle Anmeldung."
                }
              }
            } else {
              Button("QR-Schlüssel verwerfen") { key = nil }
            }
            Button("Anmelden und Fächer laden") { sync() }
              .disabled(school.isEmpty || user.isEmpty || (key == nil && password.isEmpty))
          }
          if busy { ProgressView("Stundenplan wird geladen …") }
        } header: {
          Text("WebUntis")
        } footer: {
          Text(
            "Nur beim Anmelden und Aktualisieren wird WebUntis kontaktiert. Deine Noten bleiben auf diesem Gerät."
          )
        }
        Section("Jahrgang \(book.activeYear)") {
          Button("JSON importieren", systemImage: "square.and.arrow.down") { importing = true }
          Button("JSON exportieren", systemImage: "square.and.arrow.up") {
            do {
              format = .json
              export = ExportFile(data: try JSONEncoder().encode(book.current))
            } catch { message = error.localizedDescription }
          }
          Button("PDF erstellen", systemImage: "doc.richtext") {
            format = .pdf
            export = ExportFile(data: report(book))
          }
        }
        Section("Unterstützung") {
          Link(
            "Entwickler der Android-App unterstützen",
            destination: URL(string: "https://ko-fi.com/gaker19/")!)
        }
      }
      .disabled(busy)
      .interactiveDismissDisabled(busy)
      .navigationTitle("Einstellungen")
      .toolbar { Button("Fertig") { dismiss() }.disabled(busy) }
      .fileExporter(
        isPresented: Binding(get: { export != nil }, set: { if !$0 { export = nil } }),
        document: export, contentType: format, defaultFilename: "Noten-\(book.activeYear)"
      ) { result in
        if case .failure(let error) = result { message = error.localizedDescription }
      }
      .fileImporter(isPresented: $importing, allowedContentTypes: [.json]) { result in
        do {
          let url = try result.get()
          let access = url.startAccessingSecurityScopedResource()
          defer { if access { url.stopAccessingSecurityScopedResource() } }
          guard (try url.resourceValues(forKeys: [.fileSizeKey]).fileSize ?? 0) <= 5_000_000 else {
            throw CocoaError(.fileReadTooLarge)
          }
          pending = try Book.read(Data(contentsOf: url), year: book.activeYear)
        } catch { message = "Die Notendatei konnte nicht importiert werden." }
      }
      .confirmationDialog(
        "Bei gleichnamigen Fächern werden die Noten ersetzt.",
        isPresented: Binding(get: { pending != nil }, set: { if !$0 { pending = nil } }),
        titleVisibility: .visible
      ) {
        if let pending {
          ForEach(pending.years.keys.sorted(), id: \.self) { y in
            Button("Jg. \(y) in Jg. \(book.activeYear) importieren") {
              if let incoming = pending.years[y] { book.current.merge(incoming) }
            }
          }
        }
      }
      .sheet(isPresented: $scanning, onDismiss: handleScan) {
        Scanner { raw in
          scanResult = raw
          scanning = false
        }.overlay(alignment: .topTrailing) {
          Button("Schließen") { scanning = false }.buttonStyle(.glass).padding()
        }
      }
      .alert("EinsKomma", isPresented: .constant(message != nil)) {
        Button("OK") { message = nil }
      } message: {
        Text(message ?? "")
      }
    }
  }

  func handleScan() {
    guard let raw = scanResult else { return }
    scanResult = nil
    guard !raw.isEmpty else {
      message = "Kamera konnte nicht starten. Prüfe den Kamerazugriff in den Einstellungen."
      return
    }
    guard let url = URLComponents(string: raw.trimmingCharacters(in: .whitespacesAndNewlines)),
      url.scheme?.lowercased() == "untis", url.host?.lowercased() == "setschool"
    else {
      message = "Ungültiger Code. Scanne den Anmeldecode aus deinem WebUntis-Profil."
      return
    }
    func field(_ name: String) -> String? {
      url.queryItems?.first(where: { $0.name.lowercased() == name })?.value?
        .trimmingCharacters(in: .whitespacesAndNewlines)
    }
    guard let loginSchool = field("school"), !loginSchool.isEmpty,
      let loginUser = field("user"), !loginUser.isEmpty else {
      message = "Im QR-Code fehlen Schule oder Benutzername."
      return
    }
    school = loginSchool
    user = loginUser
    password = ""
    token = ""
    key = nil
    guard let secret = field("key"), !secret.isEmpty else {
      message = "Der Code enthält keinen Anmeldeschlüssel. Gib dein Passwort ein und tippe auf „Anmelden und Fächer laden“."
      return
    }
    key = secret
    sync()
  }

  func sync() {
    guard !busy else { return }
    let year = book.activeYear
    var stage = "Anmeldung"
    busy = true
    Task { @MainActor in
      defer { busy = false }
      do {
        let session: Account
        if let account {
          session = account
        } else {
          session = try await Account.login(
            school: school, user: user, password: password, token: token, qrKey: key)
        }
        stage = "Stundenplan"
        let courses = try await session.courses()
        guard year == book.activeYear else {
          message = "Der Jahrgang wurde gewechselt. Bitte lade die Fächer erneut."
          return
        }
        guard !courses.isEmpty else {
          Self.log.notice("Keine Fächer im Stundenplan zugeordnet")
          message = "Anmeldung erfolgreich. Im Stundenplan des aktuellen Schuljahrs wurden keine Fächer gefunden."
          return
        }
        stage = "Fächerimport"
        let ids = Set(book.current.subjects.compactMap(\.untisSubjectId))
        let added = courses.filter { !ids.contains($0.untisSubjectId ?? 0) }
        guard added.count <= 300 - book.current.subjects.count,
          added.allSatisfy({ $0.name.count <= 150 && ($0.teacherName?.count ?? 0) <= 150 })
        else { throw URLError(.cannotParseResponse) }
        book.current.subjects.append(contentsOf: added)
        password = ""
        token = ""
        key = nil
        if account == nil {
          stage = "Schlüsselbund"
          try session.save()
          account = session
        }
        Self.log.info("Import abgeschlossen: \(added.count, privacy: .public) neue Fächer")
        message = added.isEmpty
          ? "Alle gefundenen Fächer sind bereits in Jahrgang \(year) vorhanden."
          : "\(added.count) neue Fächer in Jahrgang \(year)."
      } catch {
        Self.log.error("Fehler bei \(stage, privacy: .public), Code \((error as NSError).code, privacy: .public)")
        message = "\(stage): \(error.localizedDescription)"
      }
    }
  }
}
